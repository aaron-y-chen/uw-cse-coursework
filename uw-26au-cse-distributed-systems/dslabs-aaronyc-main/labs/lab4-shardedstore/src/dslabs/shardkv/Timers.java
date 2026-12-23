package dslabs.shardkv;

import dslabs.framework.Timer;
import lombok.Data;

@Data
final class ClientTimer implements Timer {
  static final int CLIENT_RETRY_MILLIS = 100;

  // Your code here...
  private final int sequenceNum;
}

// Your code here...
@Data
final class ConfigQueryTimer implements Timer {
  static final int CONFIG_QUERY_MILLIS = 100;
}

@Data
final class TransactionRetryTimer implements Timer {
  static final int RETRY_MILLIS = 100;
}
