Name      : Aaron Chen  
Student ID: aaronyc
---

## Part 1: Virtual Time

### 1(a).

A, B, C, F, G, H, I, K, L

### 1(b).

L, M, N, E, H, I, J, D

### 2(a).

6

### 2(b).

6

### 2(c).

L=3, J=6, and I think they don't have a happens-before relationship, by the diagram, they are concurrent.

### 3(a).

M = [3, 4, 3]

### 3(b).

w = [3, 5, 0]

### 3(c).

L = [0, 2, 2], J = [3, 5, 0]. L has smaller S1 and S2 components but a larger S3 component than J. Neither vector is componentwise less than the other, so L and J are concurrent.

### 4.

If event X happens before event Y, then timestamp(X) < timestamp(Y). Since timestamp(X) = timestamp(Y), neither X happens before Y nor Y happens before X. Therefore, the two events are concurrent.

### 5.

If two distinct events occur on the same server, their vector clocks differ because the server increments its own component for every event.

If X occurs on S1 and Y occurs on S2, equal vector clocks would mean that Y has already heard about X and X has already heard about Y. This would require both X happens before Y and Y happens before X, which is impossible. Therefore, two distinct events cannot have equal vector clocks.

## Part 2: Impossibility

### 6.

I think it's still impossible because messages to and from C can also be lost.

We can use the same proof from lecture, removing the last delivered message one at a time, including messages involving C. Eventually, no messages are delivered, so C cannot help, and changing the inputs one at a time leads t oa violation of validity.

### 7.

Solvable, we can make B1 always follows B2's decision to reach consensus.

### 8.

Solvable. B2 decides its own input and sends it to B1 K+1 times. Since at most k messages can be lost, B1 eventually receives at least one copy and follows B2's decision. This satifies agreement, validity and termination.

## Part 3: Consistent Hashing

### 9(a).

G0: a, b, y

G1: x

G2: c, d, e, z

### 9(b).

G0: x, z

G1: b, d, e, y

G2: c

G3: a

According to above, there are 7 keys changed group when G3 was added.

### 9(c).

G0: c, x, z

G1: a, b, d, e, y

According to above, there are 8 keys changed group when G2 removed.

### 10(a).

G0: a, b, c, z

G1: d, e

G2: x, y

### 10(b).

Only key d moves from G1 to G3.

### 10(c).

Only key d and e move from G1 to G2.

### 11(a).

G0: b, x

G1: c, e

G2: d, y, z, a

### 11(b).

G0: x

G1: c

G2: d, y, a

G3: b, e, z

According to above, there are 3 keys change the group.

### 11(c).

G0: b, e, x

G2: c, d, y, z, a

Only key c and e change groups.

### 12(a).

G1: s1, s2, s3, s4

G2: s6, s7, s8

G3: s5, s9, s10

### 12(b).

G1: s1, s2

G2: s6, s7, s8

G3: s5, s9, s10

G4: s3, s4

### 12(c).

The busiest group in 12(b) handles 50% more requests than the least busy group.

If there are 11 groups and 10 shards, one group will have no shards and no workload. The number of shards should be much larger than the expected number of groups, so the workload can be balanced more evenly when groups join or leave.

### 13(a).

Hot key request precentage = 500 / (9999+500) ~= 4.76%

The hot key alone accounts for about 4.76% of the total workload. If each key is stored on only one group, that group must handle at least 4.76% of the work, exceeding the 1.1% limit.

### 13(b).

The total workload is 999,999 / 100 + 500 = 10,499.99 requests per second.

Each group handles 999,999 / 100 / 100 = 99.9999 requests per second from the other keys.

For a group with a copy of the hot key, its expected workload is 99.9999 + 500/r. It must be at most 1.1% of the total workload:

$$
99.9999 + \frac{500}{r} \le 0.011 \times 10{,}499.99
$$

$$
r \ge \frac{500}{0.011 \times 10{,}499.99 - 99.9999} \approx 32.26
$$

So the smallest r is 33. Each group with a copy handles about 1.097% of the total workload. Groups without a copy handle about 0.952%, so both are within the required 0.9% to 1.1% range.

## 13(c).

We can use a leader to order writes to the hot key. Before updating, it blocks reads and waits for ongoing reads to finish. It then updates all copies and waits for acknowledgments before allowing reads again and replying to the client. This prevents reads from returning inconsistent values during an update.

## Part 4: Dynamic Partitioning

### 14.

Let's assume key k has value "a" in shard s1, and G1 owns s1 in configuration 1.

1. Configuration 2 moves s1 from G1 to G2. Both groups enter reconfiguration.
2. G1 sends a ShardMove containing s1's data to G2, but the message is dropped.
3. G1 deletes the data without waiting for a ShardMoveAck and finishes reconfiguration. It has no other shards to receive or send.

G2 never received the data, and G1 has deleted its only copy. No group holds k's value anymore, so the data is permanently lost.

### 15.

Let's assume key k has value "a" in shard s1, which moves from G1 to G2 in configuration 2.

1. Both groups enter reconfiguration. G1 sends a ShardMove containing k = "a", but the message is delayed.
2. A client sends Append(k, "b") to G1. G1 executes it during reconfiguration and returns "ab".
3. G2 receives the delayed ShardMove, installs k = "a", and sends a ShardMoveAck. Both groups finish reconfiguration.
4. After receiving "ab", the client sends Get(k) to G2 and receives "a".

The append completed before the read started, so the read must return "ab". Returning "a" violates linearizability.

### 16.

Yes. For single-key operations on data owned by the same group in both configurations, that group can continue executing requests in order because reconfiguration does not transfer or replace that data. There is no ownership handoff for those keys, so allowing these operations does not violate linearizability.

### 17.

G1 and G3 cannot both serve the same shard: if a shard moves between them, G1 cannot finish reconfiguration until G3 participates in the transfer, which requires G3 to stop serving requests in configuration 1. They can serve different shards in different configurations without violating linearizability because each shard still has only one active owner.

### 18.

Let's assume key k starts with an empty string in shard s1, which G1 owns.

1. A client sends Append(k, "a") with sequence number 1 to G1.
2. G1 executes it, sets k = "a", and caches the result "a", but the response to the client is dropped. This is the only message drop.
3. Configuration 2 moves s1 to G2. The transfer succeeds, but G1 only sends the KVStore data, without the AMO state.
4. The client learns the new configuration and retries the same request with sequence number 1 at G2.
5. G2 has no record of the request, so it executes the append again and returns "aa".

The client submitted only one logical append, but without the AMO state G2 executes its retry again, so the returned value "aa" cannot be explained by executing that operation once.

### 19.

Let's assume all groups start in configuration 1, where G1 owns shard s1.

1. Configuration 2 moves s1 from G1 to G3. G1 and G3 learn configuration 2 and finish the transfer.
2. Configuration 3 moves s1 back from G3 to G1. Both groups learn configuration 3 and finish this transfer too.
3. Delay G2's configuration query responses throughout these steps. Its shard assignments do not change in either configuration, so neither transfer needs G2.

G1 is now in configuration 3, while G2 is still in configuration 1. Their configuration numbers differ by 2, even though G1 and G3 processed configurations in order.

### 20.

Let's assume all groups start in configuration 1, where G1 owns shard s1. Configuration 2 moves s1 to G2, and configuration 3 moves it from G2 to G3. No other shard assignments change.

1. Before configuration 3 is created, G1 and G3 learn configuration 2. G1 enters reconfiguration and sends s1 to G2, but delay these messages. G3 finishes configuration 2 immediately because its shards do not change.
2. After configuration 3 is created, G2's Query(-1) returns configuration 3. G2 jumps from configuration 1 to 3. It owns s1 in neither configuration, so it finishes without receiving or sending s1.
3. G3 learns configuration 3 and waits for s1 from G2, its owner in configuration 2.
4. Deliver G1's delayed ShardMove messages tagged with configuration 2. G2 ignores them because it has already moved to configuration 3.
5. G1 keeps retransmitting its configuration 2 ShardMove forever. Deliver every retry, but G2 still ignores it and never sends an acknowledgment.

G1 stays in reconfiguration forever, and G3 also waits for data that G2 never received. No messages need to be dropped; the initial delays are finite.

Processing configurations one at a time would require G2 to receive and acknowledge s1 in configuration 2 before moving it to G3 in configuration 3, preventing this skipped handoff.

