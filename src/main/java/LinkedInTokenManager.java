import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import java.util.Scanner;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.InputStream;
import java.io.IOException;
import java.util.Properties;

public class LinkedInTokenManager {
    private static final Logger log = LoggerFactory.getLogger(LinkedInTokenManager.class);
    private static final String TOKEN_FILE="tokens.json";
    private static String CLIENT_ID;
    private static String CLIENT_SECRET;
    private static String ACCESS_TOKEN_URL;
    private Gson gson = new Gson();
    private LinkedInToken token;

    static {
        loadProperties();
    }

    private static void loadProperties() {
        Properties props = new Properties();
        try (InputStream input = LinkedInTokenManager.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (input != null) {
                props.load(input);
                CLIENT_ID = props.getProperty("LINKEDIN_CLIENT_ID");
                CLIENT_SECRET = props.getProperty("LINKEDIN_CLIENT_SECRET");
                ACCESS_TOKEN_URL = props.getProperty("LINKEDIN_ACCESS_TOKEN_URL");
                log.info("Properties loaded from application.properties");
            } else {
                log.warn("application.properties not found in classpath, falling back to environment variables");
                // Fallback to environment variables
                CLIENT_ID = System.getenv("LINKEDIN_CLIENT_ID");
                CLIENT_SECRET = System.getenv("LINKEDIN_CLIENT_SECRET");
                ACCESS_TOKEN_URL = System.getenv("LINKEDIN_ACCESS_TOKEN_URL");
            }
        } catch (IOException e) {
            log.error("Error loading properties: " + e.getMessage());
            // Fallback to environment variables
            CLIENT_ID = System.getenv("LINKEDIN_CLIENT_ID");
            CLIENT_SECRET = System.getenv("LINKEDIN_CLIENT_SECRET");
            ACCESS_TOKEN_URL = System.getenv("LINKEDIN_ACCESS_TOKEN_URL");
        }
    }

    public LinkedInTokenManager(){
        log.info("LinkedInTokenManager constructor called");
        loadToken();
        log.info("token after loadToken: " + (token != null));
    }

    public void loadToken(){
        try{
            File file = new File(TOKEN_FILE);
            log.info("File searching for: "+file);
            if(file.exists()){
                //if tokens.json exists then maps the value with LinkedInToken class
                String content = new String(java.nio.file.Files.readAllBytes(file.toPath())).trim();
                log.info("file: "+file+" found reading contents in file ");
                if(content.isEmpty()){
                    System.out.println("Token file exists but is empty, performing OAuth flow");
                    file.delete(); // delete empty file
                    OAuthCallbackServer oauthServer = new OAuthCallbackServer();
                    token = oauthServer.performOAuthFlow();
                    saveToken();
                    System.out.println("Token obtained via OAuth: " + (token != null));
                } else {
                    token = gson.fromJson(content, LinkedInToken.class);
                    System.out.println("Token loaded from file: " + (token != null));
                }
            }else{
                //if file not exists then fetch the token using OAuthCallbackServer
                log.info("Token file does not exist, performing OAuth flow");
                System.out.println("🔍 DEBUG: About to call performOAuthFlow");
                OAuthCallbackServer oauthServer = new OAuthCallbackServer();
                token = oauthServer.performOAuthFlow();
                //persist the response in tokens.json file.
                saveToken();
                System.out.println("Token obtained via OAuth: " + (token != null));
            }
        }catch(Exception e){
            throw new RuntimeException("Failed to load Token", e);
        }
    }


    public void saveToken(){
        try{
            //the below line write the class properties in json
            java.nio.file.Files.write(new File(TOKEN_FILE).toPath(), gson.toJson(token).getBytes());
        }catch(Exception e) {
            throw new RuntimeException("Failed to Save Token");
        }
    }

    public boolean isAccessTokenExpired(){
        System.out.println("Checking if token is expired, token: " + (token != null));
        if (token == null) {
            System.out.println("Token is null, cannot check expiry");
            return true; // or throw exception?
        }
        //maintaining 3 min buffer as posting process shouldn't be broken in middle.
        long buffer = 3*60*1000;
        return token.getAccessTokenExpiry() <= (System.currentTimeMillis()+buffer);

    }

    public String getValidAccessToken(){
        if(isAccessTokenExpired()){
            refreshAccessToken();
        }
        return token.getAccessToken();
    }

    public String getOpenIdOfToken(){
        if(token!=null){
            return token.getOpenId();
        }
        return null;
    }

    public void refreshAccessToken(){
        if(token.getRefreshToken() == null){
            throw new RuntimeException("No refresh token available. You need to re-authorize the application manually.");
        }

        try{
            String formData = "grant_type=refresh_token"+
                    "&refresh_token="+URLEncoder.encode(token.getRefreshToken(),StandardCharsets.UTF_8)+
                    "&client_id="+URLEncoder.encode(CLIENT_ID,StandardCharsets.UTF_8)+
                    "&client_secret="+URLEncoder.encode(CLIENT_SECRET,StandardCharsets.UTF_8);
            HttpClient client = HttpClient.newHttpClient();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(ACCESS_TOKEN_URL))
                    .header("Content-Type","application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(formData))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            if(response.statusCode()!=200){
                throw new RuntimeException("Token refresh failed: "+response.body());
            }
            //Parse JSON response
            JSONObject json = new JSONObject(response.body());
            String accessToken = json.getString("access_token");
            long expiresInSeconds = json.getLong("expires_in");
            String refreshToken = json.optString("refresh_token",null);

            token.setAccessToken(accessToken);
            token.setAccessTokenExpiry(System.currentTimeMillis()+expiresInSeconds*1000L);
            if(refreshToken!=null){
                token.setRefreshToken(refreshToken);
            }
            saveToken();

        }catch(Exception e){
            throw new RuntimeException("Error refreshing access token",e);
        }
    }
}
