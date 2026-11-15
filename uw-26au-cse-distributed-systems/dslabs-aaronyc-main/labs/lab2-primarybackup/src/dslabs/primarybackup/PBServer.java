package dslabs.primarybackup;

import static dslabs.primarybackup.PingTimer.PING_MILLIS;

import dslabs.atmostonce.AMOApplication;
import dslabs.atmostonce.AMOResult;
import dslabs.framework.Address;
import dslabs.framework.Application;
import dslabs.framework.Node;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
class PBServer extends Node {
  private final Address viewServer;

  // Your code here...
  private AMOApplication<Application> app;
  private View view;
  private boolean stateTransferAcknowledgment;
  private int readyViewNum = ViewServer.STARTUP_VIEWNUM;
  private int installedViewNum = ViewServer.STARTUP_VIEWNUM;
  private Request pendingRequest;
  private Address pendingClient;

  /* -----------------------------------------------------------------------------------------------
   *  Construction and Initialization
   * ---------------------------------------------------------------------------------------------*/
  PBServer(Address address, Address viewServer, Application app) {
    super(address);
    this.viewServer = viewServer;

    // Your code here...
    this.app = new AMOApplication<>(app);
  }

  @Override
  public void init() {
    // Your code here...
    Ping ping = new Ping(ViewServer.STARTUP_VIEWNUM);
    send(ping, viewServer);
    set(new PingTimer(), PING_MILLIS);
  }

  /* -----------------------------------------------------------------------------------------------
   *  Message Handlers
   * ---------------------------------------------------------------------------------------------*/
  private void handleRequest(Request m, Address sender) {
    // Your code here...
    if (view == null) {
      return;
    }
    if (!this.address().equals(view.primary())) {
      return;
    }
    if (this.address().equals(view.primary()) && view.backup() == null) {
      AMOResult result = app.execute(m.command());
      send(new Reply(result), sender);
      return;
    }
    if (stateTransferAcknowledgment) {
      return;
    }
    if (pendingRequest != null) {
      return;
    } else {
      pendingRequest = m;
      pendingClient = sender;
    }
    send(new ForwardRequest(m.command(), view.viewNum()), view.backup());
  }

  private void handleViewReply(ViewReply m, Address sender) {
    // Your code here...
    // ignores older views
    if (view != null && view.viewNum() >= m.view().viewNum()) {
      return;
    }

    // store a newer view
    if (view == null || view.viewNum() < m.view().viewNum()) {
      view = m.view();
    }

    if (this.address().equals(view.primary()) && view.backup() != null) {
      // wait for the backup to confirm state installation.
      stateTransferAcknowledgment = true;
      StateTransfer stateTransfer = new StateTransfer(app, view.viewNum());
      send(stateTransfer, view.backup());
    } else {
      // no primary-side state transfer is needed.
      stateTransferAcknowledgment = false;
      readyViewNum = view.viewNum();
    }
  }

  // Your code here...

  /* -----------------------------------------------------------------------------------------------
   *  Timer Handlers
   * ---------------------------------------------------------------------------------------------*/
  private void onPingTimer(PingTimer t) {
    // Your code here...
    Ping ping = new Ping(readyViewNum);
    send(ping, viewServer);

    if (stateTransferAcknowledgment) {
      StateTransfer transfer = new StateTransfer(app, view.viewNum());
      send(transfer, view.backup());
    } else if (view != null
        && this.address().equals(view.primary())
        && view.backup() != null
        && pendingRequest != null) {
      ForwardRequest forward = new ForwardRequest(pendingRequest.command(), view.viewNum());
      send(forward, view.backup());
    }

    set(t, PING_MILLIS);
  }

  // Your code here...
  private void handleStateTransfer(StateTransfer m, Address sender) {
    if (view == null) {
      return;
    }

    if (!this.address().equals(view.backup())) {
      return;
    }

    if (!sender.equals(view.primary())) {
      return;
    }

    if (m.viewNum() != view.viewNum()) {
      return;
    }

    if (m.viewNum() == installedViewNum) {
      send(new StateTransferAck(m.viewNum()), sender);
      return;
    }

    app = m.amoApplication();
    installedViewNum = m.viewNum();
    send(new StateTransferAck(installedViewNum), sender);
  }

  private void handleStateTransferAck(StateTransferAck m, Address sender) {
    if (view == null) {
      return;
    }

    if (!stateTransferAcknowledgment) {
      return;
    }

    if (!this.address().equals(view.primary())) {
      return;
    }

    if (!sender.equals(view.backup())) {
      return;
    }

    if (m.viewNum() != view.viewNum()) {
      return;
    }

    stateTransferAcknowledgment = false;
    readyViewNum = view.viewNum();
  }

  private void handleForwardRequest(ForwardRequest m, Address sender) {
    if (view == null) {
      return;
    }
    if (!this.address().equals(view.backup())) {
      return;
    }
    if (!sender.equals(view.primary())) {
      return;
    }
    if (m.viewNum() != view.viewNum()) {
      return;
    }
    if (installedViewNum != view.viewNum()) {
      return;
    }

    app.execute(m.command());
    ForwardAck forwardAck = new ForwardAck(m.command(), installedViewNum);
    send(forwardAck, sender);
  }

  private void handleForwardAck(ForwardAck m, Address sender) {
    if (view == null) {
      return;
    }
    if (!this.address().equals(view.primary())) {
      return;
    }
    if (!sender.equals(view.backup())) {
      return;
    }
    if (pendingRequest == null) {
      return;
    }
    if (m.viewNum() != view.viewNum()) {
      return;
    }
    if (!m.command().equals(pendingRequest.command())) {
      return;
    }

    AMOResult result = app.execute(pendingRequest.command());
    Reply reply = new Reply(result);
    send(reply, pendingClient);
    pendingRequest = null;
    pendingClient = null;
  }

  /* -----------------------------------------------------------------------------------------------
   *  Utils
   * ---------------------------------------------------------------------------------------------*/
  // Your code here...
}
