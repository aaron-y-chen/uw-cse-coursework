package dslabs.shardkv;

import dslabs.atmostonce.AMOCommand;
import dslabs.atmostonce.AMOResult;
import dslabs.framework.Address;
import dslabs.framework.Client;
import dslabs.framework.Command;
import dslabs.framework.Result;
import dslabs.kvstore.KVStore.SingleKeyCommand;
import dslabs.kvstore.TransactionalKVStore.Transaction;
import dslabs.paxos.PaxosReply;
import dslabs.paxos.PaxosRequest;
import dslabs.shardmaster.ShardMaster.Query;
import dslabs.shardmaster.ShardMaster.ShardConfig;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
public class ShardStoreClient extends ShardStoreNode implements Client {
  // Your code here...
  private int configQuerySequenceNum;
  private int requestSequenceNum;
  private ShardStoreRequest pendingRequest;
  private AMOResult replyResult;
  private ShardConfig currentConfig;

  /* -----------------------------------------------------------------------------------------------
   *  Construction and Initialization
   * ---------------------------------------------------------------------------------------------*/
  public ShardStoreClient(Address address, Address[] shardMasters, int numShards) {
    super(address, shardMasters, numShards);
  }

  @Override
  public synchronized void init() {
    // Your code here...
    queryLatestConfig();
    set(new ConfigQueryTimer(), ConfigQueryTimer.CONFIG_QUERY_MILLIS);
  }

  private void queryLatestConfig() {
    AMOCommand query = new AMOCommand(new Query(-1), ++configQuerySequenceNum, address());
    broadcastToShardMasters(new PaxosRequest(query));
  }

  /* -----------------------------------------------------------------------------------------------
   *  Client Methods
   * ---------------------------------------------------------------------------------------------*/
  @Override
  public synchronized void sendCommand(Command command) {
    // Your code here...
    AMOCommand amoCommand = new AMOCommand(command, ++requestSequenceNum, address());
    pendingRequest = new ShardStoreRequest(amoCommand);
    replyResult = null;
    sendPendingRequest();
    set(new ClientTimer(requestSequenceNum), ClientTimer.CLIENT_RETRY_MILLIS);
  }

  private void sendPendingRequest() {
    if (pendingRequest == null || replyResult != null || currentConfig == null) {
      return;
    }

    Command operation = pendingRequest.command().command();
    int destination = -1;
    if (operation instanceof SingleKeyCommand single) {
      for (var entry : currentConfig.groupInfo().entrySet()) {
        if (entry.getValue().getRight().contains(keyToShard(single.key()))) {
          destination = entry.getKey();
        }
      }
    } else if (operation instanceof Transaction transaction) {
      for (String key : transaction.keySet()) {
        boolean found = false;
        for (var entry : currentConfig.groupInfo().entrySet()) {
          if (entry.getValue().getRight().contains(keyToShard(key))) {
            destination = Math.max(destination, entry.getKey());
            found = true;
          }
        }
        if (!found) {
          return;
        }
      }
      if (transaction.keySet().isEmpty()) {
        destination = currentConfig.groupInfo().keySet().stream().max(Integer::compare).orElse(-1);
      }
    }
    if (destination != -1) {
      broadcast(pendingRequest, currentConfig.groupInfo().get(destination).getLeft());
    }
  }

  @Override
  public synchronized boolean hasResult() {
    // Your code here...
    if (replyResult != null) {
      return true;
    }
    return false;
  }

  @Override
  public synchronized Result getResult() throws InterruptedException {
    // Your code here...
    while (replyResult == null) {
      wait();
    }
    return replyResult.result();
  }

  /* -----------------------------------------------------------------------------------------------
   *  Message Handlers
   * ---------------------------------------------------------------------------------------------*/
  private synchronized void handleShardStoreReply(ShardStoreReply m, Address sender) {
    // Your code here...
    if (pendingRequest == null || replyResult != null) {
      return;
    }

    AMOResult received = m.result();
    if (received.sequenceNum() == pendingRequest.command().sequenceNum()) {
      replyResult = received;
      notifyAll();
    }
  }

  // Your code here...
  private synchronized void handlePaxosReply(PaxosReply m, Address sender) {
    if (m.result().result() instanceof ShardConfig config
        && (currentConfig == null || config.configNum() > currentConfig.configNum())) {
      currentConfig = config;
      sendPendingRequest();
    }
  }

  private synchronized void handleShardStoreWrongGroup(ShardStoreWrongGroup m, Address sender) {
    if (pendingRequest == null
        || replyResult != null
        || m.sequenceNum() != pendingRequest.command().sequenceNum()) {
      return;
    }

    if (currentConfig == null || m.configNum() > currentConfig.configNum()) {
      queryLatestConfig();
    }
  }

  /* -----------------------------------------------------------------------------------------------
   *  Timer Handlers
   * ---------------------------------------------------------------------------------------------*/
  private synchronized void onClientTimer(ClientTimer t) {
    // Your code here...
    if (pendingRequest == null
        || replyResult != null
        || t.sequenceNum() != pendingRequest.command().sequenceNum()) {
      return;
    }

    sendPendingRequest();
    set(t, ClientTimer.CLIENT_RETRY_MILLIS);
  }

  private synchronized void onConfigQueryTimer(ConfigQueryTimer t) {
    queryLatestConfig();
    set(t, ConfigQueryTimer.CONFIG_QUERY_MILLIS);
  }
}
