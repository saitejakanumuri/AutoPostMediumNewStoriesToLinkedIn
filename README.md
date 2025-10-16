
Hello All!
1. I have done a automation work that will auto create post on LinkedIn whenever I publish new stories on medium.
2. This works basically on reading Medium RSS Feed daily and checking any new articles are published on the current day.
3. I use windows, I use task scheduler to trigger the java program. Linux can use cron.
4. I am using a custom static template for creation of text-post copied from my friend's LinkedIn post.

Hello connections,

LinkedList - Data Structures theory[Medium Article Heading]

Key Topics:
✅ linkedlist-in-java[Tag1]
✅ dsa-problem[Tag2]
✅ quick-reads[Tag3]

Article Link: https://lnkd.in/gptZJVXx

Hope this helps!

#LinkedlistInJava #DsaProblem #QuickReads

@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@
LINKEDIN_CLIENT_ID
LINKEDIN_CLIENT_SECRET
MEDIUM_RSS_FEED_URL
LINKEDIN_ACCESS_TOKEN_URL
To use:
for this repo and 
1.create a application.properties file in /src/main/resources folder and add your above 4 properties.
2.for clientID,clientSecret you need to register app on linkedin https://developer.linkedin.com/
@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@

## Features
- Connects to LinkedIn via OAuth2
- Fetches new stories from Medium RSS feed
- Auto-posts LinkedIn updates
- Supports multiple accounts (future plan)

## Tech Stack
- Java (IntelliJ)
- Maven
- LinkedIn REST API
- RSS Feed Parser

## Usage
1. Configure your LinkedIn app credentials.
2. Run the app to authenticate and post.
3. Schedule or automate posting as needed.

In further,
1.  Integration with AI model, that creates the best template for the passed context.
2.  Add multiplatform support for automation like X, Threads.
