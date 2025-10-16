import java.net.URI;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;
import okhttp3.*;
import org.json.JSONObject;
import java.io.*;
import java.lang.reflect.Type;
import java.net.URL;
import java.nio.file.*;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.charset.StandardCharsets;

/*
    Additional Tasks:
    In addition, we can integrate AI to generate targeted template according to categories mentioned in medium stories.
    https://www.linkedin.com/company/medium2linkedin/about/?viewAsMember=true

    References:
    1. Here it is only require OAuth2.0 flow, not openID Connect.
    2. OAuth2.0 allows application to give access to post instead of user. - current application used.
    3. OpenID Connect is useful when your building application want to allow signin via LinkedIn.
    4. If you want to know about Oauth2.0 and first step is to capture Authorization code that requires any server. follow below doc:
    https://learn.microsoft.com/en-us/linkedin/shared/authentication/sample-applications
    or check simple OAuthCallbackServer.java that starts simple server in your mentioned port.


 */

public class AutomateMediumToLinkedIn{
    private static final Logger log = LoggerFactory.getLogger(AutomateMediumToLinkedIn.class);
    private static LinkedInTokenManager tokenManager;
    private static final String MEDIUM_RSS_FEED_URL = System.getenv("MEDIUM_RSS_FEED_URL") != null ?
        System.getenv("MEDIUM_RSS_FEED_URL") : "https://medium.com/feed/@saitejakanumuri29565";
    private static String LINKEDIN_URN;
    private static final String STATE_FILE="StoriesPosted.json";
    private static final OkHttpClient client = new OkHttpClient();
    private static final Gson gson = new Gson();

    public static void main(String[] args) throws Exception {
        // Check for required environment variables
        if (MEDIUM_RSS_FEED_URL == null || MEDIUM_RSS_FEED_URL.trim().isEmpty()) {
            log.error("❌ MEDIUM_RSS_FEED_URL environment variable is not set!");
            log.error("Please set the environment variable: MEDIUM_RSS_FEED_URL=https://medium.com/feed/@yourusername");
            System.exit(1);
        }

        log.info("Initializing LinkedInTokenManager");
        tokenManager = new LinkedInTokenManager();
        log.info("tokenManager initialized: " + (tokenManager != null));

        log.info("Checking for today's new stories posted in Medium to upload");
        boolean processStatus = checkForNewStoriesOnMedium();
        log.info("All stories are posted");

    }

    private static boolean checkForNewStoriesOnMedium(){
        try{
            Set<String> alreadyPostedLinks = getAlreadyPostedStoriesLinks();
            log.info("#################################################");
            log.info("already Posted Links: "+alreadyPostedLinks);
            log.info("#################################################");
            Set<String> newStoriesLinks = new HashSet<>();
//            log.info("Rss url: "+MEDIUM_RSS_FEED_URL);
            URL mediumRSSFeedUrl = new URL(MEDIUM_RSS_FEED_URL);
            SyndFeedInput input = new SyndFeedInput();
            SyndFeed feed = input.build(new XmlReader(mediumRSSFeedUrl));
            int i=1;
            for(SyndEntry entry: feed.getEntries()){
                String link = entry.getLink();

//                log.info("Entry "+(i++)+" "+link);
                //check if curr link not in already posted links
                if(!alreadyPostedLinks.contains(link)){
//                    log.info("Printing feed entry "+entry);
                    createLinkedInPost(entry);
                    log.info("new story posted link: "+link);
                    newStoriesLinks.add(link);
                }
            }

            if(!newStoriesLinks.isEmpty()){
                //add currlinks posted to already posted links set.
                alreadyPostedLinks.addAll(newStoriesLinks);
                //save all
                saveAllPostedLinks(alreadyPostedLinks);
            }
        }catch(Exception e){
            //log.info("Error occured " +e);
            e.printStackTrace();
            return false;
        }
        return true;
    }

    private static void createLinkedInPost(SyndEntry entry) throws Exception{
        String postText = LinkedInPostTemplate.generatePost(entry);
        /*
        refer link for body structure
        https://learn.microsoft.com/en-us/linkedin/consumer/integrations/self-serve/share-on-linkedin?context=linkedin%2Fconsumer%2Fcontext#share-content
         */
        log.info("post text template "+postText);

        Map<String,Object> body = new LinkedHashMap<>();

        try{
            LINKEDIN_URN = fetchPersonURN();
        }catch(Exception e){
            log.info("Error in fetchPersonURN");
            throw e;
        }
        /* https://learn.microsoft.com/en-us/linkedin/consumer/integrations/self-serve/share-on-linkedin?context=linkedin%2Fconsumer%2Fcontext
        checkout for request body schema -old not used now giving responseCode 403
         */
        body.put("author",LINKEDIN_URN);
        body.put("commentary",postText);
        body.put("visibility","PUBLIC");
        Map<String,Object> feedDistribution = Map.of("feedDistribution","MAIN_FEED");
        body.put("distribution",feedDistribution);
        body.put("lifecycleState","PUBLISHED");
        /*
        Map<String,Object> commentary = Map.of("text",postText);
        Map<String,Object> shareContent = Map.of("shareCommentary",commentary,
                "shareMediaCategory","NONE");

        Map<String,Object> specificContent = Map.of("com.linkedin.ugc.shareContent",shareContent);
        body.put("specificContent",specificContent);
        body.put("visibility",Map.of("com.linkedin.ugc.MemberNetworkVisibility","PUBLIC"));

        depreceated API request body format
         */
        RequestBody requestBody = RequestBody.create(
                gson.toJson(body),
                MediaType.parse("application/json")
        );
        log.info("body before posting: "+gson.toJson(body).toString());
        String accessToken=tokenManager.getValidAccessToken();
       /* Request request = new Request.Builder()
                .url("https://api.linkedin.com/v2/ugcPosts")
                .addHeader("Authorization","Bearer "+ accessToken)
                .addHeader("X-Restli-Protocol-Version","2.0.0")
                .post(requestBody)
                .build();
        DEPRECIATED
        */
        Request request = new Request.Builder()
                .url("https://api.linkedin.com/rest/posts")
                .addHeader("Authorization","Bearer "+ accessToken)
                .addHeader("X-Restli-Protocol-Version","2.0.0")
                .addHeader("LinkedIn-Version", "202509")
                .post(requestBody)
                .build();
        try(Response response = client.newCall(request).execute()){
            // 200,201-true 400,401,403,404,500 - false
            if(response.isSuccessful()){
                log.info("Posted on LinkedIn: "+entry.getTitle());
            }else{
                log.info("Failed to post on Linkedin response code: "+response.code()+" "+response.message());
                log.info(response.body().string());
                throw new RuntimeException("Failed request");
            }
        }catch(Exception e){
            e.printStackTrace();
        }
    }

    private static Set<String> getAlreadyPostedStoriesLinks(){
        //here we use gson package from java lib to read json file content and convert to java data type from package.json file
        try{
            if(!Files.exists(Paths.get(STATE_FILE))) return new HashSet<>();
            String json = Files.readString(Paths.get(STATE_FILE));
            Type type = new TypeToken<Set<String>>(){}.getType();
            Set<String> result = gson.fromJson(json,type);
            if(result == null) return new HashSet<>();
            return result;
        }catch(IOException e){
            log.info("Error while reading json file contents");
            return new HashSet<>();
        }
    }

    private static String fetchPersonURN() throws Exception {
        String personURN="";
        String openId = tokenManager.getOpenIdOfToken();
        if(openId!=null){
            log.info("OpenID available from accessToken response urn:li:person:"+openId);
            return ("urn:li:person:"+openId);
        }
        String accessToken = tokenManager.getValidAccessToken();
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(new URI("https://api.linkedin.com/v2/me"))
                    .header("Authorization", "Bearer " + accessToken)
                    .build();
            HttpClient client1 = HttpClient.newHttpClient();
            HttpResponse<String> response = client1.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject obj = new JSONObject(response);
            log.info("Response for fetchPersonURN: "+response);
            String idToken = obj.optString("id_token",null);
            if (idToken == null || idToken.isEmpty()) {
                throw new IllegalArgumentException("id_token is null or empty");
            }
            // Split the JWT into three parts: header.payload.signature
            String[] parts = idToken.split("\\.");
            if (parts.length < 2) {
                throw new IllegalArgumentException("Invalid id_token format");
            }
            // Decode the payload (second part)
            String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            // Parse the JSON payload
            JSONObject payload = new JSONObject(payloadJson);
            // Extract the 'sub' field
            String sub = payload.optString("sub", null);
            if (sub == null) {
                throw new IllegalStateException("No 'sub' claim found in id_token payload");
            }
            personURN = "urn:li:person:"+sub;
            log.info("Person URN formatted: "+personURN);
        }catch(Exception e){
            log.info("Exception while fetching URN");
            e.printStackTrace();
            throw e;
        }
        return personURN;
    }

    private static void saveAllPostedLinks(Set<String> allLinks){
        try{
            Files.writeString(Paths.get(STATE_FILE),gson.toJson(allLinks),StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING);
        }catch(IOException e){
            log.info("Error while writing all links in json file");
            e.printStackTrace();
        }
    }
}


