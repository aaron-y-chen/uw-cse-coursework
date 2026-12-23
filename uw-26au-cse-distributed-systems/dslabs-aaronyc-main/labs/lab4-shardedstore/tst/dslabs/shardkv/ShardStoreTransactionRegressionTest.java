package dslabs.shardkv;

import static dslabs.kvstore.TransactionalKVStoreWorkload.multiGet;
import static dslabs.kvstore.TransactionalKVStoreWorkload.multiGetResult;
import static dslabs.kvstore.TransactionalKVStoreWorkload.multiPut;
import static dslabs.kvstore.TransactionalKVStoreWorkload.multiPutOk;
import static dslabs.kvstore.TransactionalKVStoreWorkload.swap;
import static dslabs.kvstore.TransactionalKVStoreWorkload.swapOk;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import dslabs.framework.Client;
import dslabs.framework.testing.junit.Lab;
import dslabs.framework.testing.junit.Part;
import dslabs.framework.testing.junit.RunTests;
import dslabs.framework.testing.junit.TestDescription;
import dslabs.kvstore.TransactionalKVStore.MultiGetResult;
import dslabs.shardmaster.ShardMaster.Move;
import dslabs.shardmaster.ShardMaster.Ok;
import org.junit.Test;
import org.junit.experimental.categories.Category;

/** Regression coverage for deletion and deduplication across a coordinator change. */
@Lab("4")
@Part(3)
public class ShardStoreTransactionRegressionTest extends ShardStoreBaseTest {
  @Test(timeout = 20_000)
  @TestDescription("Lost Swap reply, missing key, and coordinator removal")
  @Category(RunTests.class)
  public void test13LostReplyAndCoordinatorRemoval() throws InterruptedException {
    setupStates(3, 3, 3, 2);
    runState.start(runSettings);
    joinGroup(1, 3);
    joinGroup(2, 3);
    assertConfigBalanced();
    Client writer = runState.addClient(client(1));
    Client observer = runState.addClient(client(2));
    sendCommandAndCheck(writer, multiPut("key-1", "value"), multiPutOk());

    // The transaction may finish, but its client must keep retrying the same command.
    for (int g = 1; g <= 3; g++) {
      for (var server : servers(g, 3)) {
        runSettings.linkActive(server, client(1), false);
      }
    }
    writer.sendCommand(swap("key-1", "key-2"));
    Thread.sleep(500);
    var expected = multiGetResult("key-1", MultiGetResult.KEY_NOT_FOUND, "key-2", "value");
    sendCommandAndCheck(observer, multiGet("key-1", "key-2"), expected);
    assertFalse(writer.hasResult());

    // A new participant must learn the result from shard transfer, rather than its own cache.
    joinGroup(3, 3);
    if (!getConfig().groupInfo().get(3).getRight().contains(1)) {
      sendCommandAndCheck(configController, new Move(3, 1), new Ok());
    }
    removeGroup(2);
    sendCommandAndCheck(observer, multiGet("key-1", "key-2"), expected);
    for (int g = 1; g <= 3; g++) {
      for (var server : servers(g, 3)) {
        runSettings.linkActive(server, client(1), true);
      }
    }
    assertEquals(swapOk(), writer.getResult());
    sendCommandAndCheck(observer, multiGet("key-1", "key-2"), expected);
    runState.stop();
  }
}
