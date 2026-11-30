package dslabs.paxos;

import static dslabs.paxos.HeartbeatCheckTimer.HEARTBEAT_CHECK_MILLIS;
import static dslabs.paxos.HeartbeatTimer.HEARTBEAT_MILLIS;
import static dslabs.paxos.PaxosRetryTimer.PAXOS_RETRY_MILLIS;

import dslabs.atmostonce.AMOApplication;
import dslabs.atmostonce.AMOCommand;
import dslabs.atmostonce.AMOResult;
import dslabs.framework.Address;
import dslabs.framework.Application;
import dslabs.framework.Command;
import dslabs.framework.Node;
import java.io.Serializable;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class PaxosServer extends Node {
  /** All servers in the Paxos group, including this one. */
  private final Address[] servers;

  // Your code here...
  private AMOApplication<Application> app;
  private Ballot currentBallot;
  private final Map<Integer, LogEntry> log = new HashMap<>();
  private int firstNonClearedSlot = 1;
  private int nextProposalSlot = 1;
  private boolean activeLeader = false;
  private Ballot electionBallot;
  private final Set<Address> promises = new HashSet<>();
  private final Map<Integer, LogEntry> electionLog = new HashMap<>();
  private final Map<Integer, Command> proposals = new HashMap<>();
  private final Map<Integer, Set<Address>> acceptVotes = new HashMap<>();
  private int nextExecutionSlot = 1;
  private boolean leaderHeard = false;
  private int missedLeaderChecks = 0;
  private final Map<Address, Integer> executedThrough = new HashMap<>();
  private final Address decisionRecipient;

  /* -----------------------------------------------------------------------------------------------
   *  Construction and Initialization
   * ---------------------------------------------------------------------------------------------*/
  public PaxosServer(Address address, Address[] servers, Application app) {
    super(address);
    this.servers = servers;

    // Your code here...
    this.app = new AMOApplication<>(app);
    this.currentBallot = new Ballot(0, address);
    this.decisionRecipient = null;
  }

  public PaxosServer(Address address, Address[] servers, Address decisionRecipient) {
    super(address);
    this.servers = servers;

    // Your code here...
    this.decisionRecipient = decisionRecipient;
    this.app = null;
    this.currentBallot = new Ballot(0, address);
  }

  @Override
  public void init() {
    // Your code here...
    set(new HeartbeatCheckTimer(), HEARTBEAT_CHECK_MILLIS);
    set(new HeartbeatTimer(), HEARTBEAT_MILLIS);
    set(new PaxosRetryTimer(), PAXOS_RETRY_MILLIS);
  }

  /* -----------------------------------------------------------------------------------------------
   *  Interface Methods
   *
   *  Be sure to implement the following methods correctly. The test code uses them to check
   *  correctness more efficiently.
   * ---------------------------------------------------------------------------------------------*/

  /**
   * Return the status of a given slot in the server's local log.
   *
   * <p>If this server has garbage-collected this slot, it should return {@link
   * PaxosLogSlotStatus#CLEARED} even if it has previously accepted or chosen command for this slot.
   * If this server has both accepted and chosen a command for this slot, it should return {@link
   * PaxosLogSlotStatus#CHOSEN}.
   *
   * <p>Log slots are numbered starting with 1.
   *
   * @param logSlotNum the index of the log slot
   * @return the slot's status
   * @see PaxosLogSlotStatus
   */
  public PaxosLogSlotStatus status(int logSlotNum) {
    // Your code here...
    if (logSlotNum < firstNonClearedSlot) {
      return PaxosLogSlotStatus.CLEARED;
    }

    LogEntry entry = log.get(logSlotNum);

    if (entry == null) {
      return PaxosLogSlotStatus.EMPTY;
    }
    return entry.status;
  }

  /**
   * Return the command associated with a given slot in the server's local log.
   *
   * <p>If the slot has status {@link PaxosLogSlotStatus#CLEARED} or {@link
   * PaxosLogSlotStatus#EMPTY}, this method should return {@code null}. Otherwise, return the
   * command this server has chosen or accepted, according to {@link PaxosServer#status}.
   *
   * <p>If clients wrapped commands in {@link dslabs.atmostonce.AMOCommand}, this method should
   * unwrap them before returning.
   *
   * <p>Log slots are numbered starting with 1.
   *
   * @param logSlotNum the index of the log slot
   * @return the slot's contents or {@code null}
   * @see PaxosLogSlotStatus
   */
  public Command command(int logSlotNum) {
    // Your code here...
    PaxosLogSlotStatus slotStatus = status(logSlotNum);

    // return null if status is CLEARED or EMPTY
    if (slotStatus == PaxosLogSlotStatus.CLEARED || slotStatus == PaxosLogSlotStatus.EMPTY) {
      return null;
    }

    // get command from log
    LogEntry entry = log.get(logSlotNum);
    Command cmd = entry.command;

    // if command is AMOCommand, then return the command in it
    // otherwise, return command
    if (cmd instanceof AMOCommand) {
      return ((AMOCommand) cmd).command();
    }
    return cmd;
  }

  /**
   * Return the index of the first non-cleared slot in the server's local log. The first non-cleared
   * slot is the first slot which has not yet been garbage-collected. By default, the first
   * non-cleared slot is 1.
   *
   * <p>Log slots are numbered starting with 1.
   *
   * @return the index in the log
   * @see PaxosLogSlotStatus
   */
  public int firstNonCleared() {
    // Your code here...
    return firstNonClearedSlot;
  }

  /**
   * Return the index of the last non-empty slot in the server's local log, according to the defined
   * states in {@link PaxosLogSlotStatus}. If there are no non-empty slots in the log, this method
   * should return 0.
   *
   * <p>Log slots are numbered starting with 1.
   *
   * @return the index in the log
   * @see PaxosLogSlotStatus
   */
  public int lastNonEmpty() {
    // Your code here...
    int lastSlot = firstNonClearedSlot - 1;

    for (Integer slot : log.keySet()) {
      lastSlot = Math.max(lastSlot, slot);
    }
    return lastSlot;
  }

  /* -----------------------------------------------------------------------------------------------
   *  Message Handlers
   * ---------------------------------------------------------------------------------------------*/
  private void handlePaxosRequest(PaxosRequest m, Address sender) {
    // Your code here...
    if (app != null && m.command() instanceof AMOCommand command && app.alreadyExecuted(command)) {
      AMOResult result = app.execute(command);
      send(new PaxosReply(result), sender);
      return;
    }

    if (servers.length == 1) {
      log.put(
          nextProposalSlot, new LogEntry(currentBallot, m.command(), PaxosLogSlotStatus.CHOSEN));
      nextProposalSlot++;

      executeChosen();
      return;
    }

    // multi-server
    if (!activeLeader) {
      return;
    }

    for (Map.Entry<Integer, Command> item : proposals.entrySet()) {
      if (item.getValue().equals(m.command())
          && (decisionRecipient == null || status(item.getKey()) != PaxosLogSlotStatus.CHOSEN)) {
        propose(item.getKey(), item.getValue());
        return;
      }
    }

    int slot = nextProposalSlot;
    nextProposalSlot++;

    propose(slot, m.command());
  }

  // Your code here...
  @Data
  static final class Ballot implements Comparable<Ballot>, Serializable {
    private final int number;
    private final Address address;

    @Override
    public int compareTo(Ballot other) {
      int comparison = Integer.compare(this.number, other.number);

      if (comparison != 0) {
        return comparison;
      }

      return this.address.compareTo(other.address);
    }
  }

  enum NoOp implements Command {
    INSTANCE
  }

  @EqualsAndHashCode
  @ToString
  static class LogEntry implements Serializable {
    Ballot ballot;
    Command command;
    PaxosLogSlotStatus status;

    LogEntry(Ballot ballot, Command command, PaxosLogSlotStatus status) {
      this.ballot = ballot;
      this.command = command;
      this.status = status;
    }
  }

  /* -----------------------------------------------------------------------------------------------
   *  Timer Handlers
   * ---------------------------------------------------------------------------------------------*/
  // Your code here...
  private void onHeartbeatTimer(HeartbeatTimer t) {
    if (servers.length == 1) {
      // 單台 server 自己執行完成，就代表全部 server 都已執行完成。
      clearThrough(nextExecutionSlot - 1);
    } else if (activeLeader) {
      // 已確認安全的清理邊界只能前進，不能倒退。
      int boundary = Math.max(firstNonClearedSlot - 1, safeToClearThrough());
      clearThrough(boundary);
      Heartbeat heartbeat = new Heartbeat(electionBallot, firstNonClearedSlot - 1);

      for (Address server : servers) {
        if (!server.equals(address())) {
          send(heartbeat, server);
        }
      }
    }

    set(t, HEARTBEAT_MILLIS);
  }

  private void onHeartbeatCheckTimer(HeartbeatCheckTimer t) {
    if (servers.length == 1 || activeLeader) {
      missedLeaderChecks = 0;
    } else if (leaderHeard) {
      missedLeaderChecks = 0;
    } else {
      missedLeaderChecks++;

      if (missedLeaderChecks >= 2) {
        missedLeaderChecks = 0;
        startElection();
      }
    }

    leaderHeard = false;

    set(t, HEARTBEAT_CHECK_MILLIS);
  }

  private void onPaxosRetryTimer(PaxosRetryTimer t) {
    if (servers.length > 1 && electionBallot != null && electionBallot.equals(currentBallot)) {

      if (!activeLeader) {
        P1A prepare = new P1A(electionBallot);

        for (Address server : servers) {
          if (!server.equals(address())) {
            send(prepare, server);
          }
        }
      } else {
        for (Map.Entry<Integer, Command> item : proposals.entrySet()) {
          int slot = item.getKey();

          if (status(slot) != PaxosLogSlotStatus.ACCEPTED) {
            continue;
          }

          propose(slot, item.getValue());
        }
      }
    }
    set(t, PAXOS_RETRY_MILLIS);
  }

  /* -----------------------------------------------------------------------------------------------
   *  Utils
   * ---------------------------------------------------------------------------------------------*/
  // Your code here...
  private void startElection() {
    activeLeader = false;
    electionBallot = new Ballot(currentBallot.number() + 1, address());
    promises.clear();
    electionLog.clear();
    proposals.clear();
    acceptVotes.clear();
    mergeElectionLog(log);
    currentBallot = electionBallot;
    promises.add(address());
    for (Address server : servers) {
      if (!server.equals(address())) {
        send(new P1A(electionBallot), server);
      }
    }
  }

  private void mergeElectionLog(Map<Integer, LogEntry> source) {
    for (Map.Entry<Integer, LogEntry> item : source.entrySet()) {
      int slot = item.getKey();
      LogEntry incoming = item.getValue();

      if (slot < firstNonClearedSlot) {
        continue;
      }

      LogEntry existing = electionLog.get(slot);

      if (existing != null && existing.status == PaxosLogSlotStatus.CHOSEN) {
        continue;
      }

      if (existing == null
          || incoming.status == PaxosLogSlotStatus.CHOSEN
          || incoming.ballot.compareTo(existing.ballot) > 0) {
        electionLog.put(slot, new LogEntry(incoming.ballot, incoming.command, incoming.status));
      }
    }
  }

  private void handleP1A(P1A m, Address sender) {
    if (m.ballot().compareTo(currentBallot) > 0) {
      currentBallot = m.ballot();
      activeLeader = false;
      electionBallot = null;
      promises.clear();
      electionLog.clear();
    }

    if (m.ballot().equals(currentBallot) && sender.equals(currentBallot.address())) {
      leaderHeard = true;
    }

    Map<Integer, LogEntry> snapshot = new HashMap<>();
    for (Map.Entry<Integer, LogEntry> item : log.entrySet()) {
      LogEntry entry = item.getValue();
      snapshot.put(item.getKey(), new LogEntry(entry.ballot, entry.command, entry.status));
    }

    send(new P1B(currentBallot, snapshot), sender);
  }

  private void handleP1B(P1B m, Address sender) {
    if (m.ballot().compareTo(currentBallot) > 0) {
      currentBallot = m.ballot();
      activeLeader = false;
      electionBallot = null;
      promises.clear();
      electionLog.clear();
      return;
    }

    if (electionBallot == null || activeLeader) {
      return;
    }

    if (!m.ballot().equals(electionBallot) || !currentBallot.equals(electionBallot)) {
      return;
    }

    if (!promises.add(sender)) {
      return;
    }

    mergeElectionLog(m.log());

    if (promises.size() <= servers.length / 2) {
      return;
    }

    activeLeader = true;

    nextProposalSlot = Math.max(nextProposalSlot, lastNonEmpty() + 1);

    for (Integer slot : electionLog.keySet()) {
      nextProposalSlot = Math.max(nextProposalSlot, slot + 1);
    }

    // first round: learning
    for (Map.Entry<Integer, LogEntry> item : electionLog.entrySet()) {
      int slot = item.getKey();
      LogEntry entry = item.getValue();

      if (entry.status != PaxosLogSlotStatus.CHOSEN) {
        continue;
      }

      Decision decision = new Decision(entry.ballot, slot, entry.command);

      handleDecision(decision, address());

      for (Address server : servers) {
        if (!server.equals(address())) {
          send(decision, server);
        }
      }
    }

    // second round
    for (Map.Entry<Integer, LogEntry> item : electionLog.entrySet()) {
      int slot = item.getKey();
      LogEntry entry = item.getValue();

      if (entry.status != PaxosLogSlotStatus.ACCEPTED) {
        continue;
      }

      propose(slot, entry.command);
    }

    int recoveryEnd = nextProposalSlot - 1;
    for (int slot = nextExecutionSlot; slot <= recoveryEnd; slot++) {
      if (status(slot) == PaxosLogSlotStatus.EMPTY) {
        propose(slot, NoOp.INSTANCE);
      }
    }
  }

  private void handleP2A(P2A m, Address sender) {
    // 1. handle bigger ballot
    if (m.ballot().compareTo(currentBallot) > 0) {
      currentBallot = m.ballot();
      activeLeader = false;
      electionBallot = null;
      promises.clear();
      electionLog.clear();
    }

    // 2. reejct smaller ballot
    if (m.ballot().compareTo(currentBallot) < 0) {
      send(new P2B(currentBallot, m.slot(), false), sender);
      return;
    }

    if (m.ballot().equals(currentBallot) && sender.equals(currentBallot.address())) {
      leaderHeard = true;
    }

    // 3. empty slot
    if (m.slot() < firstNonClearedSlot) {
      return;
    }

    // 4. check entry
    LogEntry entry = log.get(m.slot());

    // same command
    if (entry != null && entry.status == PaxosLogSlotStatus.CHOSEN) {
      boolean sameCommand = entry.command.equals(m.command());
      send(new P2B(currentBallot, m.slot(), sameCommand), sender);
      return;
    }

    // same ballot, same slot, different command
    if (entry != null && entry.ballot.equals(m.ballot()) && !entry.command.equals(m.command())) {
      send(new P2B(currentBallot, m.slot(), false), sender);
      return;
    }

    // record the accept proposal
    log.put(m.slot(), new LogEntry(m.ballot(), m.command(), PaxosLogSlotStatus.ACCEPTED));

    // 5. send P2B
    send(new P2B(currentBallot, m.slot(), true), sender);
  }

  private void propose(int slot, Command command) {
    if (!activeLeader || electionBallot == null || !electionBallot.equals(currentBallot)) {
      return;
    }

    if (slot < firstNonClearedSlot) {
      return;
    }

    LogEntry existing = log.get(slot);

    if (existing != null && existing.status == PaxosLogSlotStatus.CHOSEN) {
      return;
    }

    if (existing != null
        && existing.ballot.equals(electionBallot)
        && !existing.command.equals(command)) {
      return;
    }

    if (!proposals.containsKey(slot)) {
      proposals.put(slot, command);
      acceptVotes.put(slot, new HashSet<>());
    } else if (!proposals.get(slot).equals(command)) {
      return;
    }

    log.put(slot, new LogEntry(electionBallot, command, PaxosLogSlotStatus.ACCEPTED));
    acceptVotes.get(slot).add(address());

    P2A message = new P2A(electionBallot, slot, command);
    for (Address server : servers) {
      if (!server.equals(address())) {
        send(message, server);
      }
    }
  }

  private void handleP2B(P2B m, Address sender) {
    if (m.ballot().compareTo(currentBallot) > 0) {
      currentBallot = m.ballot();
      activeLeader = false;
      electionBallot = null;
      promises.clear();
      electionLog.clear();
      proposals.clear();
      acceptVotes.clear();
      return;
    }

    if (!activeLeader || electionBallot == null) {
      return;
    }

    if (!m.ballot().equals(electionBallot) || !currentBallot.equals(electionBallot)) {
      return;
    }

    int slot = m.slot();
    if (!m.accepted()) {
      return;
    }

    if (slot < firstNonClearedSlot) {
      return;
    }

    Command command = proposals.get(slot);
    Set<Address> votes = acceptVotes.get(slot);

    if (command == null || votes == null) {
      return;
    }

    LogEntry entry = log.get(slot);
    if (entry != null && entry.status == PaxosLogSlotStatus.CHOSEN) {
      return;
    }

    votes.add(sender);

    if (votes.size() <= servers.length / 2) {
      return;
    }

    log.put(slot, new LogEntry(electionBallot, command, PaxosLogSlotStatus.CHOSEN));

    Decision decision = new Decision(electionBallot, slot, command);

    for (Address server : servers) {
      if (!server.equals(address())) {
        send(decision, server);
      }
    }

    executeChosen();
  }

  private void handleDecision(Decision m, Address sender) {
    if (m.slot() < firstNonClearedSlot) {
      return;
    }

    LogEntry existing = log.get(m.slot());

    if (existing != null && existing.status == PaxosLogSlotStatus.CHOSEN) {
      return;
    }

    log.put(m.slot(), new LogEntry(m.ballot(), m.command(), PaxosLogSlotStatus.CHOSEN));

    nextProposalSlot = Math.max(nextProposalSlot, m.slot() + 1);

    executeChosen();
  }

  private void executeChosen() {
    while (true) {
      int slot = nextExecutionSlot;
      LogEntry entry = log.get(slot);

      if (entry == null || entry.status != PaxosLogSlotStatus.CHOSEN) {
        return;
      }

      if (entry.command == NoOp.INSTANCE) {
        nextExecutionSlot++;
        continue;
      }

      if (decisionRecipient != null) {
        nextExecutionSlot++;
        handleMessage(new PaxosDecision(slot, entry.command), decisionRecipient);
      } else {
        AMOCommand command = (AMOCommand) entry.command;
        AMOResult result = app.execute(command);
        send(new PaxosReply(result), command.address());
        nextExecutionSlot++;
      }
    }
  }

  private void handleHeartbeat(Heartbeat m, Address sender) {
    if (!sender.equals(m.ballot().address())) {
      return;
    }

    if (m.ballot().compareTo(currentBallot) < 0) {
      return;
    }

    if (m.ballot().compareTo(currentBallot) > 0) {
      currentBallot = m.ballot();
      activeLeader = false;
      electionBallot = null;
      promises.clear();
      electionLog.clear();
      proposals.clear();
      acceptVotes.clear();
    }

    leaderHeard = true;

    // 套用 leader 確認的清理邊界，保留 application 與 AMO 快取。
    clearThrough(m.clearedThrough());

    send(new HeartbeatReply(currentBallot, nextExecutionSlot - 1), sender);
  }

  private void handleHeartbeatReply(HeartbeatReply m, Address sender) {
    if (m.ballot().compareTo(currentBallot) > 0) {
      currentBallot = m.ballot();
      activeLeader = false;
      electionBallot = null;
      promises.clear();
      electionLog.clear();
      proposals.clear();
      acceptVotes.clear();
      return;
    }

    if (!activeLeader
        || electionBallot == null
        || !currentBallot.equals(electionBallot)
        || !m.ballot().equals(electionBallot)) {
      return;
    }

    int previous = executedThrough.getOrDefault(sender, 0);
    executedThrough.put(sender, Math.max(previous, m.lastExecuted()));

    for (Map.Entry<Integer, LogEntry> item : log.entrySet()) {
      int slot = item.getKey();
      LogEntry entry = item.getValue();

      if (slot <= m.lastExecuted() || entry.status != PaxosLogSlotStatus.CHOSEN) {
        continue;
      }

      send(new Decision(entry.ballot, slot, entry.command), sender);
    }
  }

  private int safeToClearThrough() {
    int minimum = nextExecutionSlot - 1;

    for (Address server : servers) {
      if (server.equals(address())) {
        continue;
      }

      int executed = executedThrough.getOrDefault(server, 0);
      minimum = Math.min(minimum, executed);
    }

    return minimum;
  }

  private void clearThrough(int slot) {
    int boundary = Math.min(slot, nextExecutionSlot - 1);

    if (boundary < firstNonClearedSlot) {
      return;
    }

    log.keySet().removeIf(s -> s <= boundary);
    electionLog.keySet().removeIf(s -> s <= boundary);
    proposals.keySet().removeIf(s -> s <= boundary);
    acceptVotes.keySet().removeIf(s -> s <= boundary);

    firstNonClearedSlot = boundary + 1;

    nextProposalSlot = Math.max(nextProposalSlot, firstNonClearedSlot);
  }
}
