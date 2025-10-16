import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.Properties;

/*
    This file handles the complete OAuth2.0 flow for LinkedIn token acquisition.
    It starts a local server, prints the authorization URL, waits for the callback,
    and exchanges the authorization code for access/refresh tokens.
 */

public class OAuthCallbackServer {
    private static final Logger log = LoggerFactory.getLogger(OAuthCallbackServer.class);
    private static String CLIENT_ID;
    private static String CLIENT_SECRET;
    private static String TOKEN_URL;
    private static final String REDIRECT_URI = "http://localhost:8080/callback";

    static {
        loadProperties();
    }

    private static void loadProperties() {
        Properties props = new Properties();
        try (InputStream input = OAuthCallbackServer.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (input != null) {
                props.load(input);
                CLIENT_ID = props.getProperty("LINKEDIN_CLIENT_ID");
                CLIENT_SECRET = props.getProperty("LINKEDIN_CLIENT_SECRET");
                TOKEN_URL = props.getProperty("LINKEDIN_ACCESS_TOKEN_URL");
                System.out.println("✅ Properties loaded from application.properties");
            } else {
                System.out.println("❌ application.properties not found in classpath");
                // Fallback to environment variables
                CLIENT_ID = System.getenv("LINKEDIN_CLIENT_ID");
                CLIENT_SECRET = System.getenv("LINKEDIN_CLIENT_SECRET");
                TOKEN_URL = System.getenv("LINKEDIN_ACCESS_TOKEN_URL");
            }
        } catch (IOException e) {
            System.out.println("❌ Error loading properties: " + e.getMessage());
            // Fallback to environment variables
            CLIENT_ID = System.getenv("LINKEDIN_CLIENT_ID");
            CLIENT_SECRET = System.getenv("LINKEDIN_CLIENT_SECRET");
            TOKEN_URL = System.getenv("LINKEDIN_ACCESS_TOKEN_URL");
        }
    }

    private volatile String authCode = null;
    private HttpServer server;

    public LinkedInToken performOAuthFlow() throws Exception {
        // Step 1: Build the authorization URL
        // Note: LinkedIn may not always provide refresh tokens in the initial response
        // They are typically provided when using certain grant types or scopes
        if (CLIENT_ID == null || CLIENT_ID.trim().isEmpty()) {
            throw new RuntimeException("CLIENT_ID is not configured. Please set LINKEDIN_CLIENT_ID in application.properties or environment variables.");
        }
        if (CLIENT_SECRET == null || CLIENT_SECRET.trim().isEmpty()) {
            throw new RuntimeException("CLIENT_SECRET is not configured. Please set LINKEDIN_CLIENT_SECRET in application.properties or environment variables.");
        }
        if (TOKEN_URL == null || TOKEN_URL.trim().isEmpty()) {
            throw new RuntimeException("TOKEN_URL is not configured. Please set LINKEDIN_ACCESS_TOKEN_URL in application.properties or environment variables.");
        }

        String authUrl = "https://www.linkedin.com/oauth/v2/authorization" +
                "?response_type=code" +
                "&client_id=" + URLEncoder.encode(CLIENT_ID, StandardCharsets.UTF_8) +
                "&redirect_uri=" + URLEncoder.encode(REDIRECT_URI, StandardCharsets.UTF_8) +
                "&scope=openid%20profile%20email%20w_member_social";

        System.out.println("🔗 Please visit this URL to authorize the application:");
        System.out.println(authUrl);
        System.out.println("⏳ Waiting for authorization callback...");

        // Step 2: Start the server and wait for callback
        startServer();
        waitForAuthCode();

        // Step 3: Exchange the authorization code for tokens
        return exchangeAuthCodeForToken(authCode);
    }

    private void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/callback", new CallbackHandler());
        server.start();
        System.out.println("✅ Callback server started at http://localhost:8080/callback");
    }

    private void waitForAuthCode() throws InterruptedException {
        // Wait for up to 5 minutes for the callback
        for (int i = 0; i < 300 && authCode == null; i++) {
            Thread.sleep(1000);
        }
        if (authCode == null) {
            throw new RuntimeException("Timeout waiting for authorization callback");
        }
    }

    private LinkedInToken exchangeAuthCodeForToken(String authCode) throws Exception {
        String formData = "grant_type=authorization_code" +
                "&code=" + URLEncoder.encode(authCode, StandardCharsets.UTF_8) +
                "&redirect_uri=" + URLEncoder.encode(REDIRECT_URI, StandardCharsets.UTF_8) +
                "&client_id=" + URLEncoder.encode(CLIENT_ID, StandardCharsets.UTF_8) +
                "&client_secret=" + URLEncoder.encode(CLIENT_SECRET, StandardCharsets.UTF_8);

        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(TOKEN_URL))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formData))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        log.info("reponse in exchangeAuthCode: "+response);
         System.out.println("🔍 DEBUG: Token exchange response status: " + response.statusCode());
        System.out.println("🔍 DEBUG: Token exchange response body: " + response.body());
        if (response.statusCode() != 200) {
            throw new RuntimeException("Token exchange failed with status " + response.statusCode() + ": " + response.body());
        }

        // Parse JSON response
        JSONObject json = new JSONObject(response.body());
        String accessToken = json.getString("access_token");
        long expiresInSeconds = json.getLong("expires_in");
        String idToken = json.optString("id_token", null);
        String refreshToken = json.optString("refresh_token", null);
        long refreshExpiresInSeconds = json.optLong("refresh_token_expires_in", 0);

        String openId = null;
        if (idToken != null && !idToken.isEmpty()) {
            // Decode JWT payload to get "sub" (OpenID)
            String[] parts = idToken.split("\\.");
            if (parts.length > 1) {
                String payloadJson = new String(java.util.Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
                JSONObject payload = new JSONObject(payloadJson);
                openId = payload.optString("sub", null);
            }
        }
        // Debug logging for token response
        System.out.println("🔍 Token Response Analysis:");
        System.out.println("  - Access Token: " + (accessToken != null ? "Present" : "Missing"));
        System.out.println("  - Expires In: " + expiresInSeconds + " seconds");
        System.out.println("  - Refresh Token: " + (refreshToken != null ? "Present" : "Missing (null)"));
        System.out.println("  - Refresh Token Expires In: " + refreshExpiresInSeconds + " seconds");
        System.out.println("✅ ID Token: " + idToken);
        System.out.println("✅ OpenID (sub): " + openId);

        if (refreshToken == null) {
            System.out.println("⚠️  WARNING: No refresh token received from LinkedIn.");
            System.out.println("   This means you'll need to re-authorize manually when the access token expires.");
            System.out.println("   Consider checking your LinkedIn app configuration for refresh token permissions.");
        }

        LinkedInToken token = new LinkedInToken();
        token.setAccessToken(accessToken);
        token.setRefreshToken(refreshToken);
        token.setAccessTokenExpiry(System.currentTimeMillis() + expiresInSeconds * 1000L);
        token.setRefreshTokenExpiry(System.currentTimeMillis() + refreshExpiresInSeconds * 1000L);
        token.setOpenId(openId);

        System.out.println("✅ Tokens acquired successfully!");
        server.stop(0);
        return token;
    }

    class CallbackHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            URI requestURI = exchange.getRequestURI();
            String query = requestURI.getQuery();

            if (query != null && query.contains("code=")) {
                // Extract the authorization code
                String[] params = query.split("&");
                for (String param : params) {
                    if (param.startsWith("code=")) {
                        authCode = param.substring(5);
                        break;
                    }
                }
            }

            String response = "Authorization successful! You can close this tab.";
            if (authCode != null) {
                response += "\n\n✅ Authorization code received: " + authCode;
            } else {
                response += "\n\n❌ No authorization code found in callback.";
            }

            System.out.println("🔑 OAuth Callback received: " + query);
            OutputStream os = exchange.getResponseBody();
            exchange.sendResponseHeaders(200, response.length());
            os.write(response.getBytes());
            os.close();
        }
    }

    // For standalone testing
    public static void main(String[] args) throws Exception {
        OAuthCallbackServer oauthServer = new OAuthCallbackServer();
        LinkedInToken token = oauthServer.performOAuthFlow();
        System.out.println("Access Token: " + token.getAccessToken());
    }
}
