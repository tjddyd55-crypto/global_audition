package com.audition.platform.application.credit;

import com.audition.platform.application.fee.GlobalApplicationFeeService;
import com.audition.platform.domain.credit.CreditPolicy;
import com.audition.platform.domain.credit.CreditPolicyRepository;
import com.audition.platform.api.dto.CreditPolicyPublicDto;
import com.audition.platform.api.dto.CreditRuntimePublicDto;
import com.audition.platform.api.dto.CreditTransactionDto;
import com.audition.platform.domain.credit.CreditTransaction;
import com.audition.platform.domain.credit.CreditTransactionRepository;
import com.audition.platform.domain.credit.UserCredit;
import com.audition.platform.domain.credit.UserCreditRepository;
import com.audition.platform.application.payment.MockPaymentDisabledException;
import com.audition.platform.application.iap.IapChannel;
import com.audition.platform.application.iap.IapEnvironmentGuard;
import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import com.audition.platform.domain.payment.PaymentOrder;
import com.audition.platform.domain.payment.PaymentOrderStatus;
import com.audition.platform.domain.credit.CreditTransactionSpecifications;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

@Service
public class CreditService {

    private static final String CHARGE_REASON_MANUAL = "MANUAL";
    public static final String REASON_ADMIN_GRANT = "ADMIN_GRANT";
    public static final String REASON_ADMIN_DEDUCT = "ADMIN_DEDUCT";
    /** 결제 완료 후 패키지 충전 */
    /** 기존 원장 reason. 제품 용어 CREDIT_PURCHASE 와 동일 의미. */
    public static final String REASON_PACKAGE_PURCHASE = "PACKAGE_PURCHASE";
    public static final String REASON_SIGNUP_REWARD = "SIGNUP_REWARD";
    /** 기획사 오디션 취소 시 지원비 크레딧 복원. reference_id = application UUID */
    public static final String REASON_AUDITION_CANCEL_REFUND = "AUDITION_CANCEL_REFUND";
    public static final String MODE_FREE = "FREE";
    public static final String MODE_CREDIT = "CREDIT";

    private static final Logger log = LoggerFactory.getLogger(CreditService.class);

    private final CreditPolicyRepository creditPolicyRepository;
    private final UserCreditRepository userCreditRepository;
    private final CreditTransactionRepository creditTransactionRepository;
    private final CreditPolicyPublicSnapshotCache creditPolicyPublicSnapshotCache;
    private final GlobalApplicationFeeService globalApplicationFeeService;
    private final PaymentEnvironmentGuard paymentEnvironmentGuard;
    private final ProductionCreditSpendPolicy productionCreditSpendPolicy;
    private IapEnvironmentGuard iapEnvironmentGuard;

    public CreditService(
            CreditPolicyRepository creditPolicyRepository,
            UserCreditRepository userCreditRepository,
            CreditTransactionRepository creditTransactionRepository,
            CreditPolicyPublicSnapshotCache creditPolicyPublicSnapshotCache,
            GlobalApplicationFeeService globalApplicationFeeService,
            PaymentEnvironmentGuard paymentEnvironmentGuard,
            ProductionCreditSpendPolicy productionCreditSpendPolicy) {
        this.creditPolicyRepository = creditPolicyRepository;
        this.userCreditRepository = userCreditRepository;
        this.creditTransactionRepository = creditTransactionRepository;
        this.creditPolicyPublicSnapshotCache = creditPolicyPublicSnapshotCache;
        this.globalApplicationFeeService = globalApplicationFeeService;
        this.paymentEnvironmentGuard = paymentEnvironmentGuard;
        this.productionCreditSpendPolicy = productionCreditSpendPolicy;
    }

    @Transactional(readOnly = true)
    public long getBalance(UUID userId) {
        return userCreditRepository.findById(userId).map(UserCredit::getBalance).orElse(0L);
    }

    @Transactional(readOnly = true)
    public long getTestBalance(UUID userId) {
        return userCreditRepository.findById(userId).map(UserCredit::getTestBalance).orElse(0L);
    }

    @Transactional(readOnly = true)
    public long getSpendableBalance(UUID userId) {
        UserCredit wallet = userCreditRepository.findById(userId).orElse(null);
        boolean testSpendable = productionCreditSpendPolicy.testCreditsSpendable(userId);
        return TestCreditWallet.spendable(wallet, testSpendable);
    }

    /**
     * 공개 정책 스냅샷 (비용·활성 여부). 로그인 불필요 경로에서 사용.
     */
    @Transactional(readOnly = true)
    public CreditPolicyPublicDto getPolicyPublicSnapshot(String policyKey) {
        return creditPolicyPublicSnapshotCache.getOrLoad(policyKey, () -> loadPolicyPublicFromDb(policyKey));
    }

    private CreditPolicyPublicDto loadPolicyPublicFromDb(String policyKey) {
        if (CreditPolicyKey.AUDITION_APPLY.equals(policyKey)) {
            long feeUsd = globalApplicationFeeService.currentAmountUsd();
            long credits = UsdCreditParity.creditsForUsd(feeUsd);
            CreditPolicyPublicDto dto = new CreditPolicyPublicDto(policyKey, credits, feeUsd > 0 && credits > 0);
            dto.setApplicationFeeUsd(feeUsd);
            dto.setApplicationFeeCredits(credits);
            return dto;
        }
        CreditPolicy policy = creditPolicyRepository.findById(policyKey)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "크레딧 정책을 찾을 수 없습니다."));
        return new CreditPolicyPublicDto(policyKey, policy.getCost(), policy.isActive());
    }

    @Transactional(readOnly = true)
    public Page<CreditTransactionDto> listMyTransactions(UUID userId, String type, Pageable pageable) {
        if (type == null || type.isBlank()) {
            return creditTransactionRepository
                    .findByUserIdOrderByCreatedAtDesc(userId, pageable)
                    .map(CreditTransactionMapper::toDto);
        }
        return creditTransactionRepository
                .findAll(CreditTransactionSpecifications.forUserWithOptionalType(userId, type), pageable)
                .map(CreditTransactionMapper::toDto);
    }

    private void persistCreditTransaction(
            UUID userId,
            long amount,
            String type,
            String reason,
            String referenceId,
            UUID grantedBy,
            String note,
            long beforeBalance,
            long afterBalance) {
        persistCreditTransaction(
                userId,
                amount,
                type,
                reason,
                referenceId,
                grantedBy,
                note,
                beforeBalance,
                afterBalance,
                null,
                null);
    }

    private void persistCreditTransaction(
            UUID userId,
            long amount,
            String type,
            String reason,
            String referenceId,
            UUID grantedBy,
            String note,
            long beforeBalance,
            long afterBalance,
            Long appliedFeeUsd,
            Long appliedCreditQuantity) {
        persistCreditTransaction(
                userId,
                amount,
                type,
                reason,
                referenceId,
                grantedBy,
                note,
                beforeBalance,
                afterBalance,
                appliedFeeUsd,
                appliedCreditQuantity,
                null,
                0);
    }

    private void persistCreditTransaction(
            UUID userId,
            long amount,
            String type,
            String reason,
            String referenceId,
            UUID grantedBy,
            String note,
            long beforeBalance,
            long afterBalance,
            Long appliedFeeUsd,
            Long appliedCreditQuantity,
            String ledgerEnvironment,
            long testCreditAmount) {
        CreditTransaction tx = new CreditTransaction();
        tx.setUserId(userId);
        tx.setAmount(amount);
        tx.setType(type);
        tx.setReason(reason);
        tx.setReferenceId(referenceId);
        tx.setGrantedBy(grantedBy);
        tx.setNote(note);
        tx.setBeforeBalance(beforeBalance);
        tx.setAfterBalance(afterBalance);
        tx.setAppliedFeeUsd(appliedFeeUsd);
        tx.setAppliedCreditQuantity(appliedCreditQuantity);
        tx.setLedgerEnvironment(TestCreditEnvironment.normalize(ledgerEnvironment));
        tx.setTestCreditAmount(testCreditAmount);
        creditTransactionRepository.save(tx);
    }

    /**
     * 수동 충전(결제 연동 전). 양수만 허용.
     */
    @Transactional
    public long chargeCredits(UUID userId, long amount) {
        if (amount <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "충전 금액은 1 이상이어야 합니다.");
        }
        userCreditRepository.ensureWalletRow(userId);
        UserCredit wallet = userCreditRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "크레딧 지갑을 준비할 수 없습니다."));
        long before = wallet.getBalance();
        long after = before + amount;
        wallet.setBalance(after);
        wallet.setUpdatedAt(Instant.now());
        userCreditRepository.save(wallet);
        persistCreditTransaction(
                userId,
                amount,
                CreditTransactionType.CHARGE,
                CHARGE_REASON_MANUAL,
                null,
                null,
                "SELF_API_CHARGE",
                before,
                after);
        return after;
    }

    /**
     * AUDITION_APPLY 금액은 전역 USD 지원비다. 다른 정책은 기존 cost/active 를 유지한다.
     */
    private long resolveCost(String policyKey) {
        if (CreditPolicyKey.AUDITION_APPLY.equals(policyKey)) {
            return UsdCreditParity.creditsForUsd(globalApplicationFeeService.currentAmountUsd());
        }
        CreditPolicy policy = creditPolicyRepository.findById(policyKey)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "크레딧 정책을 찾을 수 없습니다."));
        if (!policy.isActive() || policy.getCost() <= 0) {
            return 0;
        }
        return policy.getCost();
    }

    @Transactional
    public void useCredits(UUID userId, String policyKey, String referenceId) {
        Long appliedFeeUsd = null;
        long cost;
        if (CreditPolicyKey.AUDITION_APPLY.equals(policyKey)) {
            long feeUsd = globalApplicationFeeService.currentAmountUsd();
            cost = UsdCreditParity.creditsForUsd(feeUsd);
            if (cost > 0) {
                appliedFeeUsd = feeUsd;
            }
        } else {
            cost = resolveCost(policyKey);
        }
        if (cost <= 0) {
            return;
        }

        userCreditRepository.ensureWalletRow(userId);
        UserCredit wallet = lockWallet(userId);
        boolean testSpendable = productionCreditSpendPolicy.testCreditsSpendable(userId);
        long before = wallet.getBalance();
        long fromTest = TestCreditWallet.consume(wallet, cost, testSpendable);
        wallet.setUpdatedAt(Instant.now());
        userCreditRepository.save(wallet);
        persistCreditTransaction(
                userId,
                -cost,
                CreditTransactionType.USE,
                policyKey,
                referenceId,
                null,
                "policy_use ref=" + referenceId,
                before,
                wallet.getBalance(),
                appliedFeeUsd,
                appliedFeeUsd == null ? null : cost,
                null,
                -fromTest);
    }

    private UserCredit lockWallet(UUID userId) {
        return userCreditRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "크레딧 지갑을 준비할 수 없습니다."));
    }

    /**
     * 슈퍼관리자 수동 조정. 양수: CHARGE+ADMIN_GRANT, 음수: USE+ADMIN_DEDUCT.
     */
    @Transactional
    public long applyAdminBalanceDelta(UUID targetUserId, long delta, UUID grantedBy, String note) {
        if (delta == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "조정 금액은 0이 될 수 없습니다.");
        }
        userCreditRepository.ensureWalletRow(targetUserId);
        UserCredit wallet = userCreditRepository.findByUserIdForUpdate(targetUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "크레딧 지갑을 준비할 수 없습니다."));
        Instant now = Instant.now();
        long before = wallet.getBalance();
        String ref = grantedBy != null ? grantedBy.toString() : null;
        String noteResolved = note != null && !note.isBlank() ? note.trim() : (delta < 0 ? "admin_deduct" : "admin_adjust_positive");

        if (delta > 0) {
            long after = before + delta;
            wallet.setBalance(after);
            wallet.setUpdatedAt(now);
            userCreditRepository.save(wallet);
            persistCreditTransaction(
                    targetUserId,
                    delta,
                    CreditTransactionType.CHARGE,
                    REASON_ADMIN_GRANT,
                    ref,
                    grantedBy,
                    noteResolved,
                    before,
                    after);
            return after;
        }

        long deduct = -delta;
        if (before < deduct) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "차감할 크레딧이 잔액보다 큽니다.");
        }
        long fromTest = TestCreditWallet.consume(wallet, deduct, true);
        wallet.setUpdatedAt(now);
        userCreditRepository.save(wallet);
        persistCreditTransaction(
                targetUserId,
                -deduct,
                CreditTransactionType.USE,
                REASON_ADMIN_DEDUCT,
                ref,
                grantedBy,
                noteResolved,
                before,
                wallet.getBalance(),
                null,
                null,
                null,
                -fromTest);
        return wallet.getBalance();
    }

    /**
     * {@code payment_orders} 가 PAID 인 뒤 호출. 동일 {@code orderNo} 로 CHARGE 가 있으면 중복 지급하지 않는다.
     */
    @Transactional
    public long applyChargeFromPaymentOrder(PaymentOrder order) {
        if (order.getStatus() != PaymentOrderStatus.PAID) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PAID 주문만 크레딧 지급이 가능합니다.");
        }
        // 최종 방어선: MOCK·TEST(운영) 등 허용되지 않은 PG 환경 주문에는 크레딧을 지급하지 않는다.
        if (!paymentEnvironmentGuard.paidCreditGrantAllowed(order.getProvider(), order.getEnvironment())
                && !appleSandboxGrantAllowed(order)
                && !googlePlayTestGrantAllowed(order)) {
            log.warn(
                    "[payment] Credit grant refused for order outside paid-credit policy. orderNo={} provider={} env={}",
                    order.getOrderNo(),
                    order.getProvider(),
                    order.getEnvironment());
            throw new MockPaymentDisabledException();
        }
        UUID userId = order.getUserId();
        String ref = order.getOrderNo();
        if (creditTransactionRepository.existsByUserIdAndTypeAndReferenceId(userId, CreditTransactionType.CHARGE, ref)) {
            return getBalance(userId);
        }
        long total = order.getCredits() + order.getBonusCredits();
        if (total <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "지급할 크레딧이 없습니다.");
        }
        userCreditRepository.ensureWalletRow(userId);
        UserCredit wallet = userCreditRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "크레딧 지갑을 준비할 수 없습니다."));
        long before = wallet.getBalance();
        long after = before + total;
        wallet.setBalance(after);
        TestCreditWallet.grantPayment(wallet, order.getEnvironment(), total);
        wallet.setUpdatedAt(Instant.now());
        userCreditRepository.save(wallet);
        String note = "payment_order packageId=" + order.getPackageId() + " provider=" + order.getProvider()
                + " env=" + order.getEnvironment();
        persistCreditTransaction(
                userId,
                total,
                CreditTransactionType.CHARGE,
                REASON_PACKAGE_PURCHASE,
                ref,
                null,
                note,
                before,
                after,
                null,
                null,
                order.getEnvironment(),
                TestCreditEnvironment.restricted(order.getEnvironment()) ? total : 0);
        return after;
    }

    /**
     * Apple sandbox purchases (App Review / TestFlight) are verified with Apple and recorded as TEST orders.
     * They may grant credits in production only while Apple sandbox acceptance is enabled.
     */
    private boolean appleSandboxGrantAllowed(PaymentOrder order) {
        return iapEnvironmentGuard != null
                && "APPLE_IAP".equals(order.getProvider())
                && IapEnvironmentGuard.ENV_TEST.equals(order.getEnvironment())
                && iapEnvironmentGuard.storeEnvironmentAccepted(IapChannel.APPLE_IAP, order.getEnvironment());
    }

    /**
     * Google Play license-tester purchases are verified with Play and recorded as TEST.
     * Production grants them only while Google test checkout or live IAP acceptance allows TEST grants.
     */
    private boolean googlePlayTestGrantAllowed(PaymentOrder order) {
        return iapEnvironmentGuard != null
                && "GOOGLE_PLAY".equals(order.getProvider())
                && IapEnvironmentGuard.ENV_TEST.equals(order.getEnvironment())
                && iapEnvironmentGuard.storeEnvironmentAccepted(IapChannel.GOOGLE_PLAY, order.getEnvironment());
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setIapEnvironmentGuard(IapEnvironmentGuard iapEnvironmentGuard) {
        this.iapEnvironmentGuard = iapEnvironmentGuard;
    }

    @Transactional
    public long grantCredits(UUID userId, long amount, String reason, String referenceId, UUID grantedBy, String note) {
        CreditGrantLimits.validateAmount(amount);
        String normalizedReason = CreditGrantReason.normalize(reason);
        userCreditRepository.ensureWalletRow(userId);
        UserCredit wallet = userCreditRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "크레딧 지갑을 준비할 수 없습니다."));
        long before = wallet.getBalance();
        long after = before + amount;
        wallet.setBalance(after);
        wallet.setUpdatedAt(Instant.now());
        userCreditRepository.save(wallet);
        String noteResolved = note != null && !note.isBlank() ? note.trim() : "grant reason=" + normalizedReason;
        persistCreditTransaction(
                userId,
                amount,
                CreditTransactionType.GRANT,
                normalizedReason,
                referenceId,
                grantedBy,
                noteResolved,
                before,
                after);
        return after;
    }

    public static String applyPaymentMode(CreditPolicy policy) {
        if (policy == null || !policy.isActive() || policy.getCost() <= 0) {
            return MODE_FREE;
        }
        return MODE_CREDIT;
    }

    @Transactional
    public long grantSignupRewardIfEnabled(UUID userId) {
        CreditPolicy policy = creditPolicyRepository.findById(CreditPolicyKey.SIGNUP_CREDIT).orElse(null);
        if (policy == null || !policy.isActive() || policy.getCost() <= 0) {
            return getBalance(userId);
        }
        if (creditTransactionRepository.existsByUserIdAndTypeAndReason(
                userId, CreditTransactionType.GRANT, REASON_SIGNUP_REWARD)) {
            return getBalance(userId);
        }
        userCreditRepository.ensureWalletRow(userId);
        UserCredit wallet = userCreditRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "크레딧 지갑을 준비할 수 없습니다."));
        if (creditTransactionRepository.existsByUserIdAndTypeAndReason(
                userId, CreditTransactionType.GRANT, REASON_SIGNUP_REWARD)) {
            return wallet.getBalance();
        }
        long amount = policy.getCost();
        long before = wallet.getBalance();
        long after = before + amount;
        wallet.setBalance(after);
        wallet.setUpdatedAt(Instant.now());
        userCreditRepository.save(wallet);
        persistCreditTransaction(
                userId,
                amount,
                CreditTransactionType.GRANT,
                REASON_SIGNUP_REWARD,
                userId.toString(),
                null,
                "signup_reward",
                before,
                after);
        return after;
    }

    public boolean hasSpentCreditsSince(UUID userId, Instant since) {
        return creditTransactionRepository.existsByUserIdAndTypeAndCreatedAtAfter(
                userId, CreditTransactionType.USE, since);
    }

    /**
     * PAID 주문의 충전분을 환불. 이미 REFUND 가 있으면 멱등.
     * 잔액이 지급액보다 작으면 호출하지 말 것(이미 소비된 크레딧).
     */
    @Transactional
    public long refundChargeFromPaymentOrder(PaymentOrder order, String note) {
        UUID userId = order.getUserId();
        String ref = order.getOrderNo();
        if (creditTransactionRepository.existsByUserIdAndTypeAndReferenceId(userId, CreditTransactionType.REFUND, ref)) {
            return getBalance(userId);
        }
        long total = order.getCredits() + order.getBonusCredits();
        if (total <= 0) {
            return getBalance(userId);
        }
        userCreditRepository.ensureWalletRow(userId);
        UserCredit wallet = userCreditRepository.findByUserIdForUpdate(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "크레딧 지갑을 준비할 수 없습니다."));
        if (wallet.getBalance() < total) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용한 크레딧이 있어 환불할 수 없습니다.");
        }
        long before = wallet.getBalance();
        long after = before - total;
        wallet.setBalance(after);
        TestCreditWallet.refundPayment(wallet, order.getEnvironment(), total);
        wallet.setUpdatedAt(Instant.now());
        userCreditRepository.save(wallet);
        persistCreditTransaction(
                userId,
                -total,
                CreditTransactionType.REFUND,
                REASON_PACKAGE_PURCHASE,
                ref,
                null,
                note != null && !note.isBlank() ? note.trim() : "payment_refund",
                before,
                after,
                null,
                null,
                order.getEnvironment(),
                TestCreditEnvironment.restricted(order.getEnvironment()) ? -total : 0);
        return after;
    }

    /**
     * 부분 환불. referenceId 가 같으면 다시 차감하지 않는다.
     */
    @Transactional
    public long refundLinkedCredits(UUID userId, long credits, String referenceId, String note) {
        return refundLinkedCredits(userId, credits, referenceId, note, null);
    }

    @Transactional
    public long refundLinkedCredits(
            UUID userId, long credits, String referenceId, String note, String ledgerEnvironment) {
        if (credits < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "REFUND_CREDITS_INVALID");
        }
        if (referenceId == null || referenceId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "REFUND_REFERENCE_REQUIRED");
        }
        String ref = referenceId.trim();
        if (creditTransactionRepository.existsByUserIdAndTypeAndReferenceId(userId, CreditTransactionType.REFUND, ref)) {
            return getBalance(userId);
        }
        userCreditRepository.ensureWalletRow(userId);
        UserCredit wallet = lockWallet(userId);
        if (wallet.getBalance() < credits) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용한 크레딧이 있어 환불할 수 없습니다.");
        }
        long before = wallet.getBalance();
        long after = before - credits;
        wallet.setBalance(after);
        TestCreditWallet.refundPayment(wallet, ledgerEnvironment, credits);
        wallet.setUpdatedAt(Instant.now());
        userCreditRepository.save(wallet);
        persistCreditTransaction(
                userId,
                -credits,
                CreditTransactionType.REFUND,
                REASON_PACKAGE_PURCHASE,
                ref,
                null,
                note != null && !note.isBlank() ? note.trim() : "payment_partial_refund",
                before,
                after,
                null,
                null,
                ledgerEnvironment,
                TestCreditEnvironment.restricted(ledgerEnvironment) ? -credits : 0);
        return after;
    }

    /**
     * 기획사 오디션 취소 시 지원비 크레딧 전액 복원. reference_id = application UUID.
     */
    @Transactional
    public UUID refundAuditionApplicationFee(
            UUID userId, UUID applicationId, long credits, Long appliedFeeUsd, UUID grantedBy) {
        return refundAuditionApplicationFee(userId, applicationId, credits, appliedFeeUsd, grantedBy, 0);
    }

    @Transactional
    public UUID refundAuditionApplicationFee(
            UUID userId,
            UUID applicationId,
            long credits,
            Long appliedFeeUsd,
            UUID grantedBy,
            long testCreditsRestored) {
        if (credits < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "REFUND_CREDITS_INVALID");
        }
        String ref = applicationId.toString();
        var existing = creditTransactionRepository.findFirstByUserIdAndTypeAndReasonAndReferenceId(
                userId, CreditTransactionType.CHARGE, REASON_AUDITION_CANCEL_REFUND, ref);
        if (existing.isPresent()) {
            return existing.get().getId();
        }
        userCreditRepository.ensureWalletRow(userId);
        UserCredit wallet = lockWallet(userId);
        long before = wallet.getBalance();
        long after = before + credits;
        long restoredTest = Math.max(0, Math.min(credits, testCreditsRestored));
        wallet.setBalance(after);
        TestCreditWallet.restore(wallet, restoredTest);
        wallet.setUpdatedAt(Instant.now());
        userCreditRepository.save(wallet);
        persistCreditTransaction(
                userId,
                credits,
                CreditTransactionType.CHARGE,
                REASON_AUDITION_CANCEL_REFUND,
                ref,
                grantedBy,
                "audition_cancel_refund",
                before,
                after,
                appliedFeeUsd,
                credits,
                restoredTest > 0 ? TestCreditEnvironment.TEST : null,
                restoredTest);
        return creditTransactionRepository
                .findFirstByUserIdAndTypeAndReasonAndReferenceId(
                        userId, CreditTransactionType.CHARGE, REASON_AUDITION_CANCEL_REFUND, ref)
                .map(CreditTransaction::getId)
                .orElseThrow();
    }

    @Transactional(readOnly = true)
    public CreditRuntimePublicDto getRuntimePublic() {
        CreditPolicyPublicDto apply = getPolicyPublicSnapshot(CreditPolicyKey.AUDITION_APPLY);
        CreditPolicy signup = creditPolicyRepository.findById(CreditPolicyKey.SIGNUP_CREDIT).orElse(null);
        boolean signupEnabled = signup != null && signup.isActive() && signup.getCost() > 0;
        long signupAmount = signupEnabled ? signup.getCost() : 0;
        return new CreditRuntimePublicDto(
                apply.getApplicationPaymentMode(),
                apply.getApplicationFeeCredits(),
                apply.getApplicationFeeUsd(),
                signupEnabled,
                signupAmount);
    }
}
