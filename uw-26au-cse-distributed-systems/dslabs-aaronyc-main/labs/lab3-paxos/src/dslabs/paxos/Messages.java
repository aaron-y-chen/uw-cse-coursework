package dslabs.paxos;

import dslabs.framework.Command;
import dslabs.framework.Message;
import dslabs.paxos.PaxosServer.Ballot;
import dslabs.paxos.PaxosServer.LogEntry;
import java.util.Map;
import lombok.Data;

// Your code here...
@Data
final class P1A implements Message {
  private final Ballot ballot;
}

@Data
final class P1B implements Message {
  private final Ballot ballot;
  private final Map<Integer, LogEntry> log;
}

@Data
final class P2A implements Message {
  private final Ballot ballot;
  private final int slot;
  private final Command command;
}

@Data
final class P2B implements Message {
  private final Ballot ballot;
  private final int slot;
  private final boolean accepted;
}

@Data
final class Decision implements Message {
  private final Ballot ballot;
  private final int slot;
  private final Command command;
}

@Data
final class Heartbeat implements Message {
  private final Ballot ballot;
  // 所有 server 都已執行完成，可安全清除到這個 slot。
  private final int clearedThrough;
}

@Data
final class HeartbeatReply implements Message {
  private final Ballot ballot;

  private final int lastExecuted;
}
