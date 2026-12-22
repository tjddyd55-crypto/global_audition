package com.audition.platform.application.iap;

import com.audition.platform.application.credit.CreditOrderSnapshot;
import com.audition.platform.application.credit.CreditProductPolicy;
import com.audition.platform.application.credit.CreditSaleChannel;
import com.audition.platform.application.credit.CreditService;
import com.audition.platform.application.payment.PaymentCatalogStore;
import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import com.audition.platform.application.payment.SettlementCurrency;
import com.audition.platform.domain.credit.CreditPackage;
import com.audition.platform.domain.credit.CreditPackageRepository;
import com.audition.platform.domain.iap.IapStoreProduct;
import com.audition.platform.domain.iap.IapStoreProductRepository;
import com.audition.platform.domain.iap.IapStoreReceipt;
import com.audition.platform.domain.iap.IapStoreReceiptRepository;
import com.audition.platform.domain.payment.PaymentOrder;
import com.audition.platform.domain.payment.PaymentOrderRepository;
import com.audition.platform.domain.payment.PaymentOrderStatus;
import org.springframework.context.annotation.Lazy;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class IapPaymentService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(IapPaymentService.class);


    private final IapStoreProductRepository productRepository;
    private final IapStoreReceiptRepository receiptRepository;
    private final PaymentOrderRepository orderRepository;
    private final CreditPackageRepository packageRepository;
    private final CreditService creditService;
    private final PaymentCatalogStore catalog;
    private final IapEnvironmentGuard iapEnvironmentGuard;
    private final PaymentEnvironmentGuard paymentEnvironmentGuard;
    private final GooglePlayPurchaseVerifier googleVerifier;
    private final AppleStorePurchaseVerifier appleVerifier;
    private final IapTestPurchaseVerifier testVerifier;
    private final IapSettlementRecorder settlementRecorder;
    private final IapRefundService refundService;
    private final IapGoogleServerConsumeService googleServerConsume;
    private final IapPaymentService self;
    private final CreditProductPolicy productPolicy;
    private final IapGoogleTestCheckoutAllowlist googleTestCheckoutAllowlist;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.audition.platform.application.consent.MinorPaymentGuard minorPaymentGuard;

    public IapPaymentService(
            IapStoreProductRepository productRepository,
            IapStoreReceiptRepository receiptRepository,
            PaymentOrderRepository orderRepository,
            CreditPackageRepository packageRepository,
            CreditService creditService,
            PaymentCatalogStore catalog,
            IapEnvironmentGuard iapEnvironmentGuard,
            PaymentEnvironmentGuard paymentEnvironmentGuard,
            GooglePlayPurchaseVerifier googleVerifier,
            AppleStorePurchaseVerifier appleVerifier,
            IapTestPurchaseVerifier testVerifier,
            IapSettlementRecorder settlementRecorder,
            IapRefundService refundService,
            IapGoogleServerConsumeService googleServerConsume,
            @Lazy IapPaymentService self,
            CreditProductPolicy productPolicy,
            IapGoogleTestCheckoutAllowlist googleTestCheckoutAllowlist) {
        this.productRepository = productRepository;
        this.receiptRepository = receiptRepository;
        this.orderRepository = orderRepository;
        this.packageRepository = packageRepository;
        this.creditService = creditService;
        this.catalog = catalog;
        this.iapEnvironmentGuard = iapEnvironmentGuard;
        this.paymentEnvironmentGuard = paymentEnvironmentGuard;
        this.googleVerifier = googleVerifier;
        this.appleVerifier = appleVerifier;
        this.testVerifier = testVerifier;
        this.settlementRecorder = settlementRecorder;
        this.refundService = refundService;
        this.googleServerConsume = googleServerConsume;
        this.self = self;
        this.productPolicy = productPolicy;
        this.googleTestCheckoutAllowlist = googleTestCheckoutAllowlist;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> publicRuntime() {
        return runtimeBody(googlePlayPublicCheckoutReady());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> runtimeForUser(UUID userId) {
        boolean testerCheckout = googlePlayTestCheckoutReady()
                && googleTestCheckoutAllowlist.allows(userId);
        return runtimeBody(googlePlayPublicCheckoutReady() || testerCheckout);
    }

    private Map<String, Object> runtimeBody(boolean googlePlayCheckoutAllowed) {
        Map<String, Object> body = new LinkedHashMap<>();
        boolean appleSandboxCheckout = appleSandboxCheckoutReady();
        // Shipped clients enable checkout on testCheckoutAllowed || liveCheckoutAllowed. Apple sandbox checkout
        // (App Review / TestFlight) is TEST money, so it is reported through testCheckoutAllowed.
        body.put("testCheckoutAllowed", iapEnvironmentGuard.testCheckoutAllowed() || appleSandboxCheckout);
        body.put("liveCheckoutAllowed", iapEnvironmentGuard.liveCheckoutAllowed());
        body.put("appleSandboxCheckoutAllowed", appleSandboxCheckout);
        // Public callers never receive tester checkout. Signed-in allowlisted users do.
        body.put("googlePlayCheckoutAllowed", googlePlayCheckoutAllowed);
        body.put("googlePlayTestCheckoutAllowed", googlePlayTestCheckoutReady());
        body.put("appleCheckoutAllowed", appleCheckoutReady());
        body.put("googleConfigured", googleVerifier.configured());
        body.put("appleConfigured", appleVerifier.configured());
        return body;
    }

    private boolean appleSandboxCheckoutReady() {
        if (!iapEnvironmentGuard.appleSandboxAllowed() || !appleVerifier.configured()) {
            return false;
        }
        PaymentCatalogStore.ProviderRow provider = catalog.provider(IapChannel.APPLE_IAP.name()).orElse(null);
        return provider != null && provider.enabled();
    }

    private boolean providerEnabled(IapChannel channel) {
        PaymentCatalogStore.ProviderRow provider = catalog.provider(channel.name()).orElse(null);
        return provider != null && provider.enabled();
    }

    private boolean googlePlayPublicCheckoutReady() {
        return providerEnabled(IapChannel.GOOGLE_PLAY)
                && googleVerifier.configured()
                && GooglePlayCheckoutAccess.publicCheckoutAllowed(iapEnvironmentGuard);
    }

    private boolean googlePlayTestCheckoutReady() {
        return providerEnabled(IapChannel.GOOGLE_PLAY)
                && googleVerifier.configured()
                && !iapEnvironmentGuard.liveCheckoutAllowed()
                && (iapEnvironmentGuard.testCheckoutAllowed() || iapEnvironmentGuard.googleTestCheckoutAllowed());
    }

    private boolean appleCheckoutReady() {
        if (!providerEnabled(IapChannel.APPLE_IAP) || !appleVerifier.configured()) {
            return false;
        }
        return iapEnvironmentGuard.checkoutAllowed(IapChannel.APPLE_IAP);
    }

    private boolean verifierConfigured(IapChannel channel) {
        return switch (channel) {
            case GOOGLE_PLAY -> googleVerifier.configured();
            case APPLE_IAP -> appleVerifier.configured();
        };
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> catalog(IapChannel channel) {
        List<IapStoreProduct> rows = switch (channel) {
            case GOOGLE_PLAY -> productRepository.findByActiveTrueAndGoogleEnabledTrueOrderBySortOrderAsc();
            case APPLE_IAP -> productRepository.findByActiveTrueAndAppleEnabledTrueOrderBySortOrderAsc();
        };
        List<Map<String, Object>> out = new ArrayList<>();
        for (IapStoreProduct row : rows) {
            CreditPackage pkg = packageRepository.findById(row.getCreditPackageId()).orElse(null);
            if (pkg == null || !pkg.isActive() || !"REGISTERED".equals(row.registrationStatusFor(channel))) {
                continue;
            }
            if (!productPolicy.withinSaleWindow(pkg, Instant.now()) || pkg.getCredits() < productPolicy.minCredits()) {
                continue;
            }
            String storeProductId = row.storeProductIdFor(channel);
            if (storeProductId == null || storeProductId.isBlank()) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("packageId", pkg.getId().toString());
            item.put("packageName", pkg.getName());
            item.put("credits", pkg.getCredits());
            item.put("bonusCredits", pkg.getBonusCredits());
            item.put("usdPrice", pkg.getPrice());
            item.put("storeProductId", storeProductId);
            item.put("channel", channel.name());
            item.put("featured", pkg.isFeatured());
            item.put("description", pkg.getDescription());
            item.put("currency", "STORE");
            out.add(item);
        }
        return out;
    }

    @Transactional
    public Map<String, Object> createOrder(UUID userId, UUID packageId, IapChannel channel) {
        if (minorPaymentGuard != null) {
            minorPaymentGuard.require(userId);
        }
        requireChannelEnabled(channel);
        requireGoogleCheckoutUser(userId, channel);
        String environment = iapEnvironmentGuard.resolveOrderEnvironment(channel);
        if (environment == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "IAP_CHECKOUT_DISABLED");
        }
        if (!iapEnvironmentGuard.testCheckoutAllowed() && !verifierConfigured(channel)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "IAP_VERIFIER_NOT_CONFIGURED");
        }
        IapStoreProduct mapping = productRepository.findByCreditPackageId(packageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "IAP 상품 매핑이 없습니다."));
        if (!mapping.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "비활성 IAP 상품입니다.");
        }
        boolean channelEnabled = channel == IapChannel.GOOGLE_PLAY ? mapping.isGoogleEnabled() : mapping.isAppleEnabled();
        if (!channelEnabled) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "채널에서 판매 중이 아닙니다.");
        }
        String storeProductId = mapping.storeProductIdFor(channel);
        if (storeProductId == null || storeProductId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "스토어 상품 ID가 없습니다.");
        }
        CreditPackage pkg = packageRepository.findById(packageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "패키지를 찾을 수 없습니다."));
        if (!"REGISTERED".equals(mapping.registrationStatusFor(channel))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "STORE_PRODUCT_UNREGISTERED");
        }
        productPolicy.assertStorePackage(pkg, null);
        Instant now = Instant.now();
        PaymentOrder order = new PaymentOrder();
        order.setOrderNo("ORD-" + UUID.randomUUID().toString().replace("-", ""));
        order.setUserId(userId);
        order.setPackageId(packageId);
        order.setProvider(channel.name());
        order.setAmount(SettlementCurrency.requireWholeUsd(pkg.getPrice()));
        order.setCurrency(SettlementCurrency.CODE);
        order.setChargeCurrency(SettlementCurrency.CODE);
        order.setChargeAmountMinor(SettlementCurrency.toTossAmount(pkg.getPrice(), SettlementCurrency.CODE));
        order.setStatus(PaymentOrderStatus.READY);
        order.setCredits(pkg.getCredits());
        order.setBonusCredits(pkg.getBonusCredits());
        order.setEnvironment(environment);
        order.setProviderConfigId(channel.name());
        order.setMethodCode("IN_APP");
        order.setCreditsIssued(pkg.getCredits() + pkg.getBonusCredits());
        CreditOrderSnapshot.capture(order, pkg, channel == IapChannel.GOOGLE_PLAY
                ? CreditSaleChannel.GOOGLE_PLAY
                : CreditSaleChannel.APPLE_IAP);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);
        orderRepository.save(order);
        Map<String, Object> body = orderView(order, storeProductId);
        body.put("appAccountToken", userId.toString());
        body.put("obfuscatedAccountId", userId.toString());
        return body;
    }

    public Map<String, Object> verifyPurchase(
            UUID userId,
            String orderNo,
            IapChannel channel,
            String storeProductId,
            String purchaseToken,
            String signedTransaction) {
        VerifyPurchaseResult result = self.verifyPurchaseInTransaction(
                userId, orderNo, channel, storeProductId, purchaseToken, signedTransaction);
        UUID receiptId = result.googleReceiptIdForServerConsume();
        if (receiptId != null) {
            googleServerConsume.tryConsumeReceipt(receiptId);
        }
        return result.response();
    }

    @Transactional
    public VerifyPurchaseResult verifyPurchaseInTransaction(
            UUID userId,
            String orderNo,
            IapChannel channel,
            String storeProductId,
            String purchaseToken,
            String signedTransaction) {
        PaymentOrder order = orderRepository.findByOrderNoForUpdate(orderNo.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다."));
        if (!order.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "주문에 접근할 수 없습니다.");
        }
        if (!channel.name().equals(order.getProvider())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "주문 채널이 일치하지 않습니다.");
        }
        if (order.getStatus() == PaymentOrderStatus.PAID) {
            return VerifyPurchaseResult.of(paidView(order), null);
        }
        if (order.getStatus() != PaymentOrderStatus.READY) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검증할 수 없는 주문 상태입니다.");
        }
        String expectedSku = expectedStoreProductId(order, channel);
        if (storeProductId == null || !expectedSku.equals(storeProductId.trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "STORE_PRODUCT_CLIENT_MISMATCH");
        }
        refundService.assertPurchaseNotRefunded(channel, purchaseToken, resolveTransactionHint(purchaseToken, signedTransaction));
        var command = new StorePurchaseVerifier.VerifyStorePurchaseCommand(
                userId, order.getOrderNo(), storeProductId, purchaseToken, signedTransaction, order.getEnvironment());
        StorePurchaseVerification verification = verifyWithStores(channel, command);
        if (!verification.accepted()) {
            order.setStatus(PaymentOrderStatus.FAILED);
            order.setFailReason(verification.failureCode());
            order.setUpdatedAt(Instant.now());
            orderRepository.save(order);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, verification.failureCode());
        }
        assertStoreProductMatchesOrder(channel, order, verification.storeProductId());
        if (verification.storeProductId() != null && !expectedSku.equals(verification.storeProductId().trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "STORE_PRODUCT_STORE_MISMATCH");
        }
        String txId = verification.storeTransactionId();
        if (txId == null || txId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "STORE_TX_MISSING");
        }
        String storeEnvironment = verification.environment();
        if (!iapEnvironmentGuard.storeEnvironmentAccepted(channel, storeEnvironment)) {
            // Keep the order READY: the store transaction stays unfinished on the device and can be
            // re-verified once the operator enables the matching environment. No credits are granted.
            log.warn("[iap] store environment not accepted channel={} env={} order={}",
                    channel, storeEnvironment, order.getOrderNo());
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    IapEnvironmentGuard.ENV_LIVE.equals(storeEnvironment) ? "IAP_LIVE_DISABLED" : "IAP_ENVIRONMENT_NOT_ACCEPTED");
        }
        if (!storeEnvironment.equals(order.getEnvironment())) {
            // Ledger tag follows the store-verified environment (e.g. App Review sandbox purchase → TEST).
            order.setEnvironment(storeEnvironment);
        }
        IapStoreReceipt existing = receiptRepository.findByChannelAndStoreTransactionId(channel.name(), txId).orElse(null);
        if (existing != null) {
            if (existing.getPaymentOrderId() != null && existing.getPaymentOrderId().equals(order.getId())) {
                finalizePaid(order, existing);
                UUID consumeId = googleServerConsumeReceiptIfNeeded(channel, existing);
                return VerifyPurchaseResult.of(paidView(order), consumeId);
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "DUPLICATE_STORE_TRANSACTION");
        }
        if (verification.purchaseToken() != null) {
            IapStoreReceipt byToken = receiptRepository.findByPurchaseToken(verification.purchaseToken()).orElse(null);
            if (byToken != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "DUPLICATE_PURCHASE_TOKEN");
            }
        }
        IapStoreReceipt receipt = new IapStoreReceipt();
        receipt.setChannel(channel.name());
        receipt.setStoreTransactionId(txId);
        receipt.setPurchaseToken(verification.purchaseToken());
        receipt.setPaymentOrderId(order.getId());
        receipt.setUserId(userId);
        receipt.setCreditPackageId(order.getPackageId());
        receipt.setStoreProductId(storeProductId);
        receipt.setEnvironment(verification.environment());
        receipt.setVerificationStatus("VERIFIED");
        receipt.setConsumeStatus("PENDING");
        googleServerConsume.markGooglePendingAfterGrant(receipt);
        receipt.setVerifiedAt(Instant.now());
        receipt.setRawPayload(verification.rawPayload());
        receipt.setCreatedAt(Instant.now());
        receipt.setUpdatedAt(Instant.now());
        receiptRepository.save(receipt);
        finalizePaid(order, receipt);
        Map<String, Object> body = paidView(order);
        body.put("consumeRequired", true);
        body.put("receiptId", receipt.getId().toString());
        body.put("serverConsumeScheduled", IapChannel.GOOGLE_PLAY == channel);
        UUID consumeId = googleServerConsumeReceiptIfNeeded(channel, receipt);
        return VerifyPurchaseResult.of(body, consumeId);
    }

    private static UUID googleServerConsumeReceiptIfNeeded(IapChannel channel, IapStoreReceipt receipt) {
        if (IapChannel.GOOGLE_PLAY != channel) {
            return null;
        }
        String status = receipt.getServerConsumeStatus();
        if ("SUCCESS".equals(status) || "NOT_APPLICABLE".equals(status)) {
            return null;
        }
        return receipt.getId();
    }

    @Transactional
    public Map<String, Object> acknowledgeConsume(UUID userId, UUID receiptId, boolean success) {
        IapStoreReceipt receipt = receiptRepository.findById(receiptId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "영수증을 찾을 수 없습니다."));
        if (!receipt.getUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "영수증에 접근할 수 없습니다.");
        }
        receipt.setConsumeStatus(success ? "ACKED" : "FAILED");
        receipt.setConsumeAckAt(Instant.now());
        receipt.setUpdatedAt(Instant.now());
        receiptRepository.save(receipt);
        return Map.of("receiptId", receiptId.toString(), "consumeStatus", receipt.getConsumeStatus());
    }

  private void finalizePaid(PaymentOrder order, IapStoreReceipt receipt) {
        if (order.getStatus() == PaymentOrderStatus.PAID) {
            return;
        }
        IapChannel grantChannel = IapChannel.parse(order.getProvider());
        if (!iapEnvironmentGuard.storeEnvironmentAccepted(grantChannel, order.getEnvironment())
                || !paymentEnvironmentGuard.permits(order.getProvider(), order.getEnvironment())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "IAP_CREDIT_GRANT_BLOCKED");
        }
        Instant now = Instant.now();
        order.setStatus(PaymentOrderStatus.PAID);
        order.setPaidAt(now);
        order.setProviderTxId(receipt.getStoreTransactionId());
        order.setPaymentKey(receipt.getPurchaseToken());
        order.setRawPayload(receipt.getRawPayload());
        order.setUpdatedAt(now);
        orderRepository.save(order);
        creditService.applyChargeFromPaymentOrder(order);
        settlementRecorder.recordPurchase(order, receipt, IapChannel.parse(order.getProvider()));
    }

    private StorePurchaseVerification verifyWithStores(
            IapChannel channel, StorePurchaseVerifier.VerifyStorePurchaseCommand command) {
        if (command.purchaseToken() != null && command.purchaseToken().startsWith(IapTestPurchaseVerifier.TOKEN_PREFIX)) {
            if ("LIVE".equalsIgnoreCase(command.environment()) || paymentEnvironmentGuard.production()) {
                return StorePurchaseVerification.rejected("TEST_TOKEN_BLOCKED_IN_LIVE");
            }
            if (testVerifier.permitsToken(command.environment(), command.purchaseToken())) {
                return testVerifier.tryVerify(channel, command);
            }
            return StorePurchaseVerification.rejected("TEST_VERIFIER_DISABLED");
        }
        return switch (channel) {
            case GOOGLE_PLAY -> googleVerifier.verify(command);
            case APPLE_IAP -> appleVerifier.verify(command);
        };
    }

    private String expectedStoreProductId(PaymentOrder order, IapChannel channel) {
        IapStoreProduct mapping = productRepository.findByCreditPackageId(order.getPackageId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "IAP 상품 매핑이 없습니다."));
        String sku = mapping.storeProductIdFor(channel);
        if (sku == null || sku.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "스토어 상품 ID가 없습니다.");
        }
        return sku.trim();
    }

    private void assertStoreProductMatchesOrder(IapChannel channel, PaymentOrder order, String storeReportedSku) {
        if (storeReportedSku == null || storeReportedSku.isBlank()) {
            return;
        }
        Optional<IapStoreProduct> bySku = switch (channel) {
            case GOOGLE_PLAY -> productRepository.findByGoogleProductIdAndActiveTrue(storeReportedSku.trim());
            case APPLE_IAP -> productRepository.findByAppleProductIdAndActiveTrue(storeReportedSku.trim());
        };
        bySku.ifPresent(mapping -> {
            if (!mapping.getCreditPackageId().equals(order.getPackageId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "STORE_PRODUCT_PACKAGE_MISMATCH");
            }
        });
    }

    private static String resolveTransactionHint(String purchaseToken, String signedTransaction) {
        if (signedTransaction != null && !signedTransaction.isBlank()) {
            return null;
        }
        return purchaseToken;
    }

    private void requireChannelEnabled(IapChannel channel) {
        PaymentCatalogStore.ProviderRow provider = catalog.provider(channel.name()).orElse(null);
        boolean enabled = provider != null && provider.enabled();
        if (!iapEnvironmentGuard.channelEnabled(channel, enabled)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "IAP_CHANNEL_DISABLED");
        }
    }

    private void requireGoogleCheckoutUser(UUID userId, IapChannel channel) {
        if (channel != IapChannel.GOOGLE_PLAY) {
            return;
        }
        if (!GooglePlayCheckoutAccess.userCheckoutAllowed(
                iapEnvironmentGuard, googleTestCheckoutAllowlist, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "IAP_GOOGLE_TEST_CHECKOUT_RESTRICTED");
        }
    }

    private static Map<String, Object> orderView(PaymentOrder order, String storeProductId) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("orderNo", order.getOrderNo());
        body.put("status", order.getStatus().name());
        body.put("packageId", order.getPackageId().toString());
        body.put("provider", order.getProvider());
        body.put("environment", order.getEnvironment());
        body.put("credits", order.getCredits());
        body.put("bonusCredits", order.getBonusCredits());
        body.put("amount", order.getAmount());
        body.put("currency", order.getCurrency());
        body.put("storeProductId", storeProductId);
        return body;
    }

    private Map<String, Object> paidView(PaymentOrder order) {
        Map<String, Object> body = orderView(order, null);
        body.put("balance", creditService.getBalance(order.getUserId()));
        return body;
    }
}