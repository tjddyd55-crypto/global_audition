package com.audition.platform.application.iap;

import com.audition.platform.application.credit.SuperAdminAuthHelper;
import com.audition.platform.domain.credit.CreditPackageRepository;
import com.audition.platform.domain.iap.IapStoreProduct;
import com.audition.platform.domain.iap.IapStoreProductRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class IapAdminService {

    private final IapStoreProductRepository repository;
    private final CreditPackageRepository packages;
    private final GooglePlayPurchaseVerifier googleVerifier;
    private final AppleStorePurchaseVerifier appleVerifier;
    private final JdbcTemplate jdbc;

    public IapAdminService(
            IapStoreProductRepository repository,
            CreditPackageRepository packages,
            GooglePlayPurchaseVerifier googleVerifier,
            AppleStorePurchaseVerifier appleVerifier,
            JdbcTemplate jdbc) {
        this.repository = repository;
        this.packages = packages;
        this.googleVerifier = googleVerifier;
        this.appleVerifier = appleVerifier;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list() {
        SuperAdminAuthHelper.requireSuperAdmin();
        return repository.findAllByOrderBySortOrderAscCreatedAtAsc().stream().map(this::toView).toList();
    }

    @Transactional
    public Map<String, Object> upsert(IapProductUpsert body) {
        SuperAdminAuthHelper.requireSuperAdmin();
        if (!packages.existsById(body.creditPackageId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "존재하지 않는 credit package");
        }
        IapStoreProduct row = repository.findByCreditPackageId(body.creditPackageId()).orElseGet(IapStoreProduct::new);
        if (row.getId() == null) {
            row.setCreditPackageId(body.creditPackageId());
            row.setCreatedAt(Instant.now());
        }
        String previousGoogle = row.getGoogleProductId();
        String previousApple = row.getAppleProductId();
        String googleId = trimToNull(body.googleProductId());
        String appleId = trimToNull(body.appleProductId());
        rejectSoldSkuChange(previousGoogle, googleId, "GOOGLE_PLAY");
        rejectSoldSkuChange(previousApple, appleId, "APPLE_IAP");
        String googleStatus = registration(body.googleRegistrationStatus(), row.getGoogleRegistrationStatus());
        String appleStatus = registration(body.appleRegistrationStatus(), row.getAppleRegistrationStatus());
        if (body.googleEnabled() && !"REGISTERED".equals(googleStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Google Play 판매는 스토어 등록 상태가 REGISTERED 일 때만 켤 수 있습니다. 관리자 가격 입력은 스토어 가격을 바꾸지 않습니다.");
        }
        if (body.appleEnabled() && !"REGISTERED".equals(appleStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Apple 판매는 스토어 등록 상태가 REGISTERED 일 때만 켤 수 있습니다. 관리자 가격 입력은 스토어 가격을 바꾸지 않습니다.");
        }
        row.setGoogleProductId(googleId);
        row.setAppleProductId(appleId);
        row.setGoogleRegistrationStatus(googleStatus);
        row.setAppleRegistrationStatus(appleStatus);
        row.setGoogleEnabled(body.googleEnabled());
        row.setAppleEnabled(body.appleEnabled());
        if (body.androidTargetPriceUsd() != null || body.iosTargetPriceUsd() != null) {
            row.setTargetPriceBasis("ADMIN_SET");
        }
        if (body.androidTargetPriceUsd() != null) {
            row.setAndroidTargetPriceUsd(body.androidTargetPriceUsd());
        }
        if (body.iosTargetPriceUsd() != null) {
            row.setIosTargetPriceUsd(body.iosTargetPriceUsd());
        }
        if (body.androidRecordedPriceAmount() != null) {
            row.setAndroidRecordedPriceAmount(body.androidRecordedPriceAmount());
            row.setAndroidRecordedPriceCurrency(currency(body.androidRecordedPriceCurrency()));
        }
        if (body.iosRecordedPriceAmount() != null) {
            row.setIosRecordedPriceAmount(body.iosRecordedPriceAmount());
            row.setIosRecordedPriceCurrency(currency(body.iosRecordedPriceCurrency()));
        }
        row.setSortOrder(body.sortOrder());
        row.setActive(body.active());
        row.setNotes(body.notes());
        row.setUpdatedAt(Instant.now());
        repository.save(row);
        return toView(row);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> connectionStatus() {
        SuperAdminAuthHelper.requireSuperAdmin();
        return Map.of(
                "googleConfigured", googleVerifier.configured(),
                "appleConfigured", appleVerifier.configured());
    }

    private Map<String, Object> toView(IapStoreProduct row) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", row.getId() == null ? null : row.getId().toString());
        view.put("creditPackageId", row.getCreditPackageId().toString());
        view.put("googleProductId", row.getGoogleProductId());
        view.put("appleProductId", row.getAppleProductId());
        view.put("googleEnabled", row.isGoogleEnabled());
        view.put("appleEnabled", row.isAppleEnabled());
        view.put("sortOrder", row.getSortOrder());
        view.put("active", row.isActive());
        view.put("notes", row.getNotes());
        view.put("updatedAt", row.getUpdatedAt());
        view.put("googleRegistrationStatus", row.getGoogleRegistrationStatus());
        view.put("appleRegistrationStatus", row.getAppleRegistrationStatus());
        view.put("androidTargetPriceUsd", row.getAndroidTargetPriceUsd());
        view.put("iosTargetPriceUsd", row.getIosTargetPriceUsd());
        view.put("targetPriceBasis", row.getTargetPriceBasis());
        view.put("priceExample15Usd", row.getPriceExample15Usd());
        view.put("priceExample30Usd", row.getPriceExample30Usd());
        view.put("examplePriceLabel", "제안가(미확정). 스토어 가격이 아니며 정산 수수료로 쓰지 않습니다.");
        view.put("androidRecordedPriceAmount", row.getAndroidRecordedPriceAmount());
        view.put("androidRecordedPriceCurrency", row.getAndroidRecordedPriceCurrency());
        view.put("iosRecordedPriceAmount", row.getIosRecordedPriceAmount());
        view.put("iosRecordedPriceCurrency", row.getIosRecordedPriceCurrency());
        view.put("recordedPriceLabel", "관리자가 기록한 가격. 스토어와 동기화되지 않았고 스토어 가격을 바꾸지 않습니다.");
        view.put("storePriceSynced", false);
        return view;
    }

    private void rejectSoldSkuChange(String previous, String next, String channel) {
        if (previous == null || previous.equals(next)) {
            return;
        }
        Boolean sold = jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM iap_store_receipts
                    WHERE channel = ? AND store_product_id = ? AND verification_status = 'VERIFIED'
                )
                """, Boolean.class, channel, previous);
        if (Boolean.TRUE.equals(sold)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "판매된 스토어 상품 ID는 바꿀 수 없습니다. 새 상품 ID를 만드세요.");
        }
    }

    private static String registration(String requested, String current) {
        String value = requested == null || requested.isBlank()
                ? (current == null ? "UNREGISTERED" : current)
                : requested.trim().toUpperCase(java.util.Locale.ROOT);
        if (!value.equals("UNREGISTERED") && !value.equals("MAPPED") && !value.equals("REGISTERED")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "스토어 등록 상태는 UNREGISTERED, MAPPED, REGISTERED 중 하나입니다.");
        }
        return value;
    }

    private static String currency(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "기록 가격의 통화 코드가 필요합니다.");
        }
        String code = raw.trim().toUpperCase(java.util.Locale.ROOT);
        if (code.length() != 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "통화 코드는 3자리여야 합니다.");
        }
        return code;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record IapProductUpsert(
            UUID creditPackageId,
            String googleProductId,
            String appleProductId,
            boolean googleEnabled,
            boolean appleEnabled,
            int sortOrder,
            boolean active,
            String notes,
            String googleRegistrationStatus,
            String appleRegistrationStatus,
            BigDecimal androidTargetPriceUsd,
            BigDecimal iosTargetPriceUsd,
            BigDecimal androidRecordedPriceAmount,
            String androidRecordedPriceCurrency,
            BigDecimal iosRecordedPriceAmount,
            String iosRecordedPriceCurrency) {}
}