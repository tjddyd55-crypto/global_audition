package com.audition.platform.api.dto;

/**
 * GET /api/auth/me 의 data 페이로드 (프론트 SSOT)
 */
public class AuthMeDataDto {

    private String id;
    private String email;
    private String username;
    private String nickname;
    private String name;
    private String displayName;
    private String role;
    private String profileImageUrl;
    private String countryCode;
    private String timezone;
    /** 가입 시 요청 유형(APPLICANT | AGENCY). 접근 역할(role)과 다르다. */
    private String signupIntent;
    /** 최근 기획사 신청 상태(PENDING … APPROVED | REJECTED | SUSPENDED). 신청이 없으면 null. */
    private String agencyApplicationState;
    /** 기획사 신청 국가(ISO 2자). 신청이 없으면 null. */
    private String agencyCountryCode;
    /** 비밀번호 로그인이 켜져 있으면 true. 소셜 전용 계정은 false. */
    private Boolean passwordLoginEnabled;

    public String getSignupIntent() { return signupIntent; }
    public void setSignupIntent(String signupIntent) { this.signupIntent = signupIntent; }
    public String getAgencyApplicationState() { return agencyApplicationState; }
    public void setAgencyApplicationState(String agencyApplicationState) { this.agencyApplicationState = agencyApplicationState; }
    public String getAgencyCountryCode() { return agencyCountryCode; }
    public void setAgencyCountryCode(String agencyCountryCode) { this.agencyCountryCode = agencyCountryCode; }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getProfileImageUrl() {
        return profileImageUrl;
    }

    public void setProfileImageUrl(String profileImageUrl) {
        this.profileImageUrl = profileImageUrl;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public void setCountryCode(String countryCode) {
        this.countryCode = countryCode;
    }

    public String getTimezone() {
        return timezone;
    }

    public void setTimezone(String timezone) {
        this.timezone = timezone;
    }

    public Boolean getPasswordLoginEnabled() { return passwordLoginEnabled; }
    public void setPasswordLoginEnabled(Boolean passwordLoginEnabled) { this.passwordLoginEnabled = passwordLoginEnabled; }
}
