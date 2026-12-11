Name      : Aaron Chen  
Student ID: aaronyc
---

## Part 1: Single-Decree Paxos

1. Suppose $k=1$, $n=3$, and $l=1$. Describe an execution of single-decree Paxos that reaches a state where $D(Chosen(v))$ but not $K_L(Chosen(v))$, where $L$ is the one learner.

   - Recall from lecture that $D(x)$ means "looking down from a bird's eye view of the system, one can see that $x$ holds".

   - $K_N(x)$ means "node $N$ knows that $x$ holds"

```text
1. Proposer P1 starts a new proposal and sends Prepare (1a) with ballot (1, P1) to all acceptors.
2. Acceptors A1 and A2 receive the Prepare (1a) message.
3. A1 and A2 send PrepareResponse (1b) messages with `last_accepted=None` to P1.
4. P1 receives both 1b messages and sends Accept (2a) with ballot (1, P1) and value `v` to all acceptors.
5. A1 and A2 receive the Accept (2a) message and send AcceptResponse (2b) messages to Learner L.
6. The 2b messages are not delivered to Learner L.
```

2. For each state below, say whether the state is reachable or not. If yes, describe an execution that reaches it. On the other hand, if the state is not reachable, (1) describe an invariant that is false in this state, (2) explain in one sentence why the invariant is false in this state, and (3) explain in one sentence how the protocol ensures your invariant is an invariant.

   We omit some pieces of the state (often the proposer and learner). In that case, you should say whether there is *any* state matching the parts we did *not* omit that is reachable, or whether *all* such states are unreachable. (Still describing an execution or an invariant (and its explanation) as above.)

   Suppose $k=2$, $n=3$, and $l=2$, and let $P_1$ and $P_2$ be the proposers, $A_1$, $A_2$, and $A_3$ be the acceptors, and $L_1$ and $L_2$ be the learners. In the ordering of ballots, suppose $P_1 < P_2$. Let $v$ and $w$ be values such that $v \ne w$.

   - **(a)**

       - $A_1: (\mathtt{promised\_ballot} = (1, P_1), \mathtt{last\_accepted} = ((1, P_1), v))$

       - $A_2: (\mathtt{promised\_ballot} = (1, P_1), \mathtt{last\_accepted} = ((1, P_1), w))$

       - $A_3: (\mathtt{promised\_ballot} = \mathtt{None}, \mathtt{last\_accepted} = \mathtt{None})$

     ```text
     1. Unreachable.
     2. Invariant: For the same ballot, two acceptors can't accept different values.
     3. Violation: A1 and A2 have the same ballot (1, P1) in their `last_accepted`, but their values are different.
     4. Protocol guarantee: Each ballot belongs to a unique proposer, which proposes at most one value per ballot, so all acceptors accepting that ballot must accept the same value.
     ```

   - **(b)**

       - $A_1: (\mathtt{promised\_ballot} = (1, P_2), \mathtt{last\_accepted} = ((1, P_1), v))$

       - $A_2: (\mathtt{promised\_ballot} = (1, P_2), \mathtt{last\_accepted} = ((1, P_2), w))$

       - $A_3: (\mathtt{promised\_ballot} = \mathtt{None}, \mathtt{last\_accepted} = \mathtt{None})$

     ```text
     1. Unreachable.
     2. Invariant: If only two acceptors have ever sent 1b messages, those two acceptors can't accept different values.
     3. Violation: A3 has never sent a 1b message, but A1 and A2 have accepted different values.
     4. Protocol guarantee: Every proposal needs 1b messages from both of those acceptors, so a higher ballot must carry forward any value either has already accepted, and their promises block later acceptance of lower ballots.
     ```

   - **(c)**

       - $A_1: (\mathtt{promised\_ballot} = (1, P_1), \mathtt{last\_accepted} = ((1, P_1), v))$

       - $A_2: (\mathtt{promised\_ballot} = \mathtt{None}, \mathtt{last\_accepted} = ((1, P_1), v))$

       - $A_3: (\mathtt{promised\_ballot} = (1, P_1), \mathtt{last\_accepted} = \mathtt{None})$

     ```text
     Reachable.

     1. P1 starts ballot (1, P1) and sends 1a to all acceptors.
     2. A1 and A3 receive 1a and send 1b with `last_accepted=None`.
     3. P1 receives both 1b messages and sends 2a with value v.
     4. A1 and A2 receive 2a and accept v. Delay 1a to A2 and 2a to A3.
     5. A2's `promised_ballot` is still `None` because receiving 2a does not update it.
     ```

   - **(d)**

       - $A_1: (\mathtt{promised\_ballot} = (1, P_1), \mathtt{last\_accepted} = ((1, P_1), v))$

       - $A_2: (\mathtt{promised\_ballot} = \mathtt{None}, \mathtt{last\_accepted} = ((1, P_1), v))$

       - $A_3: (\mathtt{promised\_ballot} = \mathtt{None}, \mathtt{last\_accepted} = \mathtt{None})$

     ```text
     1. Unreachable.
     2. Invariant: If any acceptor has accepted a value, a majority of acceptors must already have sent 1b messages.
     3. Violation: Only A1 has a non-`None` `promised_ballot`, so only one acceptor has sent 1b, but A1 has accepted v.
     4. Protocol guarantee: A proposer sends 2a only after receiving a majority of 1b messages, and `promised_ballot` never returns to `None`.
     ```

   - **(e)**

       - $A_1: (\mathtt{promised\_ballot} = (1, P_1), \mathtt{last\_accepted} = ((1, P_1), v))$

       - $A_2: (\mathtt{promised\_ballot} = (1, P_2), \mathtt{last\_accepted} = ((1, P_2), w))$

       - $A_3: (\mathtt{promised\_ballot} = \mathtt{None}, \mathtt{last\_accepted} = \mathtt{None})$

     ```text
     1. Unreachable.
     2. Invariant: If an acceptor has accepted a value in ballot b, a majority of acceptors have promised ballots at least as high as b.
     3. Violation: A2 has accepted in ballot (1, P2), but only A2 has promised a ballot at least that high.
     4. Protocol guarantee: Sending 2a requires a majority of 1b messages for that ballot, and `promised_ballot` never decreases.
     ```

   - **(f)**

       - $A_1: (\mathtt{promised\_ballot} = (1, P_1), \mathtt{last\_accepted} = ((1, P_1), v))$

       - $A_2: (\mathtt{promised\_ballot} = (1, P_2), \mathtt{last\_accepted} = ((1, P_2), w))$

       - $A_3: (\mathtt{promised\_ballot} = (1, P_2), \mathtt{last\_accepted} = ((1, P_2), w))$

     ```text
     Reachable.

     1. P1 starts ballot (1, P1), and A1 and A2 receive its 1a messages.
     2. A1 and A2 send 1b with `last_accepted=None`, and P1 receives both responses.
     3. P1 sends 2a with value v, but delay all these messages.
     4. P2 starts ballot (1, P2), and A2 and A3 receive its 1a messages.
     5. A2 and A3 send 1b with `last_accepted=None`, and P2 receives both responses.
     6. P2 sends 2a with value w, and A2 and A3 receive it and accept w.
     7. Deliver P1's delayed 2a to A1, which accepts v.
     ```

3. Describe an execution where two different proposers have each received a majority of 1b messages in their current ballot, and every received 1b message has $\mathtt{last\_accepted} = \mathtt{None}$. (In other words, these two proposers both have the right to propose whatever value they want.)

   *Hint*: They will be proposers of different ballots.

```text
1. P1 starts ballot (1, P1) and sends 1a to all acceptors.
2. A1 and A2 receive 1a and send 1b with `last_accepted=None`.
3. P1 receives both 1b messages and sends 2a with value v, but delay all its 2a messages.
4. P2 starts ballot (1, P2) and sends 1a to all acceptors.
5. A1 and A2 receive P2's 1a and send 1b with `last_accepted=None`.
6. P2 receives both 1b messages and sends 2a with value w, but delay all its 2a messages too.

Both proposers have received a majority of 1b messages in their current ballot, and all those responses have `last_accepted=None`.
```

4. In the state reached by your execution from the previous problem, explain why at most one of the two proposers can get its value chosen.

   *Hint*: They are proposers of different ballots.

```text
A1 and A2 have already promised ballot `(1, P2)`, so they will reject P1's 2a messages for `(1, P1)`. P1 can only get A3 to accept its value, which is not a majority. Therefore, only P2's value can be chosen in these two ballots.
```

## Part 2: MultiPaxos

5. Describe an execution where a value has been chosen for slot 2 but no value is chosen (yet) in slot 1.

```text
1. N1 becomes leader after receiving a majority of 1b messages.
2. A client sends request r1, and N1 proposes it in slot 1.
3. Another client sends request r2, and N1 proposes it in slot 2.
4. Delay slot 1's 2a messages to N2 and N3, so at most N1 accepts r1.
5. Deliver slot 2's 2a messages to N1 and N2, and both send 2b for r2.

Slot 2 is chosen, but slot 1 is not chosen yet. The nodes still have to wait for slot 1 before executing slot 2.
```

6. Suppose that leaders attempt to deduplicate client requests as follows. When a leader receives a request, it first looks in its log to see if that request is already in the log, and if so, it ignores the request. Otherwise, it puts the request into the first available slot.

   Describe an execution where one client's requested value is chosen in two different slots (i.e., the same value is chosen in two different slots).

```text
1. N1 becomes leader in ballot (1, N1).
2. N1 receives request x and then request r, and proposes x in slot 1 and r in slot 2.
3. Only N1 accepts these proposals. Delay the 2a messages to N2 and N3.
4. N2 starts ballot (2, N2) and receives 1b messages from N2 and N3. Both report empty logs.
5. The client retransmits r. N2 does not have r in its log, so it proposes r in slot 1.
6. N2 and N3 accept r in slot 1 and send 2b, so r is chosen in slot 1.
7. N3 starts ballot (3, N3) and receives 1b messages from N1 and N3.
8. For slot 1, N3 picks r from ballot (2, N2), which is higher than N1's proposal for x.
9. For slot 2, N3 picks r from N1's accepted proposal in ballot (1, N1).
10. N3 proposes r in slot 2, and N1 and N3 accept it and send 2b.

The same request r is now chosen in both slot 1 and slot 2. Checking the log when a client request arrives does not prevent duplicates introduced by leader changes.
```

### What would go wrong

7. Using only finite message delays and reordering (and *not* node failures, message drops or duplicates) describe an infinite execution where no value is ever chosen even though clients are submitting requests.

```text
Let's assume the client keeps submitting requests, and N1 and N2 keep starting higher ballots.

1. N1 becomes leader in ballot (1, N1) and proposes a client request. Delay its 2a messages to the other nodes.
2. N2 starts ballot (2, N2). Deliver its 1a messages to all nodes, and deliver their 1b responses to N2.
3. Deliver N1's delayed 2a messages. N2 and N3 reject them because they have promised the higher ballot.
4. N2 proposes a request in its ballot. Delay its 2a messages to the other nodes.
5. N1 starts ballot (3, N1). Deliver its 1a messages to all nodes, and deliver their 1b responses to N1.
6. Deliver N2's delayed 2a messages. N1 and N3 reject them because they have promised the higher ballot.
7. Repeat these steps with increasing ballot numbers, alternating between N1 and N2.

For each proposal, at most the leader itself accepts it before the next ballot starts. Deliver any remaining messages during the next round, so every message has only a finite delay, but no proposal ever gets a majority.
```

8. Suppose, as in Problem 6, that leaders attempt to deduplicate client requests as follows. When a leader receives a request, it first looks in its log to see if that request is already in the log, and if so, it ignores the request. Otherwise, it puts the request into the first available slot.

   Further suppose that the leader did not propose no-ops for empty slots when it got elected. Describe a sequence of events (possibly including failures) that leads to a state from which a client retransmits a request forever and no further failures occur, but the system never executes the client's request.

```text
1. N1 becomes leader and receives request x followed by request r.
2. N1 proposes x in slot 1 and r in slot 2. Drop all slot 1's 2a messages before any node accepts x.
3. N1 and N2 accept r in slot 2, but neither can execute it because slot 1 is empty.
4. N1 crashes, and any remaining messages for x are dropped.
5. N3 becomes leader in a higher ballot using 1b messages from N2 and N3.
6. N3 learns that slot 2 contains r, but slot 1 is empty. It does not propose a no-op for slot 1.
7. N3 proposes r in slot 2, and N2 and N3 accept it and learn that it is chosen.
8. From now on, no further failures occur, and the client keeps retransmitting r.
9. N3 sees r in slot 2 and ignores each retransmission. No other client submits a new request.

Slot 1 stays empty forever, so the system can't execute r in slot 2 even though the client keeps retrying.
```

9. Suppose that when a leader is elected, instead of proposing no-ops in the empty slots below its highest non-empty slot, it immediately treats those slots as chosen with a no-op (skipping phase 2 for them). Describe an execution of this modified system that violates linearizability.

```text
Let's assume `foo` is initially empty, and the two requests below come from different clients.

1. N1 becomes leader in ballot (1, N1).
2. C1 sends Append("foo", "a"), and N1 proposes it in slot 1. Only N1 accepts it.
3. C2 sends Append("foo", "b"), and N1 proposes it in slot 2. Only N2 accepts it.
4. N2 becomes leader in ballot (2, N2) using 1b messages from N2 and N3.
5. These responses report slot 1 as empty and slot 2 as containing Append("foo", "b").
6. N2 treats slot 1 as a chosen no-op without running phase 2.
7. N2 proposes Append("foo", "b") in slot 2. N2 and N3 accept it, and their 2b messages reach N2.
8. N2 skips slot 1, executes slot 2, and returns "b" to C2. Delay the 2b messages to N3 so it has not executed either slot.
9. N3 becomes leader in ballot (3, N3) using 1b messages from N1 and N3.
10. N1 reports Append("foo", "a") in slot 1, so N3 proposes it in slot 1.
11. N1 and N3 accept it and send 2b. N3 learns it is chosen, executes it, and returns "a" to C1.

If C1's append came first, C2 should get `"ab"`. If C2's append came first, C1 should get `"ba"`. Since they get `"a"` and `"b"`, neither order works, so the execution is not linearizable.
```

10. Consider the following "optimization" to MultiPaxos. If the leader receives a client request that is read-only (e.g. `Get` in a key-value store), it immediately executes the request on its current copy of the state machine and sends the response to the client. Describe an execution of this "optimized" system that violates linearizability.

    To show a linearizability violation, describe an execution where clients submit requests, MultiPaxos executes those requests (you should describe the events required for MultiPaxos to do this as well), and clients get responses, but those responses are not linearizable. To show that a set of requests/responses is not linearizable, you must explain why there is no possible global order for the operations, as in problem set 2.

    *Hint*: There might be multiple nodes that think they are the leader.

```text
Let's assume `foo` is initially empty.

1. N1 becomes leader in ballot (1, N1).
2. Delay messages between N1 and the other two nodes, so N1 still thinks it is the leader.
3. N2 becomes leader in ballot (2, N2) using 1b messages from N2 and N3.
4. C1 sends Append("foo", "a"). Deliver the request to N2.
5. N2 proposes it in slot 1, and N2 and N3 accept it and send 2b.
6. N2 receives both 2b messages, executes the append, and returns "a" to C1.
7. After C1 receives that response, C2 sends Get("foo"). Deliver it to N1.
8. N1 executes the read immediately on its old state and returns KeyNotFound().

The append completed before the read started, so the only possible order is `Append("foo", "a") -> Get("foo")`. The read must return `"a"`, but N1 returns `KeyNotFound()`, so the execution is not linearizable.
```

11. Suppose we try to "optimize" the protocol by eliminating phase 1. Any node can declare itself the leader of any ballot consisting of a sequence number and its own node name that is higher than any ballot that node has ever participated in. Describe an execution of this "optimized" system where two different values are chosen in the same slot. Then explain in one or two sentences how phase 1 prevents this in the unmodified protocol.

```text
1. N1 declares itself leader of ballot (1, N1) without running phase 1.
2. N1 proposes value v in slot 1. N1 and N2 accept it and send 2b, so v is chosen.
3. N3 declares itself leader of ballot (2, N3) without running phase 1.
4. N3 proposes a different value w in slot 1.
5. N2 and N3 accept w because its ballot is higher, and both send 2b.

Both v and w are chosen in slot 1. Phase 1 would make N3 collect 1b messages from a majority, which must overlap the majority that accepted v, so N3 would have to carry forward v instead of choosing w.
```

12. For this problem, consider the protocol including garbage collection and heartbeats. Suppose we "optimize" garbage collection so that the leader declares a slot and value to be garbage as soon as it executes that value on its copy of the state machine, and then the leader then informs all nodes via a new "hey this is garbage" message that the nodes should delete the data in the slot and never consider that slot again. Describe an execution where one node crashes and the system reaches a state where the only remaining two nodes are missing slot data that they need to make further progress.

```text
Let's assume `foo` is initially empty.

1. N1 becomes leader and receives Append("foo", "a") from a client.
2. N1 proposes it in slot 1. N1 and N2 accept it and send 2b, so the request is chosen.
3. Deliver both 2b messages to N1, but drop the messages that would let N2 and N3 learn the chosen value.
4. N1 executes the append and returns "a" to the client. The client stops retrying.
5. N1 sends "hey this is garbage" for slot 1 to N2 and N3.
6. N2 and N3 receive the message and discard slot 1's data without executing its value.
7. Drop any remaining old 2a/2b messages for slot 1, and N1 crashes.
8. N2 and N3 are still alive, but neither has executed slot 1 or kept its value.

N2 and N3 can't reconstruct the application state after slot 1, so they can't correctly execute later requests. Garbage collection should wait until every node has executed the slot, unless there is another way to recover the missing state, such as a snapshot.
```
