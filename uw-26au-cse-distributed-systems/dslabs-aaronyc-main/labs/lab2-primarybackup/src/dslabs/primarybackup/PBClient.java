package dslabs.primarybackup;

import static dslabs.primarybackup.ClientTimer.CLIENT_RETRY_MILLIS;

import dslabs.atmostonce.AMOCommand;
import dslabs.atmostonce.AMOResult;
import dslabs.framework.Address;
import dslabs.framework.Client;
import dslabs.framework.Command;
import dslabs.framework.Node;
import dslabs.framework.Result;
import java.util.Objects;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
class PBClient extends Node implements Client {
  private final Address viewServer;

  // Your code here...
  private View view;
  private Request request;
  private Reply reply;
  private int sequenceNum;

  /* -----------------------------------------------------------------------------------------------
   *  Construction and Initialization
   * ---------------------------------------------------------------------------------------------*/
  public PBClient(Address address, Address viewServer) {
    super(address);
    this.viewServer = viewServer;
    this.sequenceNum = 0;
  }

  @Override
  public synchronized void init() {
    // Your code here...
    GetView message = new GetView(); // Create the request
    send(message, viewServer); // Send it to the view server
  }

  /* -----------------------------------------------------------------------------------------------
   *  Client Methods
   * ---------------------------------------------------------------------------------------------*/
  @Override
  public synchronized void sendCommand(Command command) {
    // Your code here...
    ++sequenceNum;

    AMOCommand amoCommand = new AMOCommand(command, sequenceNum, this.address());
    Request req = new Request(amoCommand);
    request = req;
    reply = null;

    if (view != null && view.primary() != null) {
      send(req, view.primary());
    } else {
      GetView message = new GetView();
      send(message, viewServer);
    }
    set(new ClientTimer(req), CLIENT_RETRY_MILLIS);
  }

  @Override
  public synchronized boolean hasResult() {
    // Your code here...
    if (reply != null) {
      return true;
    }
    return false;
  }

  @Override
  public synchronized Result getResult() throws InterruptedException {
    // Your code here...
    while (reply == null) {
      wait();
    }
    AMOResult amoResult = reply.result();
    return amoResult.result();
  }

  /* -----------------------------------------------------------------------------------------------
   *  Message Handlers
   * ---------------------------------------------------------------------------------------------*/
  private synchronized void handleReply(Reply m, Address sender) {
    // Your code here...
    if (request.command().sequenceNum() == m.result().sequenceNum()) {
      reply = m;
      notify();
    }
  }

  private synchronized void handleViewReply(ViewReply m, Address sender) {
    // Your code here...
    // ignores older views
    if (view != null && view.viewNum() > m.view().viewNum()) {
      return;
    }

    // store a newer view
    if (view == null || view.viewNum() < m.view().viewNum()) {
      view = m.view();
    }

    if (request != null && reply == null && view.primary() != null) {
      send(request, view.primary());
    }
  }

  // Your code here...

  /* -----------------------------------------------------------------------------------------------
   *  Timer Handlers
   * ---------------------------------------------------------------------------------------------*/
  private synchronized void onClientTimer(ClientTimer t) {
    // Your code here...
    if (Objects.equals(request, t.request()) && reply == null) {
      GetView message = new GetView();
      send(message, viewServer);
      set(t, CLIENT_RETRY_MILLIS);
    }
  }
}
