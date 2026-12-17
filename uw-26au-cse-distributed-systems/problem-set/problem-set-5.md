Name      : Aaron Chen  
Student ID: aaronyc
---

## Part 1: Single-site Databases

### 1(a).

Linearizable.

### 1(b).

Sequentially consistent but not linearizable.

### 1(c).

Linearizable.

### 1(d).

Neither sequentially consistent nor linearizable.

### 1(e).

Neither sequentially consistent nor linearizable.

### 1(f).

Neither sequentially consistent nor linearizable.

### 2(a).

Serializable but not session serializable.

### 2(b).

Session serializable but not strictly serializable.

### 2(c).

Not serializable.

### 2(d).

Strictly serializable.

### 2(e).

Not serializable.

### 2(f).

Strictly serializable.

### 2(g).

Not serializable.

### 3.

Problem 2(b) is serializable, but its projection is problem 1(b), which is not linearizable.

Problem 2(c) is not serializable, but its projection is problem 1(c), which is linearizable.

### 4(a).

(10, 20), (20, 10), (30, 0)

### 4(b).

Yes.

1. T1 reads x and holds a read lock on x.
2. T2 reads x and also holds a read lock on x.
3. T1 tries to upgrade its lock to write mode, but waits for T2 to release its read lock.
4. T2 tries to upgrade its lock to write mode, but waits for T1 to release its read lock.

Both transactions hold the read lock that the other needs released, so they deadlock.

### 4(c).

No. If T1 waits to upgrade its lock on x because T3 holds a read lock, T1 has not reached y yet. T3 can read y, commit, and release its locks, allowing T1 to continue.

If T1 already holds a write lock on x, T3 waits at its first read without holding any locks. Neither case creates a cycle.

## Part 2: Multi-site Databases

### 5(a).

Reachable.

1. Client executes both writes. A appends `<L(W,x,1)>`, and B appends `<L(W,y,2)>`.
2. Client sends COMMIT to Coord, which sends Prepare to A and B.
3. Both participants append `<PREPARED>`, flush their logs, and send PrepareOk.
4. Coord receives both responses, appends `<COMMITTED>`, and flushes it.
5. Coord sends Commit to A and B. Deliver it to A, but delay it to B.
6. A appends `<COMMITTED>` and flushes it. Delay A's CommitAck.

### 5(b).

Unreachable.

Invariant: If Coord has `<COMMITTED>` on disk, every participant must already have `<PREPARED>` on disk.

Violation: B has `<ABORTED>` but no `<PREPARED>`.

Protocol guarantee: Coord decides to commit only after every participant sends PrepareOk, and a participant flushes `<PREPARED>` before sending that response.

### 5(c).

Unreachable.

Invariant: If a participant has `<COMMITTED>` on disk, Coord must already have `<COMMITTED>` on disk.

Violation: A has `<COMMITTED>`, but Coord's log is empty.

Protocol guarantee: Coord flushes `<COMMITTED>` before sending Commit, and a crash cannot remove a flushed record.

### 5(d).

Reachable.

1. Client executes both writes, and both participants append their write-lock records.
2. Client sends COMMIT. Coord sends Prepare to A and B.
3. Both participants append `<PREPARED>`, flush, and send PrepareOk.
4. Coord crashes before recording a decision. It reboots with an empty log.
5. A retransmits PrepareOk. Coord does not know about T, so it replies Abort using presumed abort.
6. A appends `<ABORTED>` and flushes it. Delay B's retransmissions, so B remains uncertain.

### 5(e).

Unreachable.

Invariant: No transaction can commit at one participant and abort at another.

Violation: A has `<COMMITTED>`, but B has `<ABORTED>`.

Protocol guarantee: A participant that has sent PrepareOk must follow Coord's decision, and Coord's flushed commit decision survives crashes.

### 5(f).

Unreachable.

Invariant: For this transaction, A's `<PREPARED>` record must come after `<L(W,x,1)>` in its disk log.

Violation: A has `<PREPARED>` but no write-lock record for x.

Protocol guarantee: Client receives PutOk for x before starting the commit process, so A appends the write-lock record before `<PREPARED>`, and flushing `<PREPARED>` also makes all earlier records durable.

### 5(g).

Reachable.

1. Client sends Put(x, 1) to A. A appends `<L(W,x,1)>` and replies PutOk without flushing.
2. Client sends Put(y, 2) to B. B appends `<L(W,y,2)>` and replies PutOk.
3. A crashes and loses its unflushed write-lock record, leaving its disk log empty.
4. Client sends COMMIT to Coord, which sends Prepare to both participants.
5. B receives Prepare, appends `<PREPARED>`, and flushes both records.
6. A stays crashed, and B's PrepareOk is delayed before Coord receives it.

### 6(a).

Commit: Yes. The unflushed `<COMMITTED>` record might survive the crash. Coord can reboot, recover that decision, and send Commit to both participants.

Abort: Yes. The record might be lost. After rebooting with an empty log, Coord replies Abort to retransmitted PrepareOk messages.

Never finishes: Yes. If Coord never reboots, both participants can remain uncertain forever.

### 6(b).

Commit: Yes. Coord can reboot, recover the flushed `<COMMITTED>` record, and send Commit to both participants.

Abort: No. The flushed commit decision survives the crash, so Coord cannot change it to abort.

Never finishes: Yes. If Coord never reboots, both participants can remain uncertain forever, even though the commit decision is already durable.

### 6(c).

Once Coord finishes flushing `<COMMITTED>`, T cannot abort, even if Coord crashes immediately afterward. Coord can safely tell Client that T committed after this flush, without waiting for all participants to receive the decision.

### 7.

1. Client executes both writes, and Coord sends Prepare to A and B.
2. A appends `<PREPARED>` and sends PrepareOk without flushing.
3. B appends `<PREPARED>`, flushes its log, and sends PrepareOk.
4. Coord receives both votes, appends `<COMMITTED>`, flushes, and sends Commit to both participants.
5. B receives Commit, appends `<COMMITTED>`, flushes, and commits T.
6. Before receiving Commit, A crashes. Its disk keeps `<L(W,x,1)>` but loses the later, unflushed `<PREPARED>` record.
7. A reboots without a `<PREPARED>` record and aborts T using presumed abort.

A promised to commit before making that promise durable. After the crash, it cannot distinguish this transaction from one for which it never voted to commit.

### 8.

1. A and B append `<PREPARED>`, flush, and send PrepareOk.
2. Coord receives both votes, appends `<COMMITTED>`, flushes, and sends Commit to both participants.
3. Deliver Commit to A. A appends `<COMMITTED>`, flushes, and commits T.
4. Delay Commit to B and delay any responses to B's retransmitted PrepareOk messages.
5. B's timer fires. B appends `<ABORTED>`, flushes, rolls back its write, and releases its locks.

A commits T, but B aborts T because a delayed decision looks like a failed coordinator.

### 9.

1. A and B append `<PREPARED>`, flush, and send PrepareOk.
2. Coord receives both votes, appends `<COMMITTED>`, and flushes it.
3. Coord tells Client that T committed. Delay its Commit messages to A and B.
4. Coord crashes and stays down.
5. A and B time out and ask each other about T. Both only have `<PREPARED>`, so both are uncertain.
6. By the third rule, both append `<ABORTED>`, flush, and abort T.

The third rule causes the problem. All participants being uncertain does not mean Coord has not already committed, so they cannot safely choose abort without learning its decision.

### 10(a).

Let's assume both participant groups have chosen and applied their write-lock records.

1. B chooses and applies `<PREPARED>` and sends PrepareOk to Coord.
2. A's leader proposes `<PREPARED>` in its next slot, but delay enough Paxos messages so the record is not chosen yet.
3. A's leader wants to abort. It checks its log, sees that `<PREPARED>` is not chosen, and proposes `<ABORTED>` in the following slot.
4. Deliver the delayed messages. A chooses and applies `<PREPARED>` first and sends PrepareOk to Coord.
5. A then chooses and applies `<ABORTED>`. Under the modified rule, it aborts T based on the earlier check.
6. Coord receives both PrepareOk messages, chooses and applies its commit decision, and sends Commit to B.
7. B chooses and applies `<COMMITTED>` and commits T, while A has already aborted.

The check happened before `<PREPARED>` was chosen, but the abort took effect after it.

### 10(b).

Propose a request to abort, then check whether aborting is still allowed when the chosen request is applied in slot order, rather than when the leader proposes it. If `<PREPARED>` was applied first, ignore the unilateral abort; if the abort was applied first, reject later prepare requests and never send PrepareOk.

### 11.

Yes. Proposing `<COMMITTED>` does not mean it has been chosen or applied, and another value such as `<ABORTED>` could still be chosen for that slot.

Also, this participant being prepared does not prevent Coord from aborting because another participant votes no or times out. A correct participant must receive Coord's Commit decision before proposing `<COMMITTED>`.

## Part 3: 2PC in Lab 4

### 12.

Let's assume x = 0 is stored by G1, and y = 0 is stored by G2.

1. C1 sends MultiPut({x: 1, y: 1}). Its coordinator starts executing the writes separately.
2. G1 executes the write to x, setting x = 1. Delay the write to y.
3. C2 sends MultiGet({x, y}). Its coordinator reads x = 1 from G1 and y = 0 from G2, then returns (1, 0) to C2.
4. G2 executes C1's delayed write to y, setting y = 1. C1 receives a success response.

If MultiGet came before MultiPut, it should return (0, 0). If it came after MultiPut, it should return (1, 1), so neither order explains (1, 0).

### 13.

Let's assume x is stored by G1, y by G2, and z by G3. T1 is MultiPut({x: 1, y: 1}) coordinated by G2, and T2 is MultiPut({x: 2, y: 2, z: 2}) coordinated by G3.

1. T1 acquires the write lock on y at G2. Delay its prepare request to G1.
2. T2 acquires the write lock on z at G3 and the write lock on x at G1.
3. Deliver T1's prepare request to G1. T1 waits for T2 to release x.
4. Deliver T2's prepare request to G2. T2 waits for T1 to release y.

T1 waits for T2, and T2 waits for T1. Neither can finish preparing or release its locks, so they deadlock even if every later message is delivered.

### 14.

The participant can recognize the transaction's old configuration and send the matching CommitAck or AbortAck without executing the transaction again. Since it completed the transaction before reconfiguring, the decision was already applied, and it does not need to still own the data to acknowledge it.

### 15.

Let's assume x = 0 is stored by G1, and y = 0 is stored by G2 in configuration 1.

1. C1 sends MultiPut({x: 1, y: 1}). G1 and G2 acquire the needed locks and vote to commit, but delay the final Commit messages.
2. Configuration 2 moves x from G1 to G3. G1 reconfigures during the pending transaction and sends x = 0 to G3 because the transaction's write has not been applied yet.
3. G3 installs x = 0, and the shard transfer finishes.
4. Deliver the delayed Commit messages. With the unchanged transaction logic, G1 applies the pending x = 1 write to its local store, and G2 applies y = 1. Both acknowledge the decision.
5. C1 receives a success response for MultiPut.
6. After that response, C2 sends MultiGet({x, y}) using configuration 2. It reads x = 0 from G3 and y = 1 from G2, so it receives (0, 1).

The MultiPut completed before the MultiGet started, so the read must return (1, 1). G1 applied the write after transferring the data, so the current owner never received it.
