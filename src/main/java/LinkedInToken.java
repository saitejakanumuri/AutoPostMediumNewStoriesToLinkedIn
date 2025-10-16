public class LinkedInToken {
    private String accessToken;
    private String refreshToken;
    private long accessTokenExpiry;
    private long refreshTokenExpiry;
    private String openId;

    //getters and setters
    public String getAccessToken(){return accessToken;}
    public void setAccessToken(String accessToken){this.accessToken=accessToken;}

    public String getRefreshToken(){return refreshToken;}
    public void setRefreshToken(String refreshToken){this.refreshToken= refreshToken;}

    public long getAccessTokenExpiry(){return accessTokenExpiry;}
    public void setAccessTokenExpiry(long accessTokenExpiry){this.accessTokenExpiry=accessTokenExpiry;}

    public long getRefreshTokenExpiry(){return refreshTokenExpiry;}
    public void setRefreshTokenExpiry(long refreshTokenExpiry){this.refreshTokenExpiry=refreshTokenExpiry;}

    public String getOpenId(){return openId;}
    public void setOpenId(String openId){this.openId=openId;}

}
