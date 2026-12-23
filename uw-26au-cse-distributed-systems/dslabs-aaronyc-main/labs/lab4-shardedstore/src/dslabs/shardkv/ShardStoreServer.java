package dslabs.shardkv;

import static dslabs.shardmaster.ShardMaster.INITIAL_CONFIG_NUM;

import dslabs.atmostonce.AMOApplication;
import dslabs.atmostonce.AMOCommand;
import dslabs.atmostonce.AMOResult;
import dslabs.framework.Address;
import dslabs.framework.Message;
import dslabs.kvstore.KVStore.SingleKeyCommand;
import dslabs.kvstore.TransactionalKVStore;
import dslabs.kvstore.TransactionalKVStore.Transaction;
import dslabs.paxos.PaxosDecision;
import dslabs.paxos.PaxosReply;
import dslabs.paxos.PaxosRequest;
import dslabs.paxos.PaxosServer;
import dslabs.shardmaster.ShardMaster.Query;
import dslabs.shardmaster.ShardMaster.ShardConfig;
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
// AI assistance: OpenAI Codex helped implement Part 3 transaction routing, two-phase commit,
// locking, and retry/reconfiguration handling, and ran the supplied lab tests.
public class ShardStoreServer extends ShardStoreNode {
  private final Address[] group;
  private final int groupId;

  // Your code here...
  private static final String PAXOS_ADDRESS_ID = "paxos";
  private Address paxosAddress;
  private final Set<Integer> servingShards = new HashSet<>();
  private ShardConfig currentConfig;
  private int configQuerySequenceNum;
  private ShardConfig pendingConfig;
  private final Map<Integer, AMOApplication<TransactionalKVStore>> shardApps = new HashMap<>();
  private final Set<Integer> awaitingShardAcks = new HashSet<>();
  private ShardConfig deferredConfig;
  private int transactionAttempt;
  private final Map<Address, CoordinatedTransaction> coordinators = new HashMap<>();
  private final Map<TransactionId, PreparedTransaction> participants = new HashMap<>();
  private final Map<Address, TransactionId> finishedTransactions = new HashMap<>();
  private final Map<String, TransactionId> writeLocks = new HashMap<>();
  private final Map<String, Set<TransactionId>> readLocks = new HashMap<>();

  @Data
  private static final class PreparedTransaction implements Serializable {
    private final TransactionPrepare prepare;
    private final Map<String, String> values;
  }

  @Data
  private static final class CoordinatedTransaction implements Serializable {
    private final TransactionPrepare prepare;
    private final Set<Integer> groups;
    private final Map<Integer, Map<String, String>> votes = new HashMap<>();
    private final Set<Integer> acks = new HashSet<>();
    private TransactionDecision decision;
  }

  /* -----------------------------------------------------------------------------------------------
   *  Construction and Initialization
   * ---------------------------------------------------------------------------------------------*/
  ShardStoreServer(
      Address address, Address[] shardMasters, int numShards, Address[] group, int groupId) {
    super(address, shardMasters, numShards);
    this.group = group;
    this.groupId = groupId;

    // Your code here...
  }

  @Override
  public void init() {
    // Your code here...
    paxosAddress = Address.subAddress(address(), PAXOS_ADDRESS_ID);

    Address[] paxosAddresses = new Address[group.length];
    for (int i = 0; i < group.length; i++) {
      paxosAddresses[i] = Address.subAddress(group[i], PAXOS_ADDRESS_ID);
    }

    PaxosServer paxosServer = new PaxosServer(paxosAddress, paxosAddresses, address());
    addSubNode(paxosServer);
    paxosServer.init();
    queryNextConfig();
    set(new ConfigQueryTimer(), ConfigQueryTimer.CONFIG_QUERY_MILLIS);
    set(new TransactionRetryTimer(), TransactionRetryTimer.RETRY_MILLIS);
  }

  /* -----------------------------------------------------------------------------------------------
   *  Message Handlers
   * ---------------------------------------------------------------------------------------------*/
  private void handleShardStoreRequest(ShardStoreRequest m, Address sender) {
    // Your code here...
    handleMessage(new PaxosRequest(m.command()), paxosAddress);
  }

  // Your code here...
  private void handlePaxosDecision(PaxosDecision m, Address sender) {
    if (m.command() instanceof InstallConfig installConfig) {
      ShardConfig config = installConfig.config();
      if (pendingConfig != null || config.configNum() != nextConfigNum()) {
        return;
      }
      if (!participants.isEmpty() || !coordinators.isEmpty()) {
        deferredConfig = config;
        return;
      }
      deferredConfig = null;

      Set<Integer> nextShards = shardsForGroup(config);

      if (currentConfig == null) {
        servingShards.addAll(nextShards);
        currentConfig = config;
      } else if (shardsForGroup(currentConfig).equals(nextShards)) {
        currentConfig = config;
      } else {
        servingShards.retainAll(nextShards);
        pendingConfig = config;

        for (int shard : shardsForGroup(currentConfig)) {
          if (!nextShards.contains(shard)
              && config.groupInfo().values().stream()
                  .anyMatch(groupInfo -> groupInfo.getRight().contains(shard))) {
            awaitingShardAcks.add(shard);
            sendShardTransfer(shard, pendingConfig);
          }
        }
        maybeFinishReconfiguration();
      }
      return;
    }

    if (m.command() instanceof InstallShard installShard) {
      ShardTransfer transfer = installShard.transfer();
      if (!canInstallShard(transfer)) {
        return;
      }

      TransactionalKVStore store = TransactionalKVStore.fromSnapshot(transfer.kvSnapshot());
      AMOApplication<TransactionalKVStore> shardApp =
          AMOApplication.fromSnapshot(store, transfer.amoSnapshot());
      shardApps.put(transfer.shard(), shardApp);
      servingShards.add(transfer.shard());

      var previousOwner = currentConfig.groupInfo().get(transfer.fromGroupId());
      ShardTransferAck ack =
          new ShardTransferAck(
              transfer.configNum(), transfer.shard(), transfer.fromGroupId(), groupId);
      broadcast(ack, previousOwner.getLeft());
      maybeFinishReconfiguration();

      return;
    }

    if (m.command() instanceof TransactionPrepare prepare) {
      sendVote(prepare, prepareTransaction(prepare));
      return;
    }
    if (m.command() instanceof TransactionVote vote) {
      processVote(vote);
      return;
    }
    if (m.command() instanceof TransactionDecision decision) {
      if (applyDecision(decision)) {
        sendToGroup(
            new TransactionAck(decision.prepare().id(), groupId),
            decision.prepare().coordinator(),
            decision.prepare().config());
      }
      return;
    }
    if (m.command() instanceof TransactionAck ack) {
      processAck(ack);
      return;
    }
    if (m.command() instanceof AMOCommand command
        && command.command() instanceof Transaction transaction) {
      beginTransaction(command, transaction);
      return;
    }

    if (m.command() instanceof AMOCommand command
        && command.command() instanceof SingleKeyCommand operation) {
      int shard = keyToShard(operation.key());

      if (servingShards.contains(shard)) {
        if (writeLocks.containsKey(operation.key())
            || (!command.readOnly() && readLocks.containsKey(operation.key()))) {
          return;
        }
        AMOApplication<TransactionalKVStore> shardApp = shardApp(shard);
        AMOResult result = shardApp.execute(command);
        send(new ShardStoreReply(result), command.address());
      } else {
        ShardConfig ownershipConfig = pendingConfig != null ? pendingConfig : currentConfig;
        if (ownershipConfig != null && !shardsForGroup(ownershipConfig).contains(shard)) {
          send(
              new ShardStoreWrongGroup(command.sequenceNum(), ownershipConfig.configNum()),
              command.address());
        }
      }
    }

    if (m.command() instanceof ConfirmShardTransfer confirmation) {
      ShardTransferAck ack = confirmation.ack();
      if (canConfirmShardTransfer(ack)) {
        awaitingShardAcks.remove(ack.shard());
        maybeFinishReconfiguration();
      }
      return;
    }
  }

  private Set<Integer> shardsForGroup(ShardConfig config) {
    var groupInfo = config.groupInfo().get(groupId);
    return groupInfo == null ? Set.of() : groupInfo.getRight();
  }

  /* All changes to transaction state are applied in the group's Paxos decision order. */
  private void beginTransaction(AMOCommand command, Transaction transaction) {
    if (coordinators.containsKey(command.address())) {
      return;
    }
    if (currentConfig == null || pendingConfig != null || deferredConfig != null) {
      return;
    }
    Set<Integer> groups = transactionGroups(transaction, currentConfig);
    if (groups.isEmpty() || groups.stream().max(Integer::compare).orElse(-1) != groupId) {
      send(
          new ShardStoreWrongGroup(command.sequenceNum(), currentConfig.configNum()),
          command.address());
      return;
    }
    AMOResult cached = transactionResult(command, transaction);
    if (cached != null) {
      send(new ShardStoreReply(cached), command.address());
      return;
    }
    if (groups.size() == 1) {
      if (locksConflict(transaction, null)) {
        return;
      }
      Map<String, String> values = localValues(transaction);
      AMOResult result = new AMOResult(transaction.run(values), command.sequenceNum());
      applyTransaction(command, transaction, values, result);
      send(new ShardStoreReply(result), command.address());
      return;
    }

    TransactionId id =
        new TransactionId(
            command.address(),
            command.sequenceNum(),
            currentConfig.configNum(),
            ++transactionAttempt);
    TransactionPrepare prepare = new TransactionPrepare(id, command, currentConfig, groupId);
    TransactionVote localVote = prepareTransaction(prepare);
    if (!localVote.prepared()) {
      return;
    }
    CoordinatedTransaction state = new CoordinatedTransaction(prepare, groups);
    coordinators.put(command.address(), state);
    state.votes().put(groupId, localVote.values());
    retransmitTransaction(state);
  }

  private Set<Integer> transactionGroups(Transaction transaction, ShardConfig config) {
    Set<Integer> groups = new HashSet<>();
    for (String key : transaction.keySet()) {
      Integer owner = null;
      for (var entry : config.groupInfo().entrySet()) {
        if (entry.getValue().getRight().contains(keyToShard(key))) {
          owner = entry.getKey();
          break;
        }
      }
      if (owner == null) {
        return Set.of();
      }
      groups.add(owner);
    }
    if (transaction.keySet().isEmpty() && !config.groupInfo().isEmpty()) {
      groups.add(config.groupInfo().keySet().stream().max(Integer::compare).orElseThrow());
    }
    return groups;
  }

  private boolean localKey(String key) {
    return servingShards.contains(keyToShard(key));
  }

  private AMOApplication<TransactionalKVStore> shardApp(int shard) {
    return shardApps.computeIfAbsent(
        shard, ignored -> new AMOApplication<>(new TransactionalKVStore()));
  }

  private AMOResult transactionResult(AMOCommand command, Transaction transaction) {
    for (String key : transaction.keySet()) {
      if (localKey(key)) {
        AMOResult result = shardApp(keyToShard(key)).cachedResult(command);
        if (result != null) {
          return result;
        }
      }
    }
    return null;
  }

  private Map<String, String> localValues(Transaction transaction) {
    Map<String, String> values = new HashMap<>();
    for (String key : transaction.keySet()) {
      if (localKey(key)) {
        String value = shardApp(keyToShard(key)).application().snapshot().get(key);
        if (value != null) {
          values.put(key, value);
        }
      }
    }
    return values;
  }

  private boolean locksConflict(Transaction transaction, TransactionId id) {
    for (String key : transaction.keySet()) {
      if (!localKey(key)) {
        continue;
      }
      TransactionId writer = writeLocks.get(key);
      if (writer != null && !writer.equals(id)) {
        return true;
      }
      if (transaction.writeSet().contains(key)) {
        for (TransactionId reader : readLocks.getOrDefault(key, Set.of())) {
          if (!reader.equals(id)) {
            return true;
          }
        }
      }
    }
    return false;
  }

  private boolean alreadyFinished(TransactionId id) {
    TransactionId finished = finishedTransactions.get(id.client());
    return finished != null && id.compareTo(finished) <= 0;
  }

  private void finishAttempt(TransactionId id) {
    finishedTransactions.merge(
        id.client(), id, (old, next) -> old.compareTo(next) >= 0 ? old : next);
  }

  private TransactionVote prepareTransaction(TransactionPrepare prepare) {
    TransactionId id = prepare.id();
    PreparedTransaction existing = participants.get(id);
    if (existing != null) {
      return new TransactionVote(id, groupId, true, existing.values());
    }
    Transaction transaction = (Transaction) prepare.command().command();
    Set<Integer> groups = transactionGroups(transaction, prepare.config());
    if (alreadyFinished(id)
        || currentConfig == null
        || currentConfig.configNum() != id.configNum()
        || pendingConfig != null
        || deferredConfig != null
        || !groups.contains(groupId)
        || groups.stream().max(Integer::compare).orElse(-1) != prepare.coordinator()
        || transactionResult(prepare.command(), transaction) != null
        || locksConflict(transaction, id)) {
      finishAttempt(id);
      return new TransactionVote(id, groupId, false, Map.of());
    }
    for (String key : transaction.keySet()) {
      if (localKey(key)) {
        if (transaction.writeSet().contains(key)) {
          writeLocks.put(key, id);
        } else {
          readLocks.computeIfAbsent(key, ignored -> new HashSet<>()).add(id);
        }
      }
    }
    Map<String, String> values = localValues(transaction);
    participants.put(id, new PreparedTransaction(prepare, values));
    return new TransactionVote(id, groupId, true, values);
  }

  private void sendVote(TransactionPrepare prepare, TransactionVote vote) {
    sendToGroup(vote, prepare.coordinator(), prepare.config());
  }

  private void processVote(TransactionVote vote) {
    CoordinatedTransaction state = coordinators.get(vote.id().client());
    if (state == null
        || !state.prepare().id().equals(vote.id())
        || state.decision() != null
        || !state.groups().contains(vote.groupId())) {
      return;
    }
    if (!vote.prepared()) {
      decideTransaction(state, false);
      return;
    }
    state.votes().putIfAbsent(vote.groupId(), vote.values());
    if (state.votes().keySet().containsAll(state.groups())) {
      decideTransaction(state, true);
    }
  }

  private void decideTransaction(CoordinatedTransaction state, boolean commit) {
    AMOResult result = null;
    Map<String, String> writes = new HashMap<>();
    if (commit) {
      Map<String, String> values = new HashMap<>();
      for (Map<String, String> snapshot : state.votes().values()) {
        values.putAll(snapshot);
      }
      Transaction transaction = (Transaction) state.prepare().command().command();
      result = new AMOResult(transaction.run(values), state.prepare().command().sequenceNum());
      for (String key : transaction.writeSet()) {
        if (values.containsKey(key)) {
          writes.put(key, values.get(key));
        }
      }
    }
    state.decision(new TransactionDecision(state.prepare(), commit, writes, result));
    applyDecision(state.decision());
    state.acks().add(groupId);
    retransmitTransaction(state);
    maybeCompleteTransaction(state);
  }

  private boolean applyDecision(TransactionDecision decision) {
    TransactionPrepare prepare = decision.prepare();
    TransactionId id = prepare.id();
    PreparedTransaction state = participants.remove(id);
    if (decision.commit() && state == null) {
      return alreadyFinished(id)
          || (currentConfig != null && id.configNum() < currentConfig.configNum());
    }
    if (state != null) {
      Transaction transaction = (Transaction) prepare.command().command();
      if (decision.commit()) {
        applyTransaction(prepare.command(), transaction, decision.writes(), decision.result());
      }
      for (String key : transaction.keySet()) {
        writeLocks.remove(key, id);
        Set<TransactionId> readers = readLocks.get(key);
        if (readers != null) {
          readers.remove(id);
          if (readers.isEmpty()) {
            readLocks.remove(key);
          }
        }
      }
    }
    finishAttempt(id);
    maybeStartDeferredConfig();
    return true;
  }

  private void applyTransaction(
      AMOCommand command, Transaction transaction, Map<String, String> values, AMOResult result) {
    Set<Integer> localShards = new HashSet<>();
    for (String key : transaction.keySet()) {
      if (localKey(key)) {
        localShards.add(keyToShard(key));
      }
    }
    for (int shard : localShards) {
      Set<String> writes = new HashSet<>();
      for (String key : transaction.writeSet()) {
        if (keyToShard(key) == shard) {
          writes.add(key);
        }
      }
      AMOApplication<TransactionalKVStore> application = shardApp(shard);
      application.application().applyWrites(writes, values);
      // Transfer the complete transaction result with every participating shard.
      application.recordResult(command, result);
    }
  }

  private void processAck(TransactionAck ack) {
    CoordinatedTransaction state = coordinators.get(ack.id().client());
    if (state != null
        && state.prepare().id().equals(ack.id())
        && state.decision() != null
        && state.groups().contains(ack.groupId())) {
      state.acks().add(ack.groupId());
      maybeCompleteTransaction(state);
    }
  }

  private void maybeCompleteTransaction(CoordinatedTransaction state) {
    if (!state.acks().containsAll(state.groups())) {
      return;
    }
    coordinators.remove(state.prepare().id().client());
    if (state.decision().commit()) {
      send(new ShardStoreReply(state.decision().result()), state.prepare().id().client());
    }
    // On abort, a client retransmission starts a new, uniquely numbered attempt.
    maybeStartDeferredConfig();
  }

  private void maybeStartDeferredConfig() {
    if (deferredConfig != null && coordinators.isEmpty() && participants.isEmpty()) {
      handlePaxosDecision(new PaxosDecision(0, new InstallConfig(deferredConfig)), paxosAddress);
    }
  }

  private void sendToGroup(Message message, int destination, ShardConfig config) {
    var info = config.groupInfo().get(destination);
    if (info != null) {
      broadcast(message, info.getLeft());
    }
  }

  private void retransmitTransaction(CoordinatedTransaction state) {
    for (int destination : state.groups()) {
      if (state.decision() == null) {
        if (!state.votes().containsKey(destination)) {
          sendToGroup(state.prepare(), destination, state.prepare().config());
        }
      } else if (!state.acks().contains(destination)) {
        sendToGroup(state.decision(), destination, state.prepare().config());
      }
    }
  }

  private void handleTransactionPrepare(TransactionPrepare m, Address sender) {
    PreparedTransaction state = participants.get(m.id());
    if (state != null) {
      sendVote(m, new TransactionVote(m.id(), groupId, true, state.values()));
    } else {
      handleMessage(new PaxosRequest(m), paxosAddress);
    }
  }

  private void handleTransactionVote(TransactionVote m, Address sender) {
    CoordinatedTransaction state = coordinators.get(m.id().client());
    if (state != null
        && state.prepare().id().equals(m.id())
        && state.decision() == null
        && !state.votes().containsKey(m.groupId())) {
      handleMessage(new PaxosRequest(m), paxosAddress);
    }
  }

  private void handleTransactionDecision(TransactionDecision m, Address sender) {
    if (!participants.containsKey(m.prepare().id())
        && (alreadyFinished(m.prepare().id())
            || (currentConfig != null
                && m.prepare().id().configNum() < currentConfig.configNum()))) {
      sendToGroup(
          new TransactionAck(m.prepare().id(), groupId),
          m.prepare().coordinator(),
          m.prepare().config());
    } else {
      handleMessage(new PaxosRequest(m), paxosAddress);
    }
  }

  private void handleTransactionAck(TransactionAck m, Address sender) {
    CoordinatedTransaction state = coordinators.get(m.id().client());
    if (state != null
        && state.prepare().id().equals(m.id())
        && state.decision() != null
        && !state.acks().contains(m.groupId())) {
      handleMessage(new PaxosRequest(m), paxosAddress);
    }
  }

  private void onTransactionRetryTimer(TransactionRetryTimer t) {
    for (CoordinatedTransaction state : coordinators.values()) {
      retransmitTransaction(state);
    }
    set(t, TransactionRetryTimer.RETRY_MILLIS);
  }

  /* -----------------------------------------------------------------------------------------------
   *  Timer Handlers
   * ---------------------------------------------------------------------------------------------*/
  // Your code here...
  private void onConfigQueryTimer(ConfigQueryTimer t) {
    if (pendingConfig == null) {
      queryNextConfig();
    } else {
      for (int shard : awaitingShardAcks) {
        sendShardTransfer(shard, pendingConfig);
      }
    }

    set(t, ConfigQueryTimer.CONFIG_QUERY_MILLIS);
  }

  /* -----------------------------------------------------------------------------------------------
   *  Utils
   * ---------------------------------------------------------------------------------------------*/
  // Your code here...
  private void handlePaxosReply(PaxosReply m, Address sender) {
    if (pendingConfig == null
        && m.result().result() instanceof ShardConfig config
        && config.configNum() == nextConfigNum()) {
      handleMessage(new PaxosRequest(new InstallConfig(config)), paxosAddress);
    }
  }

  private int nextConfigNum() {
    return currentConfig == null ? INITIAL_CONFIG_NUM : currentConfig.configNum() + 1;
  }

  private void queryNextConfig() {
    AMOCommand query =
        new AMOCommand(new Query(nextConfigNum()), ++configQuerySequenceNum, address());
    broadcastToShardMasters(new PaxosRequest(query));
  }

  private void sendShardTransfer(int shard, ShardConfig newConfig) {
    for (var entry : newConfig.groupInfo().entrySet()) {
      var destination = entry.getValue();
      if (!destination.getRight().contains(shard)) {
        continue;
      }

      AMOApplication<TransactionalKVStore> shardApp = shardApps.get(shard);
      ShardTransfer transfer =
          new ShardTransfer(
              newConfig.configNum(),
              shard,
              groupId,
              entry.getKey(),
              shardApp == null ? Map.of() : shardApp.application().snapshot(),
              shardApp == null ? Map.of() : shardApp.snapshotResults());

      broadcast(transfer, destination.getLeft());
      return;
    }
  }

  private boolean canInstallShard(ShardTransfer m) {
    if (pendingConfig == null
        || m.configNum() != pendingConfig.configNum()
        || m.toGroupId() != groupId
        || !shardsForGroup(pendingConfig).contains(m.shard())
        || servingShards.contains(m.shard())) {
      return false;
    }

    var previousOwner = currentConfig.groupInfo().get(m.fromGroupId());
    return previousOwner != null && previousOwner.getRight().contains(m.shard());
  }

  private void handleShardTransfer(ShardTransfer m, Address sender) {
    if (m.toGroupId() != groupId) {
      return;
    }

    if (canInstallShard(m)) {
      handleMessage(new PaxosRequest(new InstallShard(m)), paxosAddress);
      return;
    }

    boolean installedInPendingConfig =
        pendingConfig != null
            && m.configNum() == pendingConfig.configNum()
            && servingShards.contains(m.shard());
    boolean configAlreadyCompleted =
        currentConfig != null && m.configNum() <= currentConfig.configNum();

    if (installedInPendingConfig || configAlreadyCompleted) {
      send(new ShardTransferAck(m.configNum(), m.shard(), m.fromGroupId(), m.toGroupId()), sender);
    }
  }

  private void handleShardTransferAck(ShardTransferAck m, Address sender) {
    if (canConfirmShardTransfer(m)) {
      handleMessage(new PaxosRequest(new ConfirmShardTransfer(m)), paxosAddress);
    }
  }

  private boolean canConfirmShardTransfer(ShardTransferAck ack) {
    if (pendingConfig == null
        || ack.configNum() != pendingConfig.configNum()
        || ack.fromGroupId() != groupId
        || !awaitingShardAcks.contains(ack.shard())) {
      return false;
    }

    var destination = pendingConfig.groupInfo().get(ack.toGroupId());
    return destination != null && destination.getRight().contains(ack.shard());
  }

  private void maybeFinishReconfiguration() {
    if (pendingConfig == null
        || !awaitingShardAcks.isEmpty()
        || !servingShards.containsAll(shardsForGroup(pendingConfig))) {
      return;
    }

    currentConfig = pendingConfig;
    pendingConfig = null;
  }
}
