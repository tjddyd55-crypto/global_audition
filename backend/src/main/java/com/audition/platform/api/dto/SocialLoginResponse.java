package com.audition.platform.api.dto;

public class SocialLoginResponse {
    private String status;
    private AuthResponse session;
    private String signupTicket;
    private String email;
    private String name;
    private Boolean privateRelay;
    private String provider;

    public static SocialLoginResponse authenticated(AuthResponse session) {
        SocialLoginResponse res = new SocialLoginResponse();
        res.status = "AUTHENTICATED";
        res.session = session;
        return res;
    }

    public static SocialLoginResponse signupRequired(
            String ticket, String email, String name, boolean privateRelay, String provider) {
        SocialLoginResponse res = new SocialLoginResponse();
        res.status = "SIGNUP_REQUIRED";
        res.signupTicket = ticket;
        res.email = email;
        res.name = name;
        res.privateRelay = privateRelay;
        res.provider = provider;
        return res;
    }

    public String getStatus() { return status; }
    public AuthResponse getSession() { return session; }
    public String getSignupTicket() { return signupTicket; }
    public String getEmail() { return email; }
    public String getName() { return name; }
    public Boolean getPrivateRelay() { return privateRelay; }
    public String getProvider() { return provider; }
}
