package com.audition.platform.api.dto;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** 슈퍼관리자 번역 할당량: admin·env 상한·적용값·사용량. */
public class TranslationQuotaPolicyView {

    private boolean autoTranslationEnabled;
    private List<String> activeTranslationTargets = new ArrayList<>();
    private int autoTranslationTargetCount;
    private String viewingDefault;
    private String agencyUiLocale;
    private String superAdminUiLocale;
    private List<String> publicSelector = new ArrayList<>();
    private List<String> uiLocales = new ArrayList<>();
    private long globalMonthlyCostMicroUsd;

    private long adminGlobalDailyBilledCharacters;
    private long adminGlobalMonthlyBilledCharacters;
    private long adminUserDailyBilledCharacters;
    private long adminUserMonthlyBilledCharacters;
    private long adminAgencyDailyBilledCharacters;
    private long adminAgencyMonthlyBilledCharacters;
    private int adminAuditionForceCooldownSeconds;
    private int adminAuditionForceMaxPerDay;
    private int adminAgencyForceMaxPerDay;

    private long ceilingGlobalDailyBilledCharacters;
    private long ceilingGlobalMonthlyBilledCharacters;
    private long ceilingUserDailyBilledCharacters;
    private long ceilingUserMonthlyBilledCharacters;
    private long ceilingAgencyDailyBilledCharacters;
    private long ceilingAgencyMonthlyBilledCharacters;
    private int ceilingAuditionForceCooldownSeconds;
    private int ceilingAuditionForceMaxPerDay;
    private int ceilingAgencyForceMaxPerDay;

    private long effectiveGlobalDailyBilledCharacters;
    private long effectiveGlobalMonthlyBilledCharacters;
    private long effectiveUserDailyBilledCharacters;
    private long effectiveUserMonthlyBilledCharacters;
    private long effectiveAgencyDailyBilledCharacters;
    private long effectiveAgencyMonthlyBilledCharacters;
    private int effectiveAuditionForceCooldownSeconds;
    private int effectiveAuditionForceMaxPerDay;
    private int effectiveAgencyForceMaxPerDay;

    private long usageDailyBilledCharacters;
    private long usageMonthlyBilledCharacters;
    private long estimatedCostMicroUsd;
    private Long remainingDailyCharacters;
    private Long remainingMonthlyCharacters;
    private boolean overDailyLimit;
    private boolean overMonthlyLimit;
    private String usageMonth;
    private Instant updatedAt;

    public boolean isAutoTranslationEnabled() { return autoTranslationEnabled; }
    public void setAutoTranslationEnabled(boolean autoTranslationEnabled) { this.autoTranslationEnabled = autoTranslationEnabled; }
    public List<String> getActiveTranslationTargets() { return activeTranslationTargets; }
    public void setActiveTranslationTargets(List<String> activeTranslationTargets) { this.activeTranslationTargets = activeTranslationTargets; }
    public int getAutoTranslationTargetCount() { return autoTranslationTargetCount; }
    public void setAutoTranslationTargetCount(int autoTranslationTargetCount) { this.autoTranslationTargetCount = autoTranslationTargetCount; }
    public String getViewingDefault() { return viewingDefault; }
    public void setViewingDefault(String viewingDefault) { this.viewingDefault = viewingDefault; }
    public String getAgencyUiLocale() { return agencyUiLocale; }
    public void setAgencyUiLocale(String agencyUiLocale) { this.agencyUiLocale = agencyUiLocale; }
    public String getSuperAdminUiLocale() { return superAdminUiLocale; }
    public void setSuperAdminUiLocale(String superAdminUiLocale) { this.superAdminUiLocale = superAdminUiLocale; }
    public List<String> getPublicSelector() { return publicSelector; }
    public void setPublicSelector(List<String> publicSelector) { this.publicSelector = publicSelector; }
    public List<String> getUiLocales() { return uiLocales; }
    public void setUiLocales(List<String> uiLocales) { this.uiLocales = uiLocales; }
    public long getGlobalMonthlyCostMicroUsd() { return globalMonthlyCostMicroUsd; }
    public void setGlobalMonthlyCostMicroUsd(long globalMonthlyCostMicroUsd) { this.globalMonthlyCostMicroUsd = globalMonthlyCostMicroUsd; }
    public long getAdminGlobalDailyBilledCharacters() { return adminGlobalDailyBilledCharacters; }
    public void setAdminGlobalDailyBilledCharacters(long v) { this.adminGlobalDailyBilledCharacters = v; }
    public long getAdminGlobalMonthlyBilledCharacters() { return adminGlobalMonthlyBilledCharacters; }
    public void setAdminGlobalMonthlyBilledCharacters(long v) { this.adminGlobalMonthlyBilledCharacters = v; }
    public long getAdminUserDailyBilledCharacters() { return adminUserDailyBilledCharacters; }
    public void setAdminUserDailyBilledCharacters(long v) { this.adminUserDailyBilledCharacters = v; }
    public long getAdminUserMonthlyBilledCharacters() { return adminUserMonthlyBilledCharacters; }
    public void setAdminUserMonthlyBilledCharacters(long v) { this.adminUserMonthlyBilledCharacters = v; }
    public long getAdminAgencyDailyBilledCharacters() { return adminAgencyDailyBilledCharacters; }
    public void setAdminAgencyDailyBilledCharacters(long v) { this.adminAgencyDailyBilledCharacters = v; }
    public long getAdminAgencyMonthlyBilledCharacters() { return adminAgencyMonthlyBilledCharacters; }
    public void setAdminAgencyMonthlyBilledCharacters(long v) { this.adminAgencyMonthlyBilledCharacters = v; }
    public int getAdminAuditionForceCooldownSeconds() { return adminAuditionForceCooldownSeconds; }
    public void setAdminAuditionForceCooldownSeconds(int v) { this.adminAuditionForceCooldownSeconds = v; }
    public int getAdminAuditionForceMaxPerDay() { return adminAuditionForceMaxPerDay; }
    public void setAdminAuditionForceMaxPerDay(int v) { this.adminAuditionForceMaxPerDay = v; }
    public int getAdminAgencyForceMaxPerDay() { return adminAgencyForceMaxPerDay; }
    public void setAdminAgencyForceMaxPerDay(int v) { this.adminAgencyForceMaxPerDay = v; }
    public long getCeilingGlobalDailyBilledCharacters() { return ceilingGlobalDailyBilledCharacters; }
    public void setCeilingGlobalDailyBilledCharacters(long v) { this.ceilingGlobalDailyBilledCharacters = v; }
    public long getCeilingGlobalMonthlyBilledCharacters() { return ceilingGlobalMonthlyBilledCharacters; }
    public void setCeilingGlobalMonthlyBilledCharacters(long v) { this.ceilingGlobalMonthlyBilledCharacters = v; }
    public long getCeilingUserDailyBilledCharacters() { return ceilingUserDailyBilledCharacters; }
    public void setCeilingUserDailyBilledCharacters(long v) { this.ceilingUserDailyBilledCharacters = v; }
    public long getCeilingUserMonthlyBilledCharacters() { return ceilingUserMonthlyBilledCharacters; }
    public void setCeilingUserMonthlyBilledCharacters(long v) { this.ceilingUserMonthlyBilledCharacters = v; }
    public long getCeilingAgencyDailyBilledCharacters() { return ceilingAgencyDailyBilledCharacters; }
    public void setCeilingAgencyDailyBilledCharacters(long v) { this.ceilingAgencyDailyBilledCharacters = v; }
    public long getCeilingAgencyMonthlyBilledCharacters() { return ceilingAgencyMonthlyBilledCharacters; }
    public void setCeilingAgencyMonthlyBilledCharacters(long v) { this.ceilingAgencyMonthlyBilledCharacters = v; }
    public int getCeilingAuditionForceCooldownSeconds() { return ceilingAuditionForceCooldownSeconds; }
    public void setCeilingAuditionForceCooldownSeconds(int v) { this.ceilingAuditionForceCooldownSeconds = v; }
    public int getCeilingAuditionForceMaxPerDay() { return ceilingAuditionForceMaxPerDay; }
    public void setCeilingAuditionForceMaxPerDay(int v) { this.ceilingAuditionForceMaxPerDay = v; }
    public int getCeilingAgencyForceMaxPerDay() { return ceilingAgencyForceMaxPerDay; }
    public void setCeilingAgencyForceMaxPerDay(int v) { this.ceilingAgencyForceMaxPerDay = v; }
    public long getEffectiveGlobalDailyBilledCharacters() { return effectiveGlobalDailyBilledCharacters; }
    public void setEffectiveGlobalDailyBilledCharacters(long v) { this.effectiveGlobalDailyBilledCharacters = v; }
    public long getEffectiveGlobalMonthlyBilledCharacters() { return effectiveGlobalMonthlyBilledCharacters; }
    public void setEffectiveGlobalMonthlyBilledCharacters(long v) { this.effectiveGlobalMonthlyBilledCharacters = v; }
    public long getEffectiveUserDailyBilledCharacters() { return effectiveUserDailyBilledCharacters; }
    public void setEffectiveUserDailyBilledCharacters(long v) { this.effectiveUserDailyBilledCharacters = v; }
    public long getEffectiveUserMonthlyBilledCharacters() { return effectiveUserMonthlyBilledCharacters; }
    public void setEffectiveUserMonthlyBilledCharacters(long v) { this.effectiveUserMonthlyBilledCharacters = v; }
    public long getEffectiveAgencyDailyBilledCharacters() { return effectiveAgencyDailyBilledCharacters; }
    public void setEffectiveAgencyDailyBilledCharacters(long v) { this.effectiveAgencyDailyBilledCharacters = v; }
    public long getEffectiveAgencyMonthlyBilledCharacters() { return effectiveAgencyMonthlyBilledCharacters; }
    public void setEffectiveAgencyMonthlyBilledCharacters(long v) { this.effectiveAgencyMonthlyBilledCharacters = v; }
    public int getEffectiveAuditionForceCooldownSeconds() { return effectiveAuditionForceCooldownSeconds; }
    public void setEffectiveAuditionForceCooldownSeconds(int v) { this.effectiveAuditionForceCooldownSeconds = v; }
    public int getEffectiveAuditionForceMaxPerDay() { return effectiveAuditionForceMaxPerDay; }
    public void setEffectiveAuditionForceMaxPerDay(int v) { this.effectiveAuditionForceMaxPerDay = v; }
    public int getEffectiveAgencyForceMaxPerDay() { return effectiveAgencyForceMaxPerDay; }
    public void setEffectiveAgencyForceMaxPerDay(int v) { this.effectiveAgencyForceMaxPerDay = v; }
    public long getUsageDailyBilledCharacters() { return usageDailyBilledCharacters; }
    public void setUsageDailyBilledCharacters(long v) { this.usageDailyBilledCharacters = v; }
    public long getUsageMonthlyBilledCharacters() { return usageMonthlyBilledCharacters; }
    public void setUsageMonthlyBilledCharacters(long v) { this.usageMonthlyBilledCharacters = v; }
    public long getEstimatedCostMicroUsd() { return estimatedCostMicroUsd; }
    public void setEstimatedCostMicroUsd(long v) { this.estimatedCostMicroUsd = v; }
    public Long getRemainingDailyCharacters() { return remainingDailyCharacters; }
    public void setRemainingDailyCharacters(Long v) { this.remainingDailyCharacters = v; }
    public Long getRemainingMonthlyCharacters() { return remainingMonthlyCharacters; }
    public void setRemainingMonthlyCharacters(Long v) { this.remainingMonthlyCharacters = v; }
    public boolean isOverDailyLimit() { return overDailyLimit; }
    public void setOverDailyLimit(boolean overDailyLimit) { this.overDailyLimit = overDailyLimit; }
    public boolean isOverMonthlyLimit() { return overMonthlyLimit; }
    public void setOverMonthlyLimit(boolean overMonthlyLimit) { this.overMonthlyLimit = overMonthlyLimit; }
    public String getUsageMonth() { return usageMonth; }
    public void setUsageMonth(String usageMonth) { this.usageMonth = usageMonth; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}