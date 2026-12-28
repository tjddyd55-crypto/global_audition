package com.audition.platform.api.dto.me;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.ArrayList;
import java.util.List;

public class MeProfileResponse {

    private String id;
    private String email;
    private String username;
    private String nickname;
    private String name;
    private String displayName;
    private String role;
    private String profileImageUrl;
    private String shortBio;
    private String bio;
    private String birthDate;
    private String nationality;
    private String introText;
    private List<String> categories = new ArrayList<>();
    private String featuredVideoId;
    private String careerText;
    private List<String> activityFields = new ArrayList<>();
    private List<MeUserSnsLinkDto> snsLinks = new ArrayList<>();
    /** ISO 3166-1 alpha-2. nationality 와 별개이며 UI 언어를 바꾸지 않는다. */
    private String countryCode;
    /** IANA 시간대. UI 언어와 무관하다. */
    private String timezone;
    /** MALE | FEMALE | 기타 허용 코드. 가입 시 받은 값을 프로필에서 확인·수정한다. */
    private String gender;
    private Boolean passwordLoginEnabled;

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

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

    public String getShortBio() {
        return shortBio;
    }

    public void setShortBio(String shortBio) {
        this.shortBio = shortBio;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public String getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(String birthDate) {
        this.birthDate = birthDate;
    }

    public String getNationality() {
        return nationality;
    }

    public void setNationality(String nationality) {
        this.nationality = nationality;
    }

    @JsonProperty("country")
    public String getCountry() {
        return nationality;
    }

    public List<String> getCategories() {
        return categories;
    }

    public void setCategories(List<String> categories) {
        this.categories = categories != null ? categories : new ArrayList<>();
    }

    public String getFeaturedVideoId() {
        return featuredVideoId;
    }

    public void setFeaturedVideoId(String featuredVideoId) {
        this.featuredVideoId = featuredVideoId;
    }

    public String getIntroText() {
        return introText;
    }

    public void setIntroText(String introText) {
        this.introText = introText;
    }

    public String getCareerText() {
        return careerText;
    }

    public void setCareerText(String careerText) {
        this.careerText = careerText;
    }

    public List<String> getActivityFields() {
        return activityFields;
    }

    public void setActivityFields(List<String> activityFields) {
        this.activityFields = activityFields != null ? activityFields : new ArrayList<>();
    }

    public List<MeUserSnsLinkDto> getSnsLinks() {
        return snsLinks;
    }

    public void setSnsLinks(List<MeUserSnsLinkDto> snsLinks) {
        this.snsLinks = snsLinks != null ? snsLinks : new ArrayList<>();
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
