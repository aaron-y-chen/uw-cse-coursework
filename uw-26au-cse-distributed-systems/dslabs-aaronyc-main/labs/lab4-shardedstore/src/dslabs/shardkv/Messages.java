package dslabs.shardkv;

import dslabs.atmostonce.AMOCommand;
import dslabs.atmostonce.AMOResult;
import dslabs.framework.Address;
import dslabs.framework.Command;
import dslabs.framework.Message;
import dslabs.shardmaster.ShardMaster.ShardConfig;
import java.io.Serializable;
import java.util.Map;
import lombok.Data;

@Data
final class ShardStoreRequest implements Message {
  // Your code here...
  private final AMOCommand command;
}

@Data
final class ShardStoreReply implements Message {
  // Your code here...
  private final AMOResult result;
}

// Your code here...
@Data
final class InstallConfig implements Command {
  private final ShardConfig config;
}

@Data
final class ShardTransfer implements Message {
  private final int configNum;
  private final int shard;
  private final int fromGroupId;
  private final int toGroupId;
  private final Map<String, String> kvSnapshot;
  private final Map<Address, AMOResult> amoSnapshot;
}

@Data
final class InstallShard implements Command {
  private final ShardTransfer transfer;
}

@Data
final class ShardTransferAck implements Message {
  private final int configNum;
  private final int shard;
  private final int fromGroupId;
  private final int toGroupId;
}

@Data
final class ConfirmShardTransfer implements Command {
  private final ShardTransferAck ack;
}

@Data
final class ShardStoreWrongGroup implements Message {
  private final int sequenceNum;
  private final int configNum;
}

/** Each retry has a distinct identity, including retries of the same client command. */
@Data
final class TransactionId implements Serializable, Comparable<TransactionId> {
  private final Address client;
  private final int sequenceNum;
  private final int configNum;
  private final int attempt;

  @Override
  public int compareTo(TransactionId other) {
    int comparison = Integer.compare(sequenceNum, other.sequenceNum);
    if (comparison == 0) {
      comparison = Integer.compare(configNum, other.configNum);
    }
    return comparison != 0 ? comparison : Integer.compare(attempt, other.attempt);
  }
}

@Data
final class TransactionPrepare implements Message, Command {
  private final TransactionId id;
  private final AMOCommand command;
  private final ShardConfig config;
  private final int coordinator;
}

@Data
final class TransactionVote implements Message, Command {
  private final TransactionId id;
  private final int groupId;
  private final boolean prepared;
  private final Map<String, String> values;
}

@Data
final class TransactionDecision implements Message, Command {
  private final TransactionPrepare prepare;
  private final boolean commit;
  private final Map<String, String> writes;
  private final AMOResult result;
}

@Data
final class TransactionAck implements Message, Command {
  private final TransactionId id;
  private final int groupId;
}
