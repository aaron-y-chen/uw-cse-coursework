Name      : Aaron Chen  
Student ID: aaronyc

# What is the paper's main argument?

I think the concepts in this paper are pretty close to what we learned in class. Both cover Primary/Backup, Deterministic Replay, and the Output Rule, and we have also talked about Split Brain. The only part we haven't covered, I think, is shared storage, but our class uses an alternative approach, the view server, to handle this issue. Additionally, how to handle a slow backup wasn't mentioned in class either, if I remember correctly. Overall, the paper provides a solid foundation for understanding distributed systems.

# What is your reaction?

I disagree with the approach of slowing down the primary when the backup is slow. To me, that means sacrificing the customer experience in exchange for system stability. I think it could cause us to lose customers, and a system without customers is meaningless. Second, I think the way the paper handles the split-brain issue sounds inefficient. I believe there must be a more efficient way to resolve it.

# What do you want to discuss in class?

I want to ask my classmates what they think about the two issues I mentioned above: slow backups and split brain. Also, is our view server architecture better than using shared storage? I remember that we simply assumed the view server would never crash, which makes me wonder if it plays a similar role to shared storage.
