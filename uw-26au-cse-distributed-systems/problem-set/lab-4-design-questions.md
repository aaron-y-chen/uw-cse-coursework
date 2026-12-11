Name      : Aaron Chen  
Student ID: aaronyc

# Two-phase commit

### How do you make sure transactions don't interfere with each other? A group may be participating simultaneously in multiple transactions, some as coordinator and some as just a participant.

Each group keeps separate state for each transaction attempt, including its configuration number, client request ID, and attempt number. This prevents messages from different transactions or retries from being mixed together.

Before sending PrepareOk, a participant acquires read locks for keys it only reads and write locks for keys it writes. If a key is both read and written, it needs a write lock. If the required locks conflict with another transaction, the participant rejects the prepare request instead of waiting.

The participant holds its locks until it applies the commit or abort decision. Single-key operations must also respect these locks. Each group replicates transaction state changes through Paxos so all replicas make the same decisions.

# Aborts and retries

### How to handle transactions that abort and need to retry?

The coordinator sends Abort to the participants, which discard any pending writes and release their locks. The coordinator retries Abort messages until it receives acknowledgments.

I would make the coordinator responsible for retrying an aborted transaction. The client keeps waiting for a successful result and does not receive the abort as an application result.

Each retry keeps the same client request ID but uses a new attempt number. This lets servers distinguish delayed messages from an earlier attempt while preserving at-most-once execution for the client request. If the configuration has changed, the request must be routed to the coordinator for the new configuration.

# Reconfiguration

### How to avoid livelock where continuous stream of transactions prevents reconfiguration because the group is always executing a transaction?

Once a group learns about a new configuration through Paxos, it marks reconfiguration as pending and stops starting new transaction attempts or accepting new prepare requests. It still processes messages for existing attempts so they can commit or abort and release their locks.

After the existing attempts finish and all locks are released, the group installs the new configuration and completes the shard transfers. It then accepts transactions again. This prevents new transactions from continually delaying reconfiguration.
