package com.audition.platform.application.payment;

import com.audition.platform.application.audit.AdminAuditAction;
import com.audition.platform.application.audit.AdminAuditLogService;
import com.audition.platform.application.credit.CreditCatalogService;
import com.audition.platform.application.credit.CreditProductPolicy;
import com.audition.platform.application.credit.CreditService;
import com.audition.platform.api.dto.CreditPackageCatalogItemDto;
import com.audition.platform.domain.credit.CreditPackage;
import com.audition.platform.domain.credit.CreditPackageRepository;
import com.audition.platform.domain.payment.CustomerPaymentLink;
import com.audition.platform.domain.payment.CustomerPaymentLinkIssuerGrant;
import com.audition.platform.domain.payment.CustomerPaymentLinkIssuerGrantRepository;
import com.audition.platform.domain.payment.CustomerPaymentLinkRepository;
import com.audition.platform.domain.payment.CustomerPaymentLinkStatus;
import com.audition.platform.domain.payment.PaymentOrder;
import com.audition.platform.domain.payment.PaymentOrderRepository;
import com.audition.platform.domain.payment.PaymentOrderStatus;
import com.audition.platform.domain.payment.PlatformPaymentSettings;
import com.audition.platform.domain.payment.PlatformPaymentSettingsRepository;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class CustomerPaymentLinkService {

    private final CustomerPaymentLinkRepository links;
    private final CustomerPaymentLinkIssuerGrantRepository grants;
    private final CustomerPaymentLinkTokens tokens;
    private final CustomerPaymentLinkFeature feature;
    private final CustomerPaymentLinkAuthHelper auth;
    private final CustomerPaymentLinkRateLimiter rateLimiter;
    private final CustomerPaymentLinkLifecycle lifecycle;
    private final UserRepository users;
    private final CreditPackageRepository packages;
    private final CreditService credits;
    private final PaymentService payments;
    private final PaymentOrderRepository orders;
    private final PlatformPaymentSettingsRepository paymentSettings;
    private final AdminAuditLogService audit;
    private final String webBaseUrl;
    private final CreditProductPolicy productPolicy;
    private final CreditCatalogService catalog;

    public CustomerPaymentLinkService(
            CustomerPaymentLinkRepository links,
            CustomerPaymentLinkIssuerGrantRepository grants,
            CustomerPaymentLinkTokens tokens,
            CustomerPaymentLinkFeature feature,
            CustomerPaymentLinkAuthHelper auth,
            CustomerPaymentLinkRateLimiter rateLimiter,
            CustomerPaymentLinkLifecycle lifecycle,
            UserRepository users,
            CreditPackageRepository packages,
            CreditService credits,
            PaymentService payments,
            PaymentOrderRepository orders,
            PlatformPaymentSettingsRepository paymentSettings,
            AdminAuditLogService audit,
            @Value("${app.customer-payment-link.web-base-url:${app.public-base-url:http://localhost:3000}}") String webBaseUrl,
            CreditProductPolicy productPolicy,
            CreditCatalogService catalog) {
        this.links = links;
        this.grants = grants;
        this.tokens = tokens;
        this.feature = feature;
        this.auth = auth;
        this.rateLimiter = rateLimiter;
        this.lifecycle = lifecycle;
        this.users = users;
        this.packages = packages;
        this.credits = credits;
        this.payments = payments;
        this.orders = orders;
        this.paymentSettings = paymentSettings;
        this.audit = audit;
        this.webBaseUrl = webBaseUrl.replaceAll("/+$", "");
        this.productPolicy = productPolicy;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> featureStatus() {
        auth.requireIssuer();
        return Map.of(
                "envEnabled", feature.envEnabled(),
                "dbEnabled", feature.dbEnabled(),
                "operational", feature.operational());
    }

    @Transactional
    public Map<String, Object> patchFeature(boolean dbEnabled) {
        auth.requireSuperAdminForSettings();
        PlatformPaymentSettings row = paymentSettings.findById((short) 1).orElseGet(() -> {
            PlatformPaymentSettings created = new PlatformPaymentSettings();
            created.setId((short) 1);
            return created;
        });
        boolean before = row.isCustomerPaymentLinkEnabled();
        row.setCustomerPaymentLinkEnabled(dbEnabled);
        row.setUpdatedAt(Instant.now());
        row.setUpdatedBy(SecurityUtils.getCurrentUserId());
        paymentSettings.save(row);
        auditLog(
                SecurityUtils.getCurrentUserId(),
                AdminAuditAction.PAYMENT_SETTINGS_PATCH,
                "platform_payment_settings",
                "customer_payment_link",
                Map.of("customerPaymentLinkEnabled", before),
                Map.of("customerPaymentLinkEnabled", dbEnabled));
        return Map.of(
                "envEnabled", feature.envEnabled(),
                "dbEnabled", feature.dbEnabled(),
                "operational", feature.operational());
    }

    @Transactional(readOnly = true)
    public Page<Map<String, Object>> listMembers(String q, Pageable pageable) {
        auth.requireIssuer();
        Page<User> page = users.findAll(pageable);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (User user : page.getContent()) {
            if (q != null && !q.isBlank() && !matchesQuery(user, q)) {
                continue;
            }
            rows.add(memberView(user));
        }
        return new org.springframework.data.domain.PageImpl<>(rows, pageable, page.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> lookupMember(String q) {
        auth.requireIssuer();
        User user = resolveUser(q);
        return memberView(user);
    }

    @Transactional
    public Map<String, Object> issue(IssueCommand cmd) {
        auth.requireIssuer();
        requireOperational();
        User target = users.findById(cmd.targetUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND"));
        UUID packageId = cmd.packageId();
        if (packageId == null && !cmd.allowUserPackageChoice()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PACKAGE_REQUIRED");
        }
        if (packageId != null) {
            activePackage(packageId);
        }
        if (cmd.maxSuccessfulPayments() < 1 || cmd.maxSuccessfulPayments() > 10) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "MAX_PAYMENTS_INVALID");
        }
        Duration ttl = Duration.ofHours(cmd.validHours() <= 0 ? productPolicy.linkTtlHours() : cmd.validHours());
        Instant expiresAt = Instant.now().plus(ttl);

        String urlToken = tokens.newUrlToken();
        String securityCode = tokens.newSecurityCode();
        CustomerPaymentLink link = new CustomerPaymentLink();
        link.setTokenHash(tokens.hash(urlToken));
        link.setSecurityCodeHash(tokens.hash(securityCode));
        link.setTargetUserId(target.getId());
        link.setIssuedByAdminId(requireAdmin());
        link.setPackageId(packageId);
        link.setAllowUserPackageChoice(cmd.allowUserPackageChoice());
        link.setIssueReason(cmd.issueReason().trim());
        link.setSupportTicketRef(blankToNull(cmd.supportTicketRef()));
        link.setLinkStatus(CustomerPaymentLinkStatus.ISSUED);
        link.setExpiresAt(expiresAt);
        link.setMaxSuccessfulPayments(cmd.maxSuccessfulPayments());
        link.setSuccessfulPaymentCount(0);
        link.setCreatedAt(Instant.now());
        link.setUpdatedAt(Instant.now());
        links.save(link);

        String paymentUrl = webBaseUrl + "/pay/c/" + urlToken;
        UUID adminId = requireAdmin();
        audit(adminId, AdminAuditAction.CUSTOMER_PAYMENT_LINK_ISSUE, link.getId().toString(), null, linkSummary(link));
        String userLocale = CustomerPaymentLinkEmailTemplates.normalizeLocale(
                target.getTextSourceLocale() != null ? target.getTextSourceLocale() : "en");
        Map<String, String> email = CustomerPaymentLinkEmailTemplates.build(userLocale, paymentUrl, expiresAt);

        Map<String, Object> out = adminView(link, target, null);
        out.put("urlToken", urlToken);
        out.put("paymentUrl", paymentUrl);
        out.put("securityCode", securityCode);
        out.put("email", email);
        return out;
    }

    @Transactional
    public Map<String, Object> revoke(UUID linkId) {
        auth.requireIssuer();
        CustomerPaymentLink link = links.findByIdForUpdate(linkId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "LINK_NOT_FOUND"));
        if (link.getLinkStatus() == CustomerPaymentLinkStatus.USED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "LINK_ALREADY_USED");
        }
        UUID adminId = requireAdmin();
        link.setLinkStatus(CustomerPaymentLinkStatus.REVOKED);
        link.setRevokedAt(Instant.now());
        link.setRevokedBy(adminId);
        link.setActiveOrderNo(null);
        link.setUpdatedAt(Instant.now());
        links.save(link);
        User target = users.findById(link.getTargetUserId()).orElseThrow();
        audit(adminId, AdminAuditAction.CUSTOMER_PAYMENT_LINK_REVOKE, link.getId().toString(), null, linkSummary(link));
        return adminView(link, target, null);
    }

    @Transactional
    public Map<String, Object> reissue(UUID linkId, IssueCommand cmd) {
        CustomerPaymentLink old = links.findById(linkId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "LINK_NOT_FOUND"));
        revoke(linkId);
        UUID fixedPackage = old.getPackageId();
        if (cmd.packageId() != null) {
            fixedPackage = cmd.packageId();
        }
        boolean allowChoice = cmd.allowUserPackageChoice() || (fixedPackage == null && old.isAllowUserPackageChoice());
        IssueCommand next = new IssueCommand(
                old.getTargetUserId(),
                fixedPackage,
                allowChoice,
                cmd.issueReason() != null && !cmd.issueReason().isBlank() ? cmd.issueReason() : old.getIssueReason(),
                cmd.supportTicketRef() != null ? cmd.supportTicketRef() : old.getSupportTicketRef(),
                cmd.validHours() > 0 ? cmd.validHours() : 0,
                cmd.maxSuccessfulPayments() > 0 ? cmd.maxSuccessfulPayments() : old.getMaxSuccessfulPayments());
        Map<String, Object> created = issue(next);
        CustomerPaymentLink fresh = links.findById(UUID.fromString(String.valueOf(created.get("id")))).orElseThrow();
        old.setSupersededById(fresh.getId());
        old.setUpdatedAt(Instant.now());
        links.save(old);
        audit(
                requireAdmin(),
                AdminAuditAction.CUSTOMER_PAYMENT_LINK_REISSUE,
                linkId.toString(),
                Map.of("oldLinkId", old.getId().toString(), "status", old.getLinkStatus().name()),
                Map.of("newLinkId", fresh.getId().toString(), "supersededBy", fresh.getId().toString()));
        return created;
    }

    @Transactional(readOnly = true)
    public Page<Map<String, Object>> history(Pageable pageable) {
        auth.requireIssuer();
        return links.findAllByOrderByCreatedAtDesc(pageable).map(link -> {
            User target = users.findById(link.getTargetUserId()).orElse(null);
            return adminView(link, target, latestOrder(link));
        });
    }

    @Transactional(readOnly = true)
    public Map<String, Object> publicBootstrap(String rawToken, String clientKey) {
        rateLimiter.checkPublicContext(clientKey);
        requireOperational();
        CustomerPaymentLink link = requireByToken(rawToken);
        return publicView(link, null, true);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> sessionContext(String rawToken, UUID userId, String clientKey) {
        rateLimiter.checkPublicContext(clientKey);
        requireOperational();
        CustomerPaymentLink link = requireByToken(rawToken);
        User session = userId == null ? null : users.findById(userId).orElse(null);
        return publicView(link, session, false);
    }

    @Transactional
    public Map<String, Object> startPayment(
            String rawToken,
            UUID userId,
            UUID packageId,
            String paymentCountry,
            String providerId,
            String methodCode,
            String idempotencyKey) {
        rateLimiter.checkPaymentMutation(userId.toString());
        requireOperational();
        CustomerPaymentLink link = links.findByTokenHashForUpdate(tokens.hash(rawToken))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "LINK_NOT_FOUND"));
        assertPayable(link, userId);
        UUID pkgId = resolvePackageId(link, packageId);
        PaymentOrder active = activeOrder(link);
        if (active != null) {
            return payments.orderViewForUser(userId, active.getOrderNo());
        }
        String key = idempotencyKey == null || idempotencyKey.isBlank()
                ? "cpl-" + link.getId()
                : idempotencyKey.trim();
        Map<String, Object> created = payments.createOrder(userId, pkgId, paymentCountry, providerId, methodCode, key, link.getId());
        link.setLinkStatus(CustomerPaymentLinkStatus.IN_PROGRESS);
        link.setActiveOrderNo(String.valueOf(created.get("orderNo")));
        link.setUpdatedAt(Instant.now());
        links.save(link);
        return created;
    }

    @Transactional
    public Map<String, Object> confirmPayment(String rawToken, UUID userId, String orderNo, String scenario, Long clientMinor, String paymentKey) {
        rateLimiter.checkPaymentMutation(userId.toString());
        CustomerPaymentLink link = requireByToken(rawToken);
        assertPayable(link, userId);
        if (link.getActiveOrderNo() == null || !link.getActiveOrderNo().equals(orderNo)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "LINK_ORDER_MISMATCH");
        }
        Map<String, Object> out = payments.confirm(userId, orderNo, scenario, clientMinor, paymentKey);
        out.put("linkStatus", refreshedStatus(link.getId()));
        return out;
    }

    @Transactional
    public Map<String, Object> cancelPayment(String rawToken, UUID userId, String orderNo) {
        CustomerPaymentLink link = requireByToken(rawToken);
        assertPayable(link, userId);
        Map<String, Object> out = payments.cancel(userId, orderNo);
        out.put("linkStatus", refreshedStatus(link.getId()));
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, String> emailPreview(UUID linkId, String locale) {
        auth.requireIssuer();
        CustomerPaymentLink link = links.findById(linkId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "LINK_NOT_FOUND"));
        String loc = CustomerPaymentLinkEmailTemplates.normalizeLocale(locale);
        String url = webBaseUrl + "/pay/c/{token-at-issue}";
        return CustomerPaymentLinkEmailTemplates.build(loc, url, link.getExpiresAt());
    }

    private String refreshedStatus(UUID linkId) {
        return links.findById(linkId).map(l -> effectiveStatus(l).name()).orElse("UNKNOWN");
    }

    private void requireOperational() {
        if (!feature.operational()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "FEATURE_DISABLED");
        }
    }

    private CustomerPaymentLink requireByToken(String rawToken) {
        if (rawToken == null || rawToken.length() < 16) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "LINK_NOT_FOUND");
        }
        return links.findByTokenHash(tokens.hash(rawToken))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "LINK_NOT_FOUND"));
    }

    private void assertPayable(CustomerPaymentLink link, UUID userId) {
        if (!link.getTargetUserId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "LINK_MEMBER_MISMATCH");
        }
        CustomerPaymentLinkStatus status = effectiveStatus(link);
        if (status == CustomerPaymentLinkStatus.REVOKED
                || status == CustomerPaymentLinkStatus.USED
                || status == CustomerPaymentLinkStatus.EXPIRED) {
            throw new ResponseStatusException(HttpStatus.GONE, "LINK_NOT_PAYABLE");
        }
        if (status != CustomerPaymentLinkStatus.ISSUED && status != CustomerPaymentLinkStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.GONE, "LINK_NOT_PAYABLE");
        }
    }

    private CustomerPaymentLinkStatus effectiveStatus(CustomerPaymentLink link) {
        if (link.getLinkStatus() == CustomerPaymentLinkStatus.REVOKED || link.getLinkStatus() == CustomerPaymentLinkStatus.USED) {
            return link.getLinkStatus();
        }
        if (Instant.now().isAfter(link.getExpiresAt())) {
            return CustomerPaymentLinkStatus.EXPIRED;
        }
        return link.getLinkStatus();
    }

    private PaymentOrder activeOrder(CustomerPaymentLink link) {
        if (link.getActiveOrderNo() == null) {
            return null;
        }
        PaymentOrder order = orders.findByOrderNo(link.getActiveOrderNo()).orElse(null);
        if (order == null) {
            return null;
        }
        if (order.getStatus() == PaymentOrderStatus.READY || order.getStatus() == PaymentOrderStatus.CREATED) {
            return order;
        }
        return null;
    }

    private UUID resolvePackageId(CustomerPaymentLink link, UUID requested) {
        if (link.getPackageId() != null) {
            if (requested != null && !requested.equals(link.getPackageId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PACKAGE_LOCKED");
            }
            return link.getPackageId();
        }
        if (!link.isAllowUserPackageChoice()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PACKAGE_REQUIRED");
        }
        if (requested == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PACKAGE_REQUIRED");
        }
        return activePackage(requested).getId();
    }

    private CreditPackage activePackage(UUID packageId) {
        CreditPackage pkg = packages.findById(packageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "PACKAGE_NOT_FOUND"));
        productPolicy.assertLinkIssuable(pkg);
        return pkg;
    }

    private Map<String, Object> publicView(CustomerPaymentLink link, User session, boolean scrubMember) {
        CustomerPaymentLinkStatus status = effectiveStatus(link);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("featureEnabled", feature.operational());
        body.put("linkStatus", status.name());
        body.put("expiresAt", link.getExpiresAt().toString());
        body.put("allowUserPackageChoice", link.isAllowUserPackageChoice());
        boolean loggedIn = session != null;
        body.put("loggedIn", loggedIn);
        boolean matches = loggedIn && session.getId().equals(link.getTargetUserId());
        body.put("memberMatches", matches);
        if (matches) {
            body.put("creditBalance", credits.getBalance(session.getId()));
            body.put("memberNickname", session.getNickname());
            body.put("paymentCountry", defaultCountry(session));
            body.put("packages", packageOptions(link));
            if (link.getPackageId() != null) {
                packages.findById(link.getPackageId()).ifPresent(pkg -> body.put("fixedPackage", packageRow(pkg)));
            }
        } else if (!scrubMember) {
            body.put("loginRequired", true);
        }
        if (status == CustomerPaymentLinkStatus.REVOKED
                || status == CustomerPaymentLinkStatus.USED
                || status == CustomerPaymentLinkStatus.EXPIRED) {
            body.put("blocked", true);
        } else if (loggedIn && !matches) {
            body.put("blocked", true);
            body.put("blockReason", "LINK_MEMBER_MISMATCH");
        }
        return body;
    }

    private List<Map<String, Object>> packageOptions(CustomerPaymentLink link) {
        if (link.getPackageId() != null) {
            return List.of();
        }
        User target = users.findById(link.getTargetUserId()).orElse(null);
        String country = target == null ? null : defaultCountry(target);
        return catalog.listForSale("PERSONAL_LINK", country).stream().map(this::catalogRow).toList();
    }

    private Map<String, Object> catalogRow(CreditPackageCatalogItemDto pkg) {
        return Map.of(
                "id", pkg.getId(),
                "name", pkg.getName(),
                "price", pkg.getPrice(),
                "credits", pkg.getCredits(),
                "bonusCredits", pkg.getBonusCredits(),
                "currency", pkg.getCurrency());
    }

    private Map<String, Object> packageRow(CreditPackage pkg) {
        return Map.of(
                "id", pkg.getId().toString(),
                "name", pkg.getName(),
                "price", pkg.getPrice(),
                "credits", pkg.getCredits(),
                "bonusCredits", pkg.getBonusCredits());
    }

    private String defaultCountry(User user) {
        if (user.getCountryCode() != null && user.getCountryCode().length() == 2) {
            return user.getCountryCode().trim().toUpperCase(Locale.ROOT);
        }
        if (user.getNationality() != null && "KR".equalsIgnoreCase(user.getNationality())) {
            return "KR";
        }
        return "US";
    }

    private Map<String, Object> adminView(CustomerPaymentLink link, User target, PaymentOrder order) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", link.getId().toString());
        map.put("targetUserId", link.getTargetUserId().toString());
        map.put("issuedByAdminId", link.getIssuedByAdminId().toString());
        map.put("packageId", link.getPackageId() == null ? null : link.getPackageId().toString());
        map.put("allowUserPackageChoice", link.isAllowUserPackageChoice());
        map.put("issueReason", link.getIssueReason());
        map.put("supportTicketRef", link.getSupportTicketRef());
        map.put("linkStatus", effectiveStatus(link).name());
        map.put("expiresAt", link.getExpiresAt().toString());
        map.put("maxSuccessfulPayments", link.getMaxSuccessfulPayments());
        map.put("successfulPaymentCount", link.getSuccessfulPaymentCount());
        map.put("activeOrderNo", link.getActiveOrderNo());
        map.put("createdAt", link.getCreatedAt().toString());
        if (target != null) {
            map.put("targetEmail", target.getEmail());
            map.put("targetNickname", target.getNickname());
            map.put("targetName", target.getName());
            map.put("targetCountry", target.getCountryCode());
            map.put("targetBalance", credits.getBalance(target.getId()));
            map.put("targetLocale", target.getTextSourceLocale());
        }
        if (order != null) {
            map.put("paymentStatus", order.getStatus().name());
            map.put("orderNo", order.getOrderNo());
        }
        return map;
    }

    private Map<String, Object> memberView(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("userId", user.getId().toString());
        map.put("email", user.getEmail());
        map.put("nickname", user.getNickname());
        map.put("name", user.getName());
        map.put("country", user.getCountryCode());
        map.put("balance", credits.getBalance(user.getId()));
        map.put("locale", user.getTextSourceLocale());
        return map;
    }

    private PaymentOrder latestOrder(CustomerPaymentLink link) {
        if (link.getActiveOrderNo() != null) {
            return orders.findByOrderNo(link.getActiveOrderNo()).orElse(null);
        }
        return orders.findByUserIdOrderByCreatedAtDesc(link.getTargetUserId()).stream()
                .filter(o -> link.getId().equals(o.getCustomerPaymentLinkId()))
                .findFirst()
                .orElse(null);
    }

    private User resolveUser(String q) {
        if (q == null || q.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어가 필요합니다.");
        }
        String s = q.trim();
        if (s.contains("@")) {
            return users.findByEmail(s.toLowerCase(Locale.ROOT))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND"));
        }
        try {
            UUID id = UUID.fromString(s);
            return users.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND"));
        } catch (IllegalArgumentException e) {
            return users.findByNicknameIgnoreCase(s)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND"));
        }
    }

    private boolean matchesQuery(User user, String q) {
        String s = q.trim().toLowerCase(Locale.ROOT);
        return user.getEmail().toLowerCase(Locale.ROOT).contains(s)
                || user.getNickname().toLowerCase(Locale.ROOT).contains(s)
                || user.getId().toString().contains(s)
                || (user.getName() != null && user.getName().toLowerCase(Locale.ROOT).contains(s));
    }

    private UUID requireAdmin() {
        UUID id = SecurityUtils.getCurrentUserId();
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        return id;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Map<String, Object> linkSummary(CustomerPaymentLink link) {
        return Map.of(
                "targetUserId", link.getTargetUserId().toString(),
                "status", link.getLinkStatus().name(),
                "expiresAt", link.getExpiresAt().toString());
    }

    private void audit(UUID adminId, String action, String targetId, Object before, Object after) {
        auditLog(adminId, action, "customer_payment_link", targetId, before, after);
    }

    private void auditLog(UUID adminId, String action, String targetType, String targetId, Object before, Object after) {
        audit.log(adminId, action, targetType, targetId, before, after);
    }

    public record IssueCommand(
            UUID targetUserId,
            UUID packageId,
            boolean allowUserPackageChoice,
            String issueReason,
            String supportTicketRef,
            int validHours,
            int maxSuccessfulPayments) {
    }
}