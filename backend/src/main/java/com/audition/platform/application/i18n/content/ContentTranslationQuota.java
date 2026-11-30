package com.audition.platform.application.i18n.content;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;

@Component
public class ContentTranslationQuota {

    private final ContentTranslationStore store;
    private final EffectiveTranslationQueueLimits properties;

    public ContentTranslationQuota(ContentTranslationStore store, EffectiveTranslationQueueLimits properties) {
        this.store = store;
        this.properties = properties;
    }

    public void checkAuditionForce(UUID userId, UUID agencyId, UUID auditionId) {
        if (auditionId == null) {
            return;
        }
        if (userId != null) {
            int cap = properties.getAuditionForceJobsPerHour();
            if (cap > 0) {
                Instant hour = Instant.now().minus(1, ChronoUnit.HOURS);
                if (store.countForceIntakesForAuditionSince(userId, auditionId, hour) >= cap) {
                    reject(ContentTypes.RATE_LIMITED);
                }
            }
        }
        int cooldown = properties.getAuditionForceCooldownSeconds();
        if (cooldown > 0) {
            Instant since = Instant.now().minus(cooldown, ChronoUnit.SECONDS);
            if (store.countAuditionForceIntakesSince(auditionId, since) > 0) {
                reject(ContentTypes.RATE_LIMITED);
            }
        }
        Instant dayStart = dayStart(Instant.now());
        int auditionDaily = properties.getAuditionForceMaxPerDay();
        if (auditionDaily > 0 && store.countAuditionForceIntakesSince(auditionId, dayStart) >= auditionDaily) {
            reject(ContentTypes.QUOTA_EXCEEDED);
        }
        int agencyDailyForce = properties.getAgencyForceMaxPerDay();
        if (agencyId != null && agencyDailyForce > 0
                && store.countAgencyForceIntakesSince(agencyId, dayStart) >= agencyDailyForce) {
            reject(ContentTypes.QUOTA_EXCEEDED);
        }
    }

    /**
     * 공급자 호출 직전: 잠금 → 문자 예산(추정분 포함) 검사 → 시도 행에 원자 예약.
     */
    @Transactional
    public void reserveForProviderCall(UUID attemptId, UUID userId, UUID agencyId, int estimatedCharacters) {
        if (attemptId == null) {
            return;
        }
        int estimate = Math.max(0, estimatedCharacters);
        store.acquireQuotaSerializationLock();
        assertCharacterBudgets(userId, agencyId, estimate);
        if (!store.tryMarkReservedCharacters(attemptId, estimate)) {
            reject(ContentTypes.QUOTA_EXCEEDED);
        }
    }

    public void requireExecutionAllowed(UUID userId, UUID agencyId) {
        Optional<String> deferred = executionBlock(userId, agencyId);
        deferred.ifPresent(ContentTranslationQuota::reject);
    }

    public void check(UUID userId, UUID agencyId) {
        assertCharacterBudgets(userId, agencyId, 0);
        assertRateAndCostLimits(userId, agencyId);
    }

    /**
     * 워커가 공급자를 부르기 직전에 본다. 걸리면 작업을 실패시키지 않고 미룰 코드를 돌려준다.
     */
    public Optional<String> executionBlock(UUID userId, UUID agencyId) {
        Instant now = Instant.now();
        if (properties.getWorkerAttemptsPerMinute() > 0
                && store.countAttemptsSince(now.minus(1, ChronoUnit.MINUTES)) >= properties.getWorkerAttemptsPerMinute()) {
            return Optional.of(ContentTypes.RATE_LIMITED);
        }
        Optional<String> characterBlock = characterBlock(userId, agencyId, 0);
        if (characterBlock.isPresent()) {
            return characterBlock;
        }
        Instant day = now.minus(1, ChronoUnit.DAYS);
        Instant month = monthStart(now);
        if (overCost(properties.getGlobalDailyCostMicroUsd(), store.sumGlobalCostSince(day))
                || overCost(properties.getGlobalMonthlyCostMicroUsd(), store.sumGlobalCostSince(month))) {
            return Optional.of(ContentTypes.QUOTA_EXCEEDED);
        }
        if (agencyId != null && (overCost(properties.getAgencyDailyCostMicroUsd(), store.sumAgencyCostSince(agencyId, day))
                || overCost(properties.getAgencyMonthlyCostMicroUsd(), store.sumAgencyCostSince(agencyId, month)))) {
            return Optional.of(ContentTypes.QUOTA_EXCEEDED);
        }
        if (userId != null && (overCost(properties.getUserDailyCostMicroUsd(), store.sumUserCostSince(userId, day))
                || overCost(properties.getUserMonthlyCostMicroUsd(), store.sumUserCostSince(userId, month)))) {
            return Optional.of(ContentTypes.QUOTA_EXCEEDED);
        }
        return Optional.empty();
    }

    /** 제한 코드별로 다시 시도할 시각. */
    public Instant deferUntil(String code) {
        int seconds = ContentTypes.RATE_LIMITED.equals(code)
                ? properties.getRateDeferSeconds()
                : properties.getBudgetDeferSeconds();
        return Instant.now().plusSeconds(Math.max(1, seconds));
    }

    private void assertRateAndCostLimits(UUID userId, UUID agencyId) {
        Instant now = Instant.now();
        Instant minute = now.minus(1, ChronoUnit.MINUTES);
        Instant hour = now.minus(1, ChronoUnit.HOURS);
        Instant day = now.minus(1, ChronoUnit.DAYS);
        if (userId == null) {
            if (store.countAnonymousJobsSince(minute) >= properties.getAnonymousJobsPerMinute()) {
                reject(ContentTypes.RATE_LIMITED);
            }
        } else {
            int perMinute = store.countUserJobsSince(userId, minute);
            int perHour = store.countUserJobsSince(userId, hour);
            if (perMinute >= properties.getUserJobsPerMinute()) {
                reject(ContentTypes.RATE_LIMITED);
            }
            if (perHour >= properties.getAbuseJobsPerHour()) {
                reject(ContentTypes.ABUSE_BLOCKED);
            }
            if (perHour >= properties.getUserJobsPerHour()) {
                reject(ContentTypes.QUOTA_EXCEEDED);
            }
            if (overCost(properties.getUserDailyCostMicroUsd(), store.sumUserCostSince(userId, day))) {
                reject(ContentTypes.QUOTA_EXCEEDED);
            }
        }
        if (agencyId != null) {
            if (store.countAgencyJobsSince(agencyId, hour) >= properties.getAgencyJobsPerHour()) {
                reject(ContentTypes.QUOTA_EXCEEDED);
            }
            if (overCost(properties.getAgencyDailyCostMicroUsd(), store.sumAgencyCostSince(agencyId, day))) {
                reject(ContentTypes.QUOTA_EXCEEDED);
            }
        }
        if (store.countGlobalJobsSince(hour) >= properties.getGlobalJobsPerHour()) {
            reject(ContentTypes.QUOTA_EXCEEDED);
        }
        if (overCost(properties.getGlobalDailyCostMicroUsd(), store.sumGlobalCostSince(day))) {
            reject(ContentTypes.QUOTA_EXCEEDED);
        }
        Instant month = monthStart(now);
        if (userId != null && overCost(properties.getUserMonthlyCostMicroUsd(), store.sumUserCostSince(userId, month))) {
            reject(ContentTypes.QUOTA_EXCEEDED);
        }
        if (agencyId != null && overCost(properties.getAgencyMonthlyCostMicroUsd(), store.sumAgencyCostSince(agencyId, month))) {
            reject(ContentTypes.QUOTA_EXCEEDED);
        }
        if (overCost(properties.getGlobalMonthlyCostMicroUsd(), store.sumGlobalCostSince(month))) {
            reject(ContentTypes.QUOTA_EXCEEDED);
        }
    }

    private void assertCharacterBudgets(UUID userId, UUID agencyId, int additionalCharacters) {
        Optional<String> block = characterBlock(userId, agencyId, additionalCharacters);
        block.ifPresent(ContentTranslationQuota::reject);
    }

    private Optional<String> characterBlock(UUID userId, UUID agencyId, int additionalCharacters) {
        Instant now = Instant.now();
        Instant rollingDay = now.minus(1, ChronoUnit.DAYS);
        Instant calendarDay = dayStart(now);
        Instant month = monthStart(now);
        long extra = Math.max(0, additionalCharacters);
        if (overCount(properties.getGlobalDailyBilledCharacters(),
                store.sumGlobalEffectiveBilledCharactersSince(calendarDay) + extra)
                || overCount(properties.getGlobalMonthlyBilledCharacters(),
                store.sumGlobalEffectiveBilledCharactersSince(month) + extra)) {
            return Optional.of(ContentTypes.QUOTA_EXCEEDED);
        }
        if (userId != null && (overCount(properties.getUserDailyBilledCharacters(),
                store.sumUserEffectiveBilledCharactersSince(userId, rollingDay) + extra)
                || overCount(properties.getUserMonthlyBilledCharacters(),
                store.sumUserEffectiveBilledCharactersSince(userId, month) + extra))) {
            return Optional.of(ContentTypes.QUOTA_EXCEEDED);
        }
        if (agencyId != null && (overCount(properties.getAgencyDailyBilledCharacters(),
                store.sumAgencyEffectiveBilledCharactersSince(agencyId, rollingDay) + extra)
                || overCount(properties.getAgencyMonthlyBilledCharacters(),
                store.sumAgencyEffectiveBilledCharactersSince(agencyId, month) + extra))) {
            return Optional.of(ContentTypes.QUOTA_EXCEEDED);
        }
        return Optional.empty();
    }

    private static Instant monthStart(Instant now) {
        return YearMonth.from(now.atZone(ZoneOffset.UTC)).atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    private static Instant dayStart(Instant now) {
        return now.atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    private static boolean overCount(long cap, long used) {
        return cap > 0 && used >= cap;
    }

    private static boolean overCost(long cap, long used) {
        return cap > 0 && used >= cap;
    }

    private static void reject(String code) {
        throw new ContentTranslationLimitException(code, HttpStatus.TOO_MANY_REQUESTS);
    }
}