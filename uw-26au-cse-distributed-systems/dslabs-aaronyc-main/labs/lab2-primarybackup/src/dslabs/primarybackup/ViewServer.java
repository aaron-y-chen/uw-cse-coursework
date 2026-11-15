package dslabs.primarybackup;

import static dslabs.primarybackup.PingCheckTimer.PING_CHECK_MILLIS;

import dslabs.framework.Address;
import dslabs.framework.Node;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
class ViewServer extends Node {
  static final int STARTUP_VIEWNUM = 0;
  private static final int INITIAL_VIEWNUM = 1;

  // Your code here...
  private View view;
  private boolean primaryAck = false;
  private Set<Address> candidateSet = new HashSet<Address>();
  private Set<Address> senderSet = new HashSet<Address>();

  /* -----------------------------------------------------------------------------------------------
   *  Construction and Initialization
   * ---------------------------------------------------------------------------------------------*/
  public ViewServer(Address address) {
    super(address);
  }

  @Override
  public void init() {
    set(new PingCheckTimer(), PING_CHECK_MILLIS);
    // Your code here...
    this.view = new View(STARTUP_VIEWNUM, null, null);
  }

  /* -----------------------------------------------------------------------------------------------
   *  Message Handlers
   * ---------------------------------------------------------------------------------------------*/
  private void handlePing(Ping m, Address sender) {
    // Your code here...
    senderSet.add(sender);

    if (view.primary() == null) {
      view = new View(INITIAL_VIEWNUM, sender, null);
      primaryAck = false;
    }
    if (view.primary().equals(sender) && m.viewNum() == view.viewNum()) {
      primaryAck = true;
    }
    if (!sender.equals(view.primary()) && !sender.equals(view.backup())) {
      candidateSet.add(sender);
    }
    if (view.backup() == null && primaryAck && !candidateSet.isEmpty()) {
      Address candidate = candidateSet.iterator().next();
      view = new View(view.viewNum() + 1, view.primary(), candidate);
      primaryAck = false;
      candidateSet.remove(candidate);
    }
    ViewReply reply = new ViewReply(view);
    send(reply, sender);
  }

  private void handleGetView(GetView m, Address sender) {
    // Your code here...
    ViewReply reply = new ViewReply(view);
    send(reply, sender);
  }

  /* -----------------------------------------------------------------------------------------------
   *  Timer Handlers
   * ---------------------------------------------------------------------------------------------*/
  private void onPingCheckTimer(PingCheckTimer t) {
    // Your code here...
    candidateSet.retainAll(senderSet);

    if (primaryAck) {
      Address primary = view.primary();
      Address backup = view.backup();

      boolean primaryAlive = senderSet.contains(primary);
      boolean backupAlive = senderSet.contains(backup);

      if (!primaryAlive && backupAlive) {
        // replace primary by the backup
        primary = backup;
        backup = null;
        primaryAlive = true;
      } else if (primaryAlive && backup != null && !backupAlive) {
        // rm the unavailable backup
        backup = null;
      }

      if (primaryAlive && backup == null && !candidateSet.isEmpty()) {
        backup = candidateSet.iterator().next();
        candidateSet.remove(backup);
      }

      boolean rolesChanged =
          !Objects.equals(primary, view.primary()) || !Objects.equals(backup, view.backup());

      if (rolesChanged) {
        view = new View(view.viewNum() + 1, primary, backup);
        primaryAck = false;
      }
    }

    senderSet.clear();
    set(t, PING_CHECK_MILLIS);
  }

  /* -----------------------------------------------------------------------------------------------
   *  Utils
   * ---------------------------------------------------------------------------------------------*/
  // Your code here...
}
