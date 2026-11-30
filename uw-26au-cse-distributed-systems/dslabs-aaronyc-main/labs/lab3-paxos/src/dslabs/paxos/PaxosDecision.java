package dslabs.paxos;

import dslabs.framework.Command;
import dslabs.framework.Message;

public record PaxosDecision(int slot, Command command) implements Message {}
