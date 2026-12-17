# Problem Set 5

**Due:** Friday, December 11, 11:59pm. Individual work. Submit a PDF of your answers on [Gradescope](https://www.gradescope.com/courses/1425932).

Points: 66 total.

## Part 1: Single-site Databases

In lecture we have discussed several different "strong" consistency models, which describe the allowed behavior of a concurrent system.

Recall the following preliminary definitions about single-operation consistency models:

- An **operation** is a single request-response pair. For example, the request `Get(x)` and the response `GetResult(1)` together form an operation. Each operation has some kind of identifier (e.g., a client id and a sequence number) that uniquely identifies it.
- An **execution** is a list of interleaved requests and responses where each request has a corresponding response that occurs later in the list and each client has at most one outstanding request at a time.
- A **global order of operations** of an execution is a list of that execution's operations (i.e., a list of pairs of requests and corresponding responses) where each operation from the execution appears exactly once.

We discuss two specific single-operation consistency models:

- An execution is **sequentially consistent** if there exists a global order of the operations of the execution such that (1) the responses are the same as if the requests were executed from the initial state one at a time in the given order and (2) the order agrees with the order in which each client issued its own requests.
- An execution is **linearizable** if it is sequentially consistent and (3) if a client receives a response and then later some client issues a new request, then the new request comes after the completed request in the global order.
  - Note that linearizability implies sequential consistency.

1.  (1 point each) For each of the following executions, say whether it is linearizable, sequentially consistent but not linearizable, or neither sequentially consistent nor linearizable. You do not need to justify your answer in any way; simply state which of the above options applies. Assume that each execution starts from an empty key-value store (and recall that `Get` returns `KeyNotFound` if the key does not currently have a value).

    - **(a)**

      - $C_2$ sends `Get(x)`
      - $C_1$ sends `Put(x, 1)`
      - $C_2$ receives `GetResult(1)`
      - $C_2$ sends `Get(x)`
      - $C_1$ receives `PutOk`
      - $C_2$ receives `GetResult(1)`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 6 events are evenly spaced, numbered 1 to 6 from the top. Client C1 has 1 operation: Put(x, 1) returning PutOk, from event 2 to event 5. Client C2 has 2 operations: Get(x) returning GetResult(1), from event 1 to event 3; Get(x) returning GetResult(1), from event 4 to event 6.](assets/problem-set-5/problem-sets-ps5-ps5-1a-intervals.svg)

    - **(b)**

      - $C_1$ sends `Put(x, 1)`
      - $C_1$ receives `PutOk`
      - $C_2$ sends `Get(x)`
      - $C_2$ receives `KeyNotFound`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 4 events are evenly spaced, numbered 1 to 4 from the top. Client C1 has 1 operation: Put(x, 1) returning PutOk, from event 1 to event 2. Client C2 has 1 operation: Get(x) returning KeyNotFound, from event 3 to event 4.](assets/problem-set-5/problem-sets-ps5-ps5-1b-intervals.svg)

    - **(c)**

      - $C_1$ sends `Put(x, 1)`
      - $C_2$ sends `Get(x)`
      - $C_1$ receives `PutOk`
      - $C_2$ receives `GetResult(1)`
      - $C_2$ sends `Get(y)`
      - $C_1$ sends `Put(y, 1)`
      - $C_2$ receives `KeyNotFound`
      - $C_1$ receives `PutOk`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 8 events are evenly spaced, numbered 1 to 8 from the top. Client C1 has 2 operations: Put(x, 1) returning PutOk, from event 1 to event 3; Put(y, 1) returning PutOk, from event 6 to event 8. Client C2 has 2 operations: Get(x) returning GetResult(1), from event 2 to event 4; Get(y) returning KeyNotFound, from event 5 to event 7.](assets/problem-set-5/problem-sets-ps5-ps5-1c-intervals.svg)

    - **(d)**

      - $C_1$ sends `Put(x, 1)`
      - $C_1$ receives `PutOk`
      - $C_1$ sends `Get(x)`
      - $C_1$ receives `KeyNotFound`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 4 events are evenly spaced, numbered 1 to 4 from the top. Client C1 has 2 operations: Put(x, 1) returning PutOk, from event 1 to event 2; Get(x) returning KeyNotFound, from event 3 to event 4.](assets/problem-set-5/problem-sets-ps5-ps5-1d-intervals.svg)

    - **(e)**

      - $C_1$ sends `Put(x, 1)`
      - $C_2$ sends `Put(y, 1)`
      - $C_1$ receives `PutOk`
      - $C_2$ receives `PutOk`
      - $C_1$ sends `Get(y)`
      - $C_2$ sends `Get(x)`
      - $C_1$ receives `KeyNotFound`
      - $C_2$ receives `KeyNotFound`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 8 events are evenly spaced, numbered 1 to 8 from the top. Client C1 has 2 operations: Put(x, 1) returning PutOk, from event 1 to event 3; Get(y) returning KeyNotFound, from event 5 to event 7. Client C2 has 2 operations: Put(y, 1) returning PutOk, from event 2 to event 4; Get(x) returning KeyNotFound, from event 6 to event 8.](assets/problem-set-5/problem-sets-ps5-ps5-1e-intervals.svg)

    - **(f)**

      - $C_1$ sends `Put(x, 1)`
      - $C_2$ sends `Put(x, 2)`
      - $C_1$ receives `PutOk`
      - $C_2$ receives `PutOk`
      - $C_1$ sends `Get(x)`
      - $C_2$ sends `Get(x)`
      - $C_1$ receives `GetResult(2)`
      - $C_2$ receives `GetResult(1)`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 8 events are evenly spaced, numbered 1 to 8 from the top. Client C1 has 2 operations: Put(x, 1) returning PutOk, from event 1 to event 3; Get(x) returning GetResult(2), from event 5 to event 7. Client C2 has 2 operations: Put(x, 2) returning PutOk, from event 2 to event 4; Get(x) returning GetResult(1), from event 6 to event 8.](assets/problem-set-5/problem-sets-ps5-ps5-1f-intervals.svg)

Now recall these preliminary definitions about transactional (multi-operation) consistency models:

- A **transaction** is a group of operations issued by one client. Each transaction has some kind of identifier (e.g., a client id and a transaction sequence number) that uniquely identifies it. (Note that each operation within a transaction also has an identifier as before.)
- A **transactional execution** is a list of interleaved requests and responses that also includes three new kinds of request: `BEGIN`, `COMMIT`, and `ABORT`.
  - Each operation (including these three but also get/put/append) is also tagged with the transaction id. (Every operation happens inside a transaction.)
  - The response to `BEGIN` is a `BEGIN_ACK`. The response to `COMMIT` is either `COMMITTED` or `ABORTED`. The response to `ABORT` is `ABORTED`. Get/put/append requests can also receive an `ABORTED` response if the database decided to abort the transaction (e.g., due to deadlock).
  - Each transaction starts with `BEGIN` and ends with a response of `COMMITTED` or `ABORTED`.
    - The `COMMITTED` response can only come from a `COMMIT` request, but `ABORTED` could come from any request, which stops the transaction there (and rolls back any writes).
  - Each client still has only one operation outstanding at a time.
  - Each client has only one transaction outstanding at a time.
- A transaction is **committed** in an execution if it ends in `COMMITTED`.
- A transaction is **aborted** in an execution if it ends in `ABORTED`.
- A **serial order of committed transactions** of a transactional execution is a list of that execution's committed transactions where each committed transaction appears exactly once.

We discuss three specific transactional (multi-operation) consistency models:

- A transactional execution is **serializable** if there exists a serial order of the committed transactions of that execution such that (1) the responses to all get/put/append requests from committed transactions are the same as if the transactions were executed from the initial state one at a time in the given order, and each transaction's constituent operations are also executed in the order the client issued them.
  - Note that operations that are part of an aborted transaction are unconstrained. In particular, they can return results that are not consistent with the serial order.
- A transactional execution is **session serializable** if it is serializable and (2) the serial order agrees with the order in which each client issued its own committed transactions.
- A transactional execution is **strictly serializable** if it is serializable and (3) if a client receives `COMMITTED` for a transaction and then later some client (possibly the same client) sends `BEGIN` for a new transaction, then if the new transaction is also committed, it appears later in the serial order than the first transaction.
  - Note that "strictly serializable" implies "session serializable" because a client can only have one outstanding transaction at a time, so if a client commits one transaction and then begins a later one which also commits, then by (3) the later transaction will come later in the serial order.

2.  (1 point each) For each of the following transactional executions, say whether it is strictly serializable, session serializable but not strictly serializable, serializable but not session serializable, or not serializable. Assume that each execution starts from an empty key-value store. You do not need to justify your answer in any way; simply state which of the above options applies.

    Each line shows the client id, the transaction id, and a request and/or a response. If the request and its response are immediately adjacent to each other, we combine them on one line. Also, when a client has only one transaction, we omit the transaction id.

    - **(a)**

      - $C_1$, $T_1$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_1$, $T_1$: sends `Put(x, 1)`, receives `PutOk`
      - $C_1$, $T_1$: sends `COMMIT`, receives `COMMITTED`
      - $C_1$, $T_2$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_1$, $T_2$: sends `Get(x)`, receives `KeyNotFound`
      - $C_1$, $T_2$: sends `COMMIT`, receives `COMMITTED`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 4 events are evenly spaced, numbered 1 to 4 from the top. Client C1 has 2 operations: Put(x, 1) returning PutOk, from event 1 to event 2; Get(x) returning KeyNotFound, from event 3 to event 4. Dashed boxes show the transactions: T1 (client C1) from just before event 1 to between events 2 and 3; T2 (client C1) from between events 2 and 3 to just after event 4.](assets/problem-set-5/problem-sets-ps5-ps5-2a-intervals.svg)

    - **(b)**

      - $C_1$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_1$: sends `Put(x, 1)`, receives `PutOk`
      - $C_1$: sends `COMMIT`, receives `COMMITTED`
      - $C_2$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_2$: sends `Get(x)`, receives `KeyNotFound`
      - $C_2$: sends `COMMIT`, receives `COMMITTED`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 4 events are evenly spaced, numbered 1 to 4 from the top. Client C1 has 1 operation: Put(x, 1) returning PutOk, from event 1 to event 2. Client C2 has 1 operation: Get(x) returning KeyNotFound, from event 3 to event 4. Dashed boxes show the transactions: T1 (client C1) from just before event 1 to between events 2 and 3; T2 (client C2) from between events 2 and 3 to just after event 4.](assets/problem-set-5/problem-sets-ps5-ps5-2b-intervals.svg)

    - **(c)**

      - $C_1$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_2$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_1$: sends `Put(x, 1)`
      - $C_2$: sends `Get(x)`
      - $C_1$: receives `PutOk`
      - $C_2$: receives `GetResult(1)`
      - $C_2$: sends `Get(y)`
      - $C_1$: sends `Put(y, 1)`
      - $C_2$: receives `KeyNotFound`
      - $C_1$: receives `PutOk`
      - $C_1$: sends `COMMIT`, receives `COMMITTED`
      - $C_2$: sends `COMMIT`, receives `COMMITTED`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 8 events are evenly spaced, numbered 1 to 8 from the top. Client C1 has 2 operations: Put(x, 1) returning PutOk, from event 1 to event 3; Put(y, 1) returning PutOk, from event 6 to event 8. Client C2 has 2 operations: Get(x) returning GetResult(1), from event 2 to event 4; Get(y) returning KeyNotFound, from event 5 to event 7. Dashed boxes show the transactions: T1 (client C1) from just before event 1 to just after event 8; T2 (client C2) from just before event 1 to just after event 8.](assets/problem-set-5/problem-sets-ps5-ps5-2c-intervals.svg)

    - **(d)**

      - $C_1$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_2$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_1$: sends `Put(x, 1)`, receives `PutOk`
      - $C_1$: sends `COMMIT`, receives `COMMITTED`
      - $C_2$: sends `Get(x)`, receives `KeyNotFound`
      - $C_2$: sends `COMMIT`, receives `COMMITTED`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 4 events are evenly spaced, numbered 1 to 4 from the top. Client C1 has 1 operation: Put(x, 1) returning PutOk, from event 1 to event 2. Client C2 has 1 operation: Get(x) returning KeyNotFound, from event 3 to event 4. Dashed boxes show the transactions: T1 (client C1) from just before event 1 to between events 2 and 3; T2 (client C2) from just before event 1 to just after event 4.](assets/problem-set-5/problem-sets-ps5-ps5-2d-intervals.svg)

    - **(e)**

      - $C_1$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_1$: sends `Put(x, 1)`, receives `PutOk`
      - $C_2$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_2$: sends `Get(x)`, receives `GetResult(1)`
      - $C_2$: sends `COMMIT`, receives `COMMITTED`
      - $C_1$: sends `COMMIT`, receives `ABORTED`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 4 events are evenly spaced, numbered 1 to 4 from the top. Client C1 has 1 operation: Put(x, 1) returning PutOk, from event 1 to event 2. Client C2 has 1 operation: Get(x) returning GetResult(1), from event 3 to event 4. Dashed boxes show the transactions: T1 (client C1) from just before event 1 to just after event 4, which aborts; T2 (client C2) from between events 2 and 3 to just after event 4.](assets/problem-set-5/problem-sets-ps5-ps5-2e-intervals.svg)

    - **(f)**

      - $C_1$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_2$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_1$: sends `Put(x, 1)`
      - $C_2$: sends `Get(x)`
      - $C_1$: receives `PutOk`
      - $C_2$: receives `GetResult(1)`
      - $C_2$: sends `Get(y)`
      - $C_1$: sends `Put(y, 1)`
      - $C_2$: receives `KeyNotFound`
      - $C_1$: receives `PutOk`
      - $C_1$: sends `COMMIT`, receives `COMMITTED`
      - $C_2$: sends `COMMIT`, receives `ABORTED`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 8 events are evenly spaced, numbered 1 to 8 from the top. Client C1 has 2 operations: Put(x, 1) returning PutOk, from event 1 to event 3; Put(y, 1) returning PutOk, from event 6 to event 8. Client C2 has 2 operations: Get(x) returning GetResult(1), from event 2 to event 4; Get(y) returning KeyNotFound, from event 5 to event 7. Dashed boxes show the transactions: T1 (client C1) from just before event 1 to just after event 8; T2 (client C2) from just before event 1 to just after event 8, which aborts.](assets/problem-set-5/problem-sets-ps5-ps5-2f-intervals.svg)

    - **(g)**

      - $C_1$: sends `BEGIN`, receives `BEGIN_ACK`
      - $C_1$: sends `Put(x, 1)`, receives `PutOk`
      - $C_1$: sends `Get(x)`, receives `KeyNotFound`
      - $C_1$: sends `COMMIT`, receives `COMMITTED`

      ![Time interval diagram of the execution, with time flowing down, as a gray arrow on the right shows. Each operation is an I-beam from when it is sent (top bar) to when its response is received (bottom bar); the 4 events are evenly spaced, numbered 1 to 4 from the top. Client C1 has 2 operations: Put(x, 1) returning PutOk, from event 1 to event 2; Get(x) returning KeyNotFound, from event 3 to event 4. Dashed boxes show the transactions: T1 (client C1) from just before event 1 to just after event 4.](assets/problem-set-5/problem-sets-ps5-ps5-2g-intervals.svg)

3.  (2 points) Let $H$ be a transactional execution that contains only transactions that commit. The **projection** of $H$, written $P(H)$, is a *single-operation* execution obtained by deleting every `BEGIN` and `COMMIT` request and their responses, and deleting the transaction ids, but otherwise preserving all other events in the same order.

    Use the executions in problems 1(b), 1(c), 2(b), and 2(c) to show that there is a serializable transactional execution whose projection is not linearizable. Conversely, show that there is a non-serializable transactional execution whose projection is linearizable.

    You do not need to further justify your answers to 1(b), 1(c), 2(b), or 2(c). Instead, simply identify which pair of executions demonstrates which situation described above.

In lecture, we discussed the classical database technique of strict two-phase locking (2PL), which uses read-write locks on each key.

- Read-write locks support holding the lock in read mode or in write mode. Multiple transactions can simultaneously hold the lock in read mode, but when the lock is held in write mode, there can be no other holders of the lock in any mode.
- When a transaction tries to read a key, the database first acquires the lock for that key in read mode, waiting if necessary.
- When a transaction tries to write a key, the database first acquires the lock for that key in write mode, waiting if necessary.
- If a transaction already holds a lock in read mode but later decides to write to that key, it can "upgrade" its lock to write mode, waiting if necessary for any concurrent readers to release their read-mode locks on that key.
- A transaction holds all its locks until it commits or aborts, at which point it releases all of them.
- Deadlock occurs when there is a cycle of transactions all waiting for each other.

4.  Suppose we have the following transactions that execute concurrently.

    | T1 | T2 | T3 |
    | --- | --- | --- |
    | `BEGIN`<br>`v1 = get(x)`<br>`put(x, v1 + 10)`<br>`v2 = get(y)`<br>`put(y, v2 - 10)`<br>`if v2 - 10 < 0:`<br>` ABORT`<br>`else:`<br>` COMMIT` | `BEGIN`<br>`v1 = get(x)`<br>`put(x, v1 + 20)`<br>`v2 = get(y)`<br>`put(y, v2 - 20)`<br>`if v2 - 20 < 0:`<br>` ABORT`<br>`else:`<br>` COMMIT` | `BEGIN`<br>`v1 = get(x)`<br>`v2 = get(y)`<br>`COMMIT`<br>`print v1, v2` |

    `v1` and `v2` are local variables to each transaction.

    Initially, suppose that `x=10, y=20`.

    Assume the database uses strict two-phase locking to provide strict serializability. Also assume the database acquires locks in the order they appear in the transaction (e.g., `get(x)` acquires a read lock on `x`, and a later `put(x, ...)` upgrades it to a write lock).

    - **(a)** (2 points) List all possible pairs of values that could be printed by T3.

      Hint: Consider all possible strictly serializable executions of these three transactions.

    - **(b)** (2 points) Can executing just T1 and T2 concurrently produce a deadlock? (In other words, pretend T3 doesn't exist.) If yes, give an execution that deadlocks; if no, explain why not.

    - **(c)** (3 points) Can executing just T1 and T3 concurrently produce a deadlock? (In other words, pretend T2 doesn't exist.) If yes, give an execution that deadlocks; if no, explain why not.

## Part 2: Multi-site Databases

Recall the two-phase commit protocol for multi-site (i.e., distributed) transactions. Each transaction may access and modify data stored at multiple sites, called participants. There is a distinguished participant called the coordinator. We treat the coordinator as a logically separate role, even though in practice it is usually implemented on one of the participants.

A client begins the commit process by asking the coordinator for its transaction to try to commit it. The coordinator uses the two-phase commit protocol below.

Phase 1:

- The coordinator sends Prepare messages to every participant.
- When a participant receives a Prepare message, it can either:
  - Agree to commit by sending a PrepareOk message. It should keep holding its locks.
  - Abort the transaction by sending a PrepareNotOk message. It can immediately abort the transaction locally by rolling back any writes and releasing its locks.
- Phase 1 completes when the coordinator has received a prepare response (PrepareOk or PrepareNotOk) from every participant.
  - If a participant fails or takes too long to respond in this phase, the coordinator can use a timeout to just pretend the participant voted PrepareNotOk and abort the transaction. Handling coordinator failure is a little trickier and we will explore it more in the problems below.

Phase 2:

- If every participant replied PrepareOk, the coordinator decides to commit. If any replied PrepareNotOk, it decides to abort.
- The coordinator communicates the decision to all participants by sending them Commit or Abort messages.
- When a participant receives Commit or Abort, it commits or aborts the local effects of the transaction, releases its locks, and replies CommitAck or AbortAck.
- Phase 2 completes when the coordinator has a received an ack from all participants.
  - If a participant fails, the coordinator must continue to retry sending the decision forever, or have some mechanism for the participant to ask about it later if/when it recovers.

A participant has the right to abort a transaction at any time before it replies PrepareOk. After it replies PrepareOk, it must follow the decision of the coordinator. In particular, this means it must hold its locks until it receives the decision from the coordinator.

5.  Consider a classic multi-site database where each site is a single node with a disk. For the purposes of this problem, we use an atypical-for-552 fault model. The network fault model is normal: messages can be reordered, dropped, delayed, and duplicated. But the node fault model is crash-reboot, which means nodes might crash (and while crashed, they do not respond to messages) and might later reboot, at which point any data in memory is lost. When a node reboots, it can read its disk to recover.

    We assume disks do not fail. We model the disk as providing an append-only log of records. Appending a log record does *not* automatically make it durable. Instead, the database must also *flush* the log, which blocks until all records appended so far are durable. (This is similar to the `fsync()` system call on Unix.) If a node crashes, the log is guaranteed to contain all records that were flushed, plus some unknown (possibly empty!) prefix of the appended-but-not-flushed records.

    Suppose the multi-site database uses the two-phase *locking* strategy for concurrency control and the two-phase *commit* protocol for distributed transaction commit. Both of these algorithms can be adapted to use the disk to support recovery as follows.

    A participant uses the following log records:

    - `<LOCKED(READ, key)>`: the transaction took a read lock on `key`.
    - `<LOCKED(WRITE, key, value)>`: the transaction took a write lock on `key` in preparation for writing `value` to it.
    - `<PREPARED>`: the participant voted to commit the transaction.
    - `<COMMITTED>`: the participant learned that the transaction committed.
    - `<ABORTED>`: the participant aborted the transaction itself (before phase 2) or learned that the transaction aborted (in phase 2).

    Each log record also includes the transaction id of the relevant transaction.

    The coordinator uses the following log records:

    - `<COMMITTED>`: the coordinator decided to commit the transaction.
    - `<ABORTED>`: the coordinator decided to abort the transaction.
    - `<DONE>`: every participant has acknowledged the decision.

    Nodes flush their disks in the following cases:

    - Participants flush after appending `<PREPARED>`, before they reply PrepareOk.
    - The coordinator flushes after appending `<COMMITTED>`, before it sends Commit.
    - Participants flush after appending `<COMMITTED>` or `<ABORTED>`, before they reply CommitAck or AbortAck.

    After a participant flushes the `<COMMITTED>` log record, it performs the actions usually done at commit time in 2PL (i.e., apply the writes and release all locks). Similarly, after flushing `<ABORTED>`, a participant rolls back all writes and releases all locks.

    If the coordinator gets a PrepareOk for a transaction it doesn't know about, it replies Abort. (This is known as *presumed abort*.)

    A participant who has sent PrepareOk should retransmit PrepareOk repeatedly until it hears a decision from the coordinator. This way, the participant gets a response even if the coordinator crashes.

    When a participant reboots, it uses the log to categorize transactions into committed, aborted, or uncertain:

    - A transaction is committed if it has a `<COMMITTED>` record on disk.
    - A transaction is aborted if it has an `<ABORTED>` record on disk, or if it does *not* have a `<PREPARED>` record on disk (presumed abort).
    - A transaction is uncertain if it has a `<PREPARED>` record on disk but no `<COMMITTED>` or `<ABORTED>` record.

    After categorizing all transactions, the participant then:

    - Replays the writes of all committed transactions in the order they appear in the log. (The keys and values to write are stored in the `<LOCKED(WRITE, ...)>` records.)
    - Re-acquires all locks for uncertain transactions and retransmits PrepareOk for those transactions until it hears the decision from the coordinator.

    When a coordinator reboots, it retransmits decisions for each transaction with a `<COMMITTED>` or `<ABORTED>` record but no `<DONE>` record.

    For example, consider the following transaction $T$, which manipulates data `x` stored at participant A and `y` stored at participant B.

    | T |
    | --- |
    | `BEGIN`<br>`put(x, 1)`<br>`put(y, 2)`<br>`COMMIT` |

    ![Two sites, A and B, each a node with a disk. A stores x = 0 and B stores y = 0.](assets/problem-set-5/problem-sets-ps5-ps5-2pc-sites.svg)

    Coord is the coordinator. Here is an execution in which both participants vote to commit and nothing fails:

    - Client sends `BEGIN` to Coord, and Coord replies `BEGIN_ACK`.
    - Client sends `Put(x, 1)` to A. A takes a write lock on `x`, appends `<LOCKED(WRITE, x, 1)>`, and replies `PutOk`.
    - Client sends `Put(y, 2)` to B. B takes a write lock on `y`, appends `<LOCKED(WRITE, y, 2)>`, and replies `PutOk`.
    - Client sends `COMMIT` to Coord.
    - Coord sends Prepare to A and B.
    - A receives Prepare, appends `<PREPARED>`, flushes, and sends PrepareOk to Coord.
    - B receives Prepare, appends `<PREPARED>`, flushes, and sends PrepareOk to Coord.
    - Coord receives PrepareOk from A.
    - Coord receives PrepareOk from B.
    - Every participant has voted to commit, so Coord appends `<COMMITTED>`, flushes, sends `COMMITTED` to Client, and sends Commit to A and B.
    - A receives Commit, appends `<COMMITTED>`, flushes, sets `x` to 1, releases its lock on `x`, and sends CommitAck to Coord.
    - B receives Commit, appends `<COMMITTED>`, flushes, sets `y` to 2, releases its lock on `y`, and sends CommitAck to Coord.
    - Coord receives CommitAck from A.
    - Coord receives CommitAck from B.
    - Every participant has acknowledged the decision, so Coord appends `<DONE>`.

    This execution is visualized in the space-time diagram below.

    We use `<L(W, x, 1)>` as an abbreviation for `<LOCKED(WRITE, x, 1)>`, and similarly `<L(R, x)>` for `<LOCKED(READ, x)>`.

    ![Space-time diagram with lanes Client, Coord, A, and B, time running down. Client sends BEGIN to Coord, which replies BEGIN_ACK. Client sends Put(x, 1) to A, which appends \<LOCKED(WRITE, x, 1)\> and replies PutOk; then Put(y, 2) to B, which appends \<LOCKED(WRITE, y, 2)\> and replies PutOk. Client sends COMMIT to Coord. Coord sends Prepare to A and B; each appends \<PREPARED\>, flushes, and replies PrepareOk. Coord appends \<COMMITTED\>, flushes, sends COMMITTED to Client, and sends Commit to A and B; each appends \<COMMITTED\>, flushes, and replies CommitAck. Coord appends \<DONE\>.](assets/problem-set-5/problem-sets-ps5-ps5-2pc-commit.svg)

    At the end of this execution, the logs are:

    - Coord: `<COMMITTED>`, `<DONE>`
    - A: `<LOCKED(WRITE, x, 1)>`, `<PREPARED>`, `<COMMITTED>`
    - B: `<LOCKED(WRITE, y, 2)>`, `<PREPARED>`, `<COMMITTED>`

    ![The three logs at the end of the execution, oldest record at the top. Coord: \<COMMITTED\>, then \<DONE\> (dashed: not yet flushed). A: \<L(W, x, 1)\> (short for \<LOCKED(WRITE, x, 1)\>), \<PREPARED\>, \<COMMITTED\>. B: \<L(W, y, 2)\>, \<PREPARED\>, \<COMMITTED\>.](assets/problem-set-5/problem-sets-ps5-ps5-2pc-logs.svg)

    (2 points each) For each set of disk logs below, say whether it is reachable or not. If yes, describe an execution that reaches it. On the other hand, if it is not reachable, (1) describe an invariant that is false in this state, (2) explain in one sentence why the invariant is false in this state, and (3) explain in one sentence how the protocol ensures your invariant is an invariant.

    Remember that this problem uses the crash-reboot fault model for node failures and the usual network fault model.

    - **(a)**

      | Coord         | A             | B            |
      |---------------|---------------|--------------|
      | `<COMMITTED>` | `<L(W,x,1)>`  | `<L(W,y,2)>` |
      |               | `<PREPARED>`  | `<PREPARED>` |
      |               | `<COMMITTED>` |              |

      Logs for set (a): one column per node, oldest record at the top.

      ![The logs on three disks, Coord, A, and B, oldest record first. Coord: \<COMMITTED\>. A: \<L(W, x, 1)\> (short for \<LOCKED(WRITE, x, 1)\>), \<PREPARED\>, \<COMMITTED\>. B: \<L(W, y, 2)\> (short for \<LOCKED(WRITE, y, 2)\>), \<PREPARED\>.](assets/problem-set-5/problem-sets-ps5-ps5-2pc-reach-a.svg)

    - **(b)**

      | Coord         | A            | B            |
      |---------------|--------------|--------------|
      | `<COMMITTED>` | `<L(W,x,1)>` | `<L(W,y,2)>` |
      |               | `<PREPARED>` | `<ABORTED>`  |

      Logs for set (b): one column per node, oldest record at the top.

      ![The logs on three disks, Coord, A, and B, oldest record first. Coord: \<COMMITTED\>. A: \<L(W, x, 1)\> (short for \<LOCKED(WRITE, x, 1)\>), \<PREPARED\>. B: \<L(W, y, 2)\> (short for \<LOCKED(WRITE, y, 2)\>), \<ABORTED\>.](assets/problem-set-5/problem-sets-ps5-ps5-2pc-reach-b.svg)

    - **(c)**

      | Coord     | A             | B            |
      |-----------|---------------|--------------|
      | *(empty)* | `<L(W,x,1)>`  | `<L(W,y,2)>` |
      |           | `<PREPARED>`  | `<PREPARED>` |
      |           | `<COMMITTED>` |              |

      Logs for set (c): one column per node, oldest record at the top.

      ![The logs on three disks, Coord, A, and B, oldest record first. Coord: empty. A: \<L(W, x, 1)\> (short for \<LOCKED(WRITE, x, 1)\>), \<PREPARED\>, \<COMMITTED\>. B: \<L(W, y, 2)\> (short for \<LOCKED(WRITE, y, 2)\>), \<PREPARED\>.](assets/problem-set-5/problem-sets-ps5-ps5-2pc-reach-c.svg)

    - **(d)**

      | Coord     | A            | B            |
      |-----------|--------------|--------------|
      | *(empty)* | `<L(W,x,1)>` | `<L(W,y,2)>` |
      |           | `<PREPARED>` | `<PREPARED>` |
      |           | `<ABORTED>`  |              |

      Logs for set (d): one column per node, oldest record at the top.

      ![The logs on three disks, Coord, A, and B, oldest record first. Coord: empty. A: \<L(W, x, 1)\> (short for \<LOCKED(WRITE, x, 1)\>), \<PREPARED\>, \<ABORTED\>. B: \<L(W, y, 2)\> (short for \<LOCKED(WRITE, y, 2)\>), \<PREPARED\>.](assets/problem-set-5/problem-sets-ps5-ps5-2pc-reach-d.svg)

    - **(e)**

      | Coord         | A             | B            |
      |---------------|---------------|--------------|
      | `<COMMITTED>` | `<L(W,x,1)>`  | `<L(W,y,2)>` |
      |               | `<PREPARED>`  | `<PREPARED>` |
      |               | `<COMMITTED>` | `<ABORTED>`  |

      Logs for set (e): one column per node, oldest record at the top.

      ![The logs on three disks, Coord, A, and B, oldest record first. Coord: \<COMMITTED\>. A: \<L(W, x, 1)\> (short for \<LOCKED(WRITE, x, 1)\>), \<PREPARED\>, \<COMMITTED\>. B: \<L(W, y, 2)\> (short for \<LOCKED(WRITE, y, 2)\>), \<PREPARED\>, \<ABORTED\>.](assets/problem-set-5/problem-sets-ps5-ps5-2pc-reach-e.svg)

    - **(f)**

      | Coord     | A            | B            |
      |-----------|--------------|--------------|
      | *(empty)* | `<PREPARED>` | `<L(W,y,2)>` |

      Logs for set (f): one column per node, oldest record at the top.

      ![The logs on three disks, Coord, A, and B, oldest record first. Coord: empty. A: \<PREPARED\>. B: \<L(W, y, 2)\> (short for \<LOCKED(WRITE, y, 2)\>).](assets/problem-set-5/problem-sets-ps5-ps5-2pc-reach-f.svg)

    - **(g)**

      | Coord     | A         | B            |
      |-----------|-----------|--------------|
      | *(empty)* | *(empty)* | `<L(W,y,2)>` |
      |           |           | `<PREPARED>` |

      Logs for set (g): one column per node, oldest record at the top.

      ![The logs on three disks, Coord, A, and B, oldest record first. Coord: empty. A: empty. B: \<L(W, y, 2)\> (short for \<LOCKED(WRITE, y, 2)\>), \<PREPARED\>.](assets/problem-set-5/problem-sets-ps5-ps5-2pc-reach-g.svg)

6.  Same setup as problem 5. In the example execution, consider the point where Coord has received PrepareOk from A and B and appended `<COMMITTED>`, but has not yet flushed it. Call this point in the execution the **pre-continuation point**.

    - **(a)** (1 point) Starting from the pre-continuation point, suppose Coord crashes before its flush completes. Is there an execution from this point in which $T$ commits? Is there one in which $T$ aborts? Is there one in which $T$ never commits or aborts? Briefly justify your answers.

    - **(b)** (1 point) Starting again from the pre-continuation point, suppose instead that Coord crashes just after its flush of `<COMMITTED>` completes, before it sends any Commit. Is there an execution from this point in which $T$ commits? Is there one in which $T$ aborts? Is there one in which $T$ never commits or aborts? Briefly justify your answers.

    - **(c)** (1 point) Using the two previous parts, explain how we can tell from a bird's eye view when it is guaranteed that $T$ will not abort. What does this say about when it is safe for Coord to tell Client that $T$ committed?

7.  (3 points) Suppose we "optimize" the protocol from problem 5 by having a participant send PrepareOk as soon as it appends `<PREPARED>`, without waiting to flush. (This is likely to improve performance because flushing is slow.) Describe an execution of transaction $T$ in which $T$ commits at one participant and aborts at the other. In 1-2 sentences, explain what went wrong.

In the protocol so far, if the coordinator crashes and never reboots, then any uncertain participants are stuck. We say that 2PC *blocks* when the coordinator fails. The next two problems consider ways one might try to avoid blocking.

8.  (3 points) Suppose we "optimize" the protocol from problem 5 to avoid blocking as follows. Each participant sets a timer when it sends PrepareOk, and if it does not hear a decision from the coordinator within that time, it aborts the transaction by appending `<ABORTED>` to its log, flushing, rolling back writes, and releasing its locks. Describe an execution of $T$ in which $T$ commits at one participant and aborts at the other.

9.  (4 points) Suppose we "optimize" the protocol from problem 5 to avoid blocking in a different way. Each participant sets a timer when it sends PrepareOk, and if it does not hear a decision from the coordinator within that time, it asks the other participants what they know about $T$. Then they all act on the answers as follows:

    - If some participant has `<COMMITTED>` or `<ABORTED>`, they all follow that decision.
    - If some participant has not voted (it has no `<PREPARED>`), it aborts, and so do the others.
    - If every participant is uncertain, they all abort.

    Describe an execution of $T$ in which Client is told that $T$ committed, but $T$ aborts. Which of the three rules above causes the problem? Explain in 1-2 sentences why the participants cannot safely finish $T$ on their own in that case.

So far, we have used disks to implement two-phase commit in such a way that if a participant or coordinator crashes and reboots, it can recover while preserving serializability.

An alternative approach is to make each participant and the coordinator a Paxos group. Instead of a log on disk, we can use the Paxos log. Appending a record to the disk log is analogous to proposing it in Paxos. Flushing the disk log is analogous to waiting for the slot to be chosen.

10. We use the same log records as before, but now they are stored in the Paxos log instead of on disk. Each participant group applies chosen records in slot order.

    - **(a)** (2 points) Recall that a participant may abort a transaction on its own any time before it replies PrepareOk (for example, if it doesn't hear from the client for a while). Suppose a participant group adapts this to Paxos as follows. When the group's leader wants to abort on its own, it checks whether `<PREPARED>` has been chosen in its log. If not, it proposes `<ABORTED>`. Describe an execution of $T$ in which $T$ commits at one participant and aborts at the other.

    - **(b)** (3 points) Given the problem in part (a), how should the participant group adapt aborting on its own to Paxos so that this cannot happen? Explain in 1-2 sentences why your approach works.

11. (2 points) Suppose a Paxos group is serving as a participant in a distributed transaction, using your approach from problem 10. The group's leader has proposed these records, and they have been chosen:

    - `<L(R, x)>`
    - `<L(W, x, 1)>`
    - `<PREPARED>`

    The group is thus in the uncertain state where it has given up its right to abort the transaction but has not yet heard back from the coordinator about the decision.

    Suppose the participant group leader then proposes `<COMMITTED>`. Is it still possible for the transaction to abort? Why or why not?

## Part 3: 2PC in Lab 4

In lecture, we described how one can view Lab 4 Part 3 as an optimized version of two phase locking and two phase commit (on top of Paxos) for the case of non-interactive transactions with limited data flow within each transaction (just MultiGet, MultiPut, and Swap).

Assume we are using a version of the protocol where a transaction that attempts to acquire a lock that is already held immediately aborts.

12. (3 points) Suppose we "optimize" the protocol by removing two-phase commit entirely. Instead, the coordinating group simply executes the constituent operations separately, collects their results, and when they are all done, sends them back to the client.

    Give an example of an execution that violates linearizability (considering each transaction to be one big operation). In 1-2 sentences, explain why your execution is not linearizable.

13. (3 points) Suppose we "simplify" the protocol by removing the part that aborts a transaction that tries to acquire a lock that is already held. (And suppose we do not add any other way to detect or avoid deadlock.)

    Give an example execution that deadlocks forever. In other words, there is at least one transaction which is guaranteed never to finish executing, even if there are no failures from now on.

14. (2 points) Once a participant group has received the coordinator's decision about a transaction (Commit or Abort) and replied (CommitAck or AbortAck), the participant is done with its role in that transaction and can move on. For example, it could then reconfigure to a new configuration where it no longer owns the relevant data for the transaction.

    Suppose that the participant's CommitAck or AbortAck gets dropped. The coordinator retransmits its Commit or Abort, but the participant has already reconfigured to a new configuration and no longer holds the relevant data.

    Explain how the participant can safely respond to the retransmitted coordinator decision message so that the coordinator is not blocked forever.

15. (2 points) In class, we discussed a version of the protocol where reconfigurations cannot happen "in the middle" of a transaction. (In other words, a group that is currently participating in or coordinating a transaction does not immediately reconfigure, but waits until the transaction is complete before reconfiguring.)

    Suppose we "optimize" the protocol by allowing reconfigurations in the middle of a transaction, but we do this in a very naive way, where we simply don't change any of the transactional logic nor the reconfiguration logic.

    Describe at a high level an execution where the system either violates linearizability or deadlocks.

    (Hint: Reconfigurations move data. Transactions write data. Move the data out from under a pending write.)
