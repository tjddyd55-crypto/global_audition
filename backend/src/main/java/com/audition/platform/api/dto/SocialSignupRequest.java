package com.audition.platform.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class SocialSignupRequest {
    @NotBlank
    private String signupTicket;
    @NotNull
    private SignupRequest profile;

    public String getSignupTicket() { return signupTicket; }
    public void setSignupTicket(String signupTicket) { this.signupTicket = signupTicket; }
    public SignupRequest getProfile() { return profile; }
    public void setProfile(SignupRequest profile) { this.profile = profile; }
}
