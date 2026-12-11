Name      : Aaron Chen  
Student ID: aaronyc

# What is the paper's main argument?

The main idea of this paper is that a temporary failure can cause a distritubted system to enter a bad state, and the system may not recover even after the original problem is fixed. One example is a retry storm. When requests fail, clients retry, which increases the load on the system and causes even more failures. I think the interesting part is that the systems's own recovery mechanisms can acutally make things worse. The paper suggests that we need to consider these feedback loops when designing distributed systems.

# What is your reaction?

I agree that retries can sometimes make a system less stable, but in my experience, retries are very common in systems. I think retry is a simple and effective way to handle temporary failures. We usually limit the maximum number of retries, for example, to three, and use exponential backoff to avoid retrying too frequently. To me, the problem isn't retry itself, but how we implement it. I think retry is still a useful mechanism as long as we understand its risks.

# What do you want to discuss in class?

I want to ask my classmates whether limiting retries and using exponential backoff is enough to prevent metastable failures. e.g. if thousands of clients experience timeouts at the same time, event three retries per client could generate a lot of additional traffic. I think exponenetial backoff can help, but it may not completely solve the problem. Should we also use rate limiting or circuit breakers to protect the system?
