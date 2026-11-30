package com.audition.platform.api.dto;

public class TranslationQuotaPolicyPatchRequest {

    private Boolean autoTranslationEnabled;
    private Long globalDailyBilledCharacters;
    private Long globalMonthlyBilledCharacters;
    private Long userDailyBilledCharacters;
    private Long userMonthlyBilledCharacters;
    private Long agencyDailyBilledCharacters;
    private Long agencyMonthlyBilledCharacters;
    private Integer auditionForceCooldownSeconds;
    private Integer auditionForceMaxPerDay;
    private Integer agencyForceMaxPerDay;

    public Boolean getAutoTranslationEnabled() { return autoTranslationEnabled; }
    public void setAutoTranslationEnabled(Boolean autoTranslationEnabled) { this.autoTranslationEnabled = autoTranslationEnabled; }
    public Long getGlobalDailyBilledCharacters() { return globalDailyBilledCharacters; }
    public void setGlobalDailyBilledCharacters(Long globalDailyBilledCharacters) { this.globalDailyBilledCharacters = globalDailyBilledCharacters; }
    public Long getGlobalMonthlyBilledCharacters() { return globalMonthlyBilledCharacters; }
    public void setGlobalMonthlyBilledCharacters(Long globalMonthlyBilledCharacters) { this.globalMonthlyBilledCharacters = globalMonthlyBilledCharacters; }
    public Long getUserDailyBilledCharacters() { return userDailyBilledCharacters; }
    public void setUserDailyBilledCharacters(Long userDailyBilledCharacters) { this.userDailyBilledCharacters = userDailyBilledCharacters; }
    public Long getUserMonthlyBilledCharacters() { return userMonthlyBilledCharacters; }
    public void setUserMonthlyBilledCharacters(Long userMonthlyBilledCharacters) { this.userMonthlyBilledCharacters = userMonthlyBilledCharacters; }
    public Long getAgencyDailyBilledCharacters() { return agencyDailyBilledCharacters; }
    public void setAgencyDailyBilledCharacters(Long agencyDailyBilledCharacters) { this.agencyDailyBilledCharacters = agencyDailyBilledCharacters; }
    public Long getAgencyMonthlyBilledCharacters() { return agencyMonthlyBilledCharacters; }
    public void setAgencyMonthlyBilledCharacters(Long agencyMonthlyBilledCharacters) { this.agencyMonthlyBilledCharacters = agencyMonthlyBilledCharacters; }
    public Integer getAuditionForceCooldownSeconds() { return auditionForceCooldownSeconds; }
    public void setAuditionForceCooldownSeconds(Integer auditionForceCooldownSeconds) { this.auditionForceCooldownSeconds = auditionForceCooldownSeconds; }
    public Integer getAuditionForceMaxPerDay() { return auditionForceMaxPerDay; }
    public void setAuditionForceMaxPerDay(Integer auditionForceMaxPerDay) { this.auditionForceMaxPerDay = auditionForceMaxPerDay; }
    public Integer getAgencyForceMaxPerDay() { return agencyForceMaxPerDay; }
    public void setAgencyForceMaxPerDay(Integer agencyForceMaxPerDay) { this.agencyForceMaxPerDay = agencyForceMaxPerDay; }
}