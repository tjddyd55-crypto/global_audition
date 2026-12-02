package com.audition.platform.application.i18n.content;

import org.springframework.stereotype.Component;

/**
 * env 상한({@link TranslationQueueProperties})과 DB 정책의 min(정책, 상한). 0=무제한.
 * {@link ContentTranslationQuota} 등 런타임 집행 단일 출처.
 */
@Component
public class EffectiveTranslationQueueLimits {

    private final TranslationQueueProperties ceilings;
    private final JdbcTranslationQuotaPolicyStore policies;

    public EffectiveTranslationQueueLimits(
            TranslationQueueProperties ceilings,
            JdbcTranslationQuotaPolicyStore policies) {
        this.ceilings = ceilings;
        this.policies = policies;
    }

    /** 관리자 DB 플래그. API·강제 번역은 큐 워커 env 와 분리한다. */
    public boolean autoTranslationEnabled() {
        return policies.require().autoTranslationEnabled();
    }

    public boolean queueWorkerEnabled() {
        return policies.require().autoTranslationEnabled() && ceilings.isEnabled();
    }

    public long getGlobalDailyBilledCharacters() {
        return effective(policies.require().globalDailyBilledCharacters(), ceilings.getGlobalDailyBilledCharacters());
    }

    public long getGlobalMonthlyBilledCharacters() {
        return effective(policies.require().globalMonthlyBilledCharacters(), ceilings.getGlobalMonthlyBilledCharacters());
    }

    public long getUserDailyBilledCharacters() {
        return effective(policies.require().userDailyBilledCharacters(), ceilings.getUserDailyBilledCharacters());
    }

    public long getUserMonthlyBilledCharacters() {
        return effective(policies.require().userMonthlyBilledCharacters(), ceilings.getUserMonthlyBilledCharacters());
    }

    public long getAgencyDailyBilledCharacters() {
        return effective(policies.require().agencyDailyBilledCharacters(), ceilings.getAgencyDailyBilledCharacters());
    }

    public long getAgencyMonthlyBilledCharacters() {
        return effective(policies.require().agencyMonthlyBilledCharacters(), ceilings.getAgencyMonthlyBilledCharacters());
    }

    public int getAuditionForceCooldownSeconds() {
        return effectiveInt(policies.require().auditionForceCooldownSeconds(), ceilings.getAuditionForceCooldownSeconds());
    }

    public int getAuditionForceMaxPerDay() {
        return effectiveInt(policies.require().auditionForceMaxPerDay(), ceilings.getAuditionForceMaxPerDay());
    }

    public int getAgencyForceMaxPerDay() {
        return effectiveInt(policies.require().agencyForceMaxPerDay(), ceilings.getAgencyForceMaxPerDay());
    }

    public int getUserJobsPerHour() { return ceilings.getUserJobsPerHour(); }
    public int getAgencyJobsPerHour() { return ceilings.getAgencyJobsPerHour(); }
    public int getGlobalJobsPerHour() { return ceilings.getGlobalJobsPerHour(); }
    public int getUserJobsPerMinute() { return ceilings.getUserJobsPerMinute(); }
    public int getAnonymousJobsPerMinute() { return ceilings.getAnonymousJobsPerMinute(); }
    public int getAbuseJobsPerHour() { return ceilings.getAbuseJobsPerHour(); }
    public long getUserDailyCostMicroUsd() { return ceilings.getUserDailyCostMicroUsd(); }
    public long getAgencyDailyCostMicroUsd() { return ceilings.getAgencyDailyCostMicroUsd(); }
    public long getGlobalDailyCostMicroUsd() { return ceilings.getGlobalDailyCostMicroUsd(); }
    public long getUserMonthlyCostMicroUsd() { return ceilings.getUserMonthlyCostMicroUsd(); }
    public long getAgencyMonthlyCostMicroUsd() { return ceilings.getAgencyMonthlyCostMicroUsd(); }
    public long getGlobalMonthlyCostMicroUsd() { return ceilings.getGlobalMonthlyCostMicroUsd(); }
    public int getRateDeferSeconds() { return ceilings.getRateDeferSeconds(); }
    public int getBudgetDeferSeconds() { return ceilings.getBudgetDeferSeconds(); }
    public int getWorkerAttemptsPerMinute() { return ceilings.getWorkerAttemptsPerMinute(); }
    public int getAuditionForceJobsPerHour() { return ceilings.getAuditionForceJobsPerHour(); }

    public TranslationQueueProperties rawCeilings() {
        return ceilings;
    }

    public TranslationQuotaPolicyRow rawPolicy() {
        return policies.require();
    }

    static long effective(long admin, long ceiling) {
        if (admin <= 0) {
            return ceiling > 0 ? ceiling : 0;
        }
        if (ceiling <= 0) {
            return admin;
        }
        return Math.min(admin, ceiling);
    }

    static int effectiveInt(int admin, int ceiling) {
        if (admin <= 0) {
            return ceiling > 0 ? ceiling : 0;
        }
        if (ceiling <= 0) {
            return admin;
        }
        return Math.min(admin, ceiling);
    }
}