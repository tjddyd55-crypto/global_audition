package com.audition.platform.application.credit;

import com.audition.platform.domain.credit.CreditPackage;
import com.audition.platform.domain.credit.CreditPackageCountry;
import com.audition.platform.domain.credit.CreditPackageCountryRepository;
import com.audition.platform.domain.payment.PlatformPaymentSettings;
import com.audition.platform.domain.payment.PlatformPaymentSettingsRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Sellability rules for paid CREDIT packages. Audition application cost is a different policy.
 */
@Service
public class CreditProductPolicy {

    static final short SETTINGS_ID = 1;

    private final PlatformPaymentSettingsRepository settings;
    private final CreditPackageCountryRepository countries;

    public CreditProductPolicy(
            PlatformPaymentSettingsRepository settings,
            CreditPackageCountryRepository countries) {
        this.settings = settings;
        this.countries = countries;
    }

    @Transactional(readOnly = true)
    public int minCredits() {
        PlatformPaymentSettings row = settings.findById(SETTINGS_ID).orElse(null);
        if (row == null || row.getMinCreditPurchase() < 1) {
            return 5;
        }
        return row.getMinCreditPurchase();
    }

    @Transactional(readOnly = true)
    public int linkTtlHours() {
        PlatformPaymentSettings row = settings.findById(SETTINGS_ID).orElse(null);
        if (row == null || row.getCustomerPaymentLinkTtlHours() < 1) {
            return 72;
        }
        return row.getCustomerPaymentLinkTtlHours();
    }

    public boolean withinSaleWindow(CreditPackage pkg, Instant now) {
        if (pkg.getSaleStartsAt() != null && now.isBefore(pkg.getSaleStartsAt())) {
            return false;
        }
        return pkg.getSaleEndsAt() == null || now.isBefore(pkg.getSaleEndsAt());
    }

    public boolean visibleOn(CreditPackage pkg, CreditSaleChannel channel) {
        return switch (channel) {
            case WEB -> pkg.isTossEnabled() || pkg.isPaypalEnabled();
            case PERSONAL_LINK -> pkg.isPersonalLinkEnabled() && (pkg.isTossEnabled() || pkg.isPaypalEnabled());
            case WEB_TOSS -> pkg.isTossEnabled();
            case WEB_PAYPAL -> pkg.isPaypalEnabled();
            case WEB_MOCK -> true;
            case GOOGLE_PLAY, APPLE_IAP -> true;
        };
    }

    @Transactional(readOnly = true)
    public Map<UUID, Set<String>> countriesByPackage(Collection<UUID> packageIds) {
        Map<UUID, Set<String>> grouped = new HashMap<>();
        if (packageIds.isEmpty()) {
            return grouped;
        }
        for (CreditPackageCountry row : countries.findByPackageIdIn(packageIds)) {
            grouped.computeIfAbsent(row.getPackageId(), ignored -> new HashSet<>()).add(row.getCountryCode());
        }
        return grouped;
    }

    public boolean countryAllowed(Set<String> allowed, String country) {
        if (allowed == null || allowed.isEmpty()) {
            return true;
        }
        String normalized = normalizeCountry(country);
        return normalized != null && allowed.contains(normalized);
    }

    @Transactional(readOnly = true)
    public void assertPurchasable(CreditPackage pkg, String providerAdapter, boolean personalLink, String country) {
        assertCommon(pkg);
        if (personalLink) {
            require(pkg.isPersonalLinkEnabled(), "PERSONAL_LINK_DISABLED");
            require(pkg.isTossEnabled() || pkg.isPaypalEnabled(), "CHANNEL_UNAVAILABLE");
        }
        assertProvider(pkg, providerAdapter);
        assertCountry(pkg.getId(), country);
    }

    @Transactional(readOnly = true)
    public void assertLinkIssuable(CreditPackage pkg) {
        assertCommon(pkg);
        require(pkg.isPersonalLinkEnabled(), "PERSONAL_LINK_DISABLED");
        require(pkg.isTossEnabled() || pkg.isPaypalEnabled(), "CHANNEL_UNAVAILABLE");
    }

    @Transactional(readOnly = true)
    public void assertStorePackage(CreditPackage pkg, String country) {
        assertCommon(pkg);
        assertCountry(pkg.getId(), country);
    }

    @Transactional(readOnly = true)
    public void assertCommon(CreditPackage pkg) {
        require(pkg.isActive(), "PACKAGE_INACTIVE");
        require(withinSaleWindow(pkg, Instant.now()), "OUTSIDE_SALE_WINDOW");
        if (pkg.getCredits() < minCredits()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "BELOW_MIN_PURCHASE");
        }
    }

    public CreditSaleChannel saleChannel(String providerAdapter, boolean personalLink) {
        if (personalLink) {
            return CreditSaleChannel.PERSONAL_LINK;
        }
        return rail(providerAdapter);
    }

    public static CreditSaleChannel parseCatalogChannel(String raw) {
        if (raw == null || raw.isBlank() || "WEB".equalsIgnoreCase(raw)) {
            return CreditSaleChannel.WEB;
        }
        if ("PERSONAL_LINK".equalsIgnoreCase(raw)) {
            return CreditSaleChannel.PERSONAL_LINK;
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CHANNEL_UNAVAILABLE");
    }

    private void assertProvider(CreditPackage pkg, String providerAdapter) {
        switch (rail(providerAdapter)) {
            case WEB_TOSS -> require(pkg.isTossEnabled(), "TOSS_CHANNEL_DISABLED");
            case WEB_PAYPAL -> require(pkg.isPaypalEnabled(), "PAYPAL_CHANNEL_DISABLED");
            case WEB_MOCK, GOOGLE_PLAY, APPLE_IAP -> {
                // Mock is a dev rail. Store flags live on the IAP mapping, not the package row.
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CHANNEL_UNAVAILABLE");
        }
    }

    private void assertCountry(UUID packageId, String country) {
        List<CreditPackageCountry> rows = countries.findByPackageId(packageId);
        if (rows.isEmpty()) {
            return;
        }
        Set<String> allowed = new HashSet<>();
        for (CreditPackageCountry row : rows) {
            allowed.add(row.getCountryCode());
        }
        if (!countryAllowed(allowed, country)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "COUNTRY_UNAVAILABLE");
        }
    }

    static CreditSaleChannel rail(String providerAdapter) {
        String code = providerAdapter == null ? "" : providerAdapter.trim().toUpperCase(Locale.ROOT);
        if (code.contains("PAYPAL")) {
            return CreditSaleChannel.WEB_PAYPAL;
        }
        if (code.contains("TOSS")) {
            return CreditSaleChannel.WEB_TOSS;
        }
        if (code.contains("MOCK")) {
            return CreditSaleChannel.WEB_MOCK;
        }
        if (code.contains("GOOGLE")) {
            return CreditSaleChannel.GOOGLE_PLAY;
        }
        if (code.contains("APPLE")) {
            return CreditSaleChannel.APPLE_IAP;
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CHANNEL_UNAVAILABLE");
    }

    public static String normalizeCountry(String country) {
        if (country == null) {
            return null;
        }
        String trimmed = country.trim().toUpperCase(Locale.ROOT);
        if (trimmed.length() != 2) {
            return null;
        }
        return trimmed;
    }

    private static void require(boolean ok, String code) {
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, code);
        }
    }
}
