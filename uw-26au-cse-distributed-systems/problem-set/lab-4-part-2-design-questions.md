Name      : Aaron Chen  
Student ID: aaronyc

### 1. What checks do you make before sending a command to the Paxos subnode? What checks do you make after receiving a decision from the Paxos subnode?

Before proposing a client command to Paxos, I would check whether the server group owns the target shard, whether the configuration is active, and whether the command has already been executed.

After receiving a PaxosDecision, I would check the configuration and shard ownership again before executing the command in log order. This is necessary because the configuration might have changed with the command was waiting for consensus.

During configuration, I would avoid executing key-vale commands until the configuration becomes active. I would also handle NewConfig and ShardMove commands through Paxos to ensure all replicasw maintain consistent state.

### 2. Is it possible for clients to send a key-value operation to the wrong group? If not, why not? If yes, how will you handle this case?

Yes, a client may send a request to the wrong group because it has an outdated configuration.

For example, if a share moves from Group A to Group B, a client using the old configuration may still send requests to Group A.

To handle this, each ShardStoreServer should verify that its group currently owns the requested shard and that the configuration is active. If the group cannot serve the request, it should reject the request rather than execute it.

When the client receives an error or times out, it should query the ShardMaster using Query(-1) to obtain the latest configuration and retry the request with the correct group.

The client should preserve its request sequence number when retrying to maintain at-most-once semantics.

### 3. What state has to move along with a shard?

When moving a shard to another repplica gorup, we need to transfer both the key-value data and the AMOApplication state.

The AMOApplication state is important because it tracks previously executed client requests, including their sequence numbers and cached results. Without this information, the new group might execute a retried request again, violating at-most-once semantics.

One possible design is to maintain a separate AMOApplication for each shard using a hash map. When a shard moves, we transfer its entire application state to the new group.

The receiving group should replicate the ShardMove through Paxos before applying the transferred state, ensuring that all replicas agree on the shard's contents and execution history.
