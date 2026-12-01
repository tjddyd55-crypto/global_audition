package com.audition.platform.application.iap;

import com.audition.platform.application.credit.SuperAdminAuthHelper;
import com.audition.platform.domain.credit.CreditPackageRepository;
import com.audition.platform.domain.iap.IapStoreProduct;
import com.audition.platform.domain.iap.IapStoreProductRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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

    public IapAdminService(
            IapStoreProductRepository repository,
            CreditPackageRepository packages,
            GooglePlayPurchaseVerifier googleVerifier,
            AppleStorePurchaseVerifier appleVerifier) {
        this.repository = repository;
        this.packages = packages;
        this.googleVerifier = googleVerifier;
        this.appleVerifier = appleVerifier;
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
        row.setGoogleProductId(trimToNull(body.googleProductId()));
        row.setAppleProductId(trimToNull(body.appleProductId()));
        row.setGoogleEnabled(body.googleEnabled());
        row.setAppleEnabled(body.appleEnabled());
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
        return view;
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
            String notes) {}
}