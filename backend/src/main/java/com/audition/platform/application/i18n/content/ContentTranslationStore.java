package com.audition.platform.application.i18n.content;

import com.audition.platform.application.i18n.content.ContentTranslationRows.AttemptFinish;
import com.audition.platform.application.i18n.content.ContentTranslationRows.NewAttempt;
import com.audition.platform.application.i18n.content.ContentTranslationRows.NewJob;
import com.audition.platform.application.i18n.content.ContentTranslationRows.StoredAttempt;
import com.audition.platform.application.i18n.content.ContentTranslationRows.StoredJob;
import com.audition.platform.application.i18n.content.ContentTranslationRows.StoredTranslation;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface ContentTranslationStore {

    Optional<StoredTranslation> findTranslation(String type, UUID id, String locale);

    void insertTranslation(StoredTranslation row);

    boolean compareAndSet(StoredTranslation row, long expectedVersion);

    void markStaleWhereHashDiffers(String type, UUID id, String hash);

    /**
     * 한 로케일만, 또는 locale 이 null 이면 그 콘텐츠의 모든 로케일을 각자 비교한다.
     * stale 플래그가 바뀌지 않으면 updated_at 을 갱신하지 않는다.
     */
    void reconcileStale(String type, UUID id, String locale, String combinedHash, String fieldHashes);

    UUID insertAttempt(NewAttempt attempt);

    void finishAttempt(AttemptFinish finish);

    Optional<StoredAttempt> latestAttempt(String type, UUID id, String locale);

    /** 활성 작업이 이미 있으면 empty. */
    Optional<UUID> insertPendingJob(NewJob job);

    /**
     * 동기 번역 등 큐 없이 provider를 호출하는 경로의 할당·force 빈도 집계용(즉시 COMPLETED).
     */
    UUID recordIntakeJob(NewJob job);

    int countForceIntakesForAuditionSince(UUID userId, UUID auditionId, Instant since);

    /** 사용자 무관 — 오디션 단위 force 접수 횟수. */
    int countAuditionForceIntakesSince(UUID auditionId, Instant since);

    int countAgencyForceIntakesSince(UUID agencyId, Instant since);

    /** 동시 예약·완료 문자 합산(할당량 검사). */
    long sumGlobalEffectiveBilledCharactersSince(Instant since);

    long sumUserEffectiveBilledCharactersSince(UUID userId, Instant since);

    long sumAgencyEffectiveBilledCharactersSince(UUID agencyId, Instant since);

    /**
     * 할당량 직렬화(동시 예약 방지). JDBC는 advisory lock, 메모리 구현은 no-op(자체 동기화).
     */
    default void acquireQuotaSerializationLock() {
    }

    /**
     * PENDING 시도에 예약 문자를 기록한다. 이미 예약되어 있거나 행이 없으면 false.
     */
    boolean tryMarkReservedCharacters(UUID attemptId, int characters);

    Optional<StoredJob> findActiveJob(String type, UUID id, String locale);

    Optional<StoredJob> findLatestJob(String type, UUID id, String locale);

    Optional<StoredJob> claim(String workerId, int leaseSeconds);

    void finishJob(UUID id, String status, String errorCode, String message);

    void requeue(UUID id, int attemptCount, Instant runAfter, String errorCode, String message);

    void updateAttemptCount(UUID id, int attemptCount);

    int countUserJobsSince(UUID userId, Instant since);

    int countAnonymousJobsSince(Instant since);

    int countAgencyJobsSince(UUID agencyId, Instant since);

    int countGlobalJobsSince(Instant since);

    /** 공급자 호출 시도 수. 워커 처리량 상한에 쓴다. */
    int countAttemptsSince(Instant since);

    long sumUserCostSince(UUID userId, Instant since);

    long sumAgencyCostSince(UUID agencyId, Instant since);

    long sumGlobalCostSince(Instant since);

    long sumGlobalBilledCharactersSince(Instant since);
}
