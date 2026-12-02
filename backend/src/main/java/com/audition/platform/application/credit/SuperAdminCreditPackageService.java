package com.audition.platform.application.credit;

import com.audition.platform.application.audit.AdminAuditAction;
import com.audition.platform.application.audit.AdminAuditLogService;
import com.audition.platform.application.payment.SettlementCurrency;
import com.audition.platform.api.dto.CreditPackageResponse;
import com.audition.platform.api.dto.CreditPackageUpsertRequest;
import com.audition.platform.domain.audit.AdminLog;
import com.audition.platform.domain.audit.AdminLogRepository;
import com.audition.platform.domain.credit.CreditPackage;
import com.audition.platform.domain.credit.CreditPackageCountry;
import com.audition.platform.domain.credit.CreditPackageCountryRepository;
import com.audition.platform.domain.credit.CreditPackageRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class SuperAdminCreditPackageService {

    private static final Pattern PRODUCT_CODE = Pattern.compile("^credits_[0-9]{3,}$");

    private final CreditPackageRepository creditPackageRepository;
    private final CreditPackageCountryRepository countries;
    private final AdminAuditLogService adminAuditLogService;
    private final AdminLogRepository adminLogs;
    private final CreditProductPolicy policy;
    private final JdbcTemplate jdbc;

    public SuperAdminCreditPackageService(
            CreditPackageRepository creditPackageRepository,
            CreditPackageCountryRepository countries,
            AdminAuditLogService adminAuditLogService,
            AdminLogRepository adminLogs,
            CreditProductPolicy policy,
            JdbcTemplate jdbc) {
        this.creditPackageRepository = creditPackageRepository;
        this.countries = countries;
        this.adminAuditLogService = adminAuditLogService;
        this.adminLogs = adminLogs;
        this.policy = policy;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public List<CreditPackageResponse> listAll() {
        SuperAdminAuthHelper.requireSuperAdmin();
        return creditPackageRepository.findAll().stream()
                .sorted(Comparator.comparingInt(CreditPackage::getSortOrder).thenComparing(CreditPackage::getPrice))
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> history(UUID id) {
        SuperAdminAuthHelper.requireSuperAdmin();
        if (!creditPackageRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "패키지를 찾을 수 없습니다.");
        }
        List<AdminLog> rows = adminLogs.findByTargetTypeAndTargetIdOrderByCreatedAtDesc("CREDIT_PACKAGE", id.toString());
        List<Map<String, Object>> out = new ArrayList<>();
        for (AdminLog row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.getId().toString());
            item.put("adminId", row.getAdminId().toString());
            item.put("action", row.getAction());
            item.put("at", row.getCreatedAt().toString());
            item.put("payload", row.getPayload());
            out.add(item);
        }
        return out;
    }

    @Transactional
    public CreditPackageResponse create(CreditPackageUpsertRequest body) {
        SuperAdminAuthHelper.requireSuperAdmin();
        CreditPackage pkg = new CreditPackage();
        Instant now = Instant.now();
        pkg.setCreatedAt(now);
        pkg.setUpdatedAt(now);
        pkg.setTossEnabled(true);
        pkg.setPaypalEnabled(true);
        pkg.setPersonalLinkEnabled(true);
        applyBody(pkg, body, true);
        pkg = creditPackageRepository.save(pkg);
        replaceCountries(pkg.getId(), body.getCountryCodes());
        log(AdminAuditAction.CREDIT_PACKAGE_CREATE, pkg, Map.of(), packageSnapshot(pkg));
        return toDto(pkg);
    }

    @Transactional
    public CreditPackageResponse update(UUID id, CreditPackageUpsertRequest body) {
        SuperAdminAuthHelper.requireSuperAdmin();
        CreditPackage pkg = creditPackageRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "패키지를 찾을 수 없습니다."));
        Map<String, Object> before = packageSnapshot(pkg);
        applyBody(pkg, body, false);
        pkg.setUpdatedAt(Instant.now());
        pkg = creditPackageRepository.save(pkg);
        if (body.getCountryCodes() != null) {
            replaceCountries(pkg.getId(), body.getCountryCodes());
        }
        log(AdminAuditAction.CREDIT_PACKAGE_UPDATE, pkg, before, packageSnapshot(pkg));
        return toDto(pkg);
    }

    @Transactional
    public void delete(UUID id) {
        SuperAdminAuthHelper.requireSuperAdmin();
        CreditPackage pkg = creditPackageRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "패키지를 찾을 수 없습니다."));
        if (verifiedStoreSale(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "판매 이력이 있는 상품은 삭제하지 않습니다. 판매 중지를 사용하세요.");
        }
        Map<String, Object> before = packageSnapshot(pkg);
        countries.deleteByPackageId(id);
        jdbc.update("DELETE FROM iap_store_products WHERE credit_package_id = ? AND NOT EXISTS (SELECT 1 FROM iap_store_receipts r WHERE r.credit_package_id = ?)", id, id);
        try {
            creditPackageRepository.deleteById(id);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "결제 이력이 있어 삭제하지 않습니다. 판매 중지를 사용하세요.");
        }
        UUID adminId = SecurityUtils.getCurrentUserId();
        if (adminId != null) {
            adminAuditLogService.log(adminId, AdminAuditAction.CREDIT_PACKAGE_DELETE, "CREDIT_PACKAGE", id.toString(), before, Map.of());
        }
    }

    private void applyBody(CreditPackage pkg, CreditPackageUpsertRequest body, boolean creating) {
        long credits = body.getCredits();
        BigDecimal price = SettlementCurrency.requireWholeUsd(body.getPrice());
        if (price.longValueExact() != credits) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "웹 가격(USD)은 크레딧 수량과 같아야 합니다.");
        }
        if (body.getBonusCredits() != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "기본 상품에는 보너스 크레딧을 붙이지 않습니다.");
        }
        boolean active = Boolean.TRUE.equals(body.getActive());
        if (active && (credits == 1 || credits == 3)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "1·3 크레딧 상품은 판매할 수 없습니다.");
        }
        if (active && credits < policy.minCredits()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "최소 구매 수량보다 작은 상품은 판매할 수 없습니다.");
        }
        if (!creating && pkg.getCredits() != credits && verifiedStoreSale(pkg.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "판매된 스토어 상품의 크레딧 수량은 바꿀 수 없습니다. 새 상품 ID를 만드세요.");
        }
        applyProductCode(pkg, body.getProductCode(), creating);
        applyWindow(pkg, body);
        pkg.setName(body.getName().trim());
        pkg.setPrice(price);
        pkg.setCredits(credits);
        pkg.setBonusCredits(0);
        pkg.setActive(active);
        pkg.setSortOrder(body.sortOrderOrDefault());
        if (body.getDescription() != null) {
            pkg.setDescription(blankToNull(body.getDescription()));
        }
        if (body.getFeatured() != null) {
            pkg.setFeatured(body.getFeatured());
        }
        if (body.getTossEnabled() != null) {
            pkg.setTossEnabled(body.getTossEnabled());
        }
        if (body.getPaypalEnabled() != null) {
            pkg.setPaypalEnabled(body.getPaypalEnabled());
        }
        if (body.getPersonalLinkEnabled() != null) {
            pkg.setPersonalLinkEnabled(body.getPersonalLinkEnabled());
        }
    }

    private void applyProductCode(CreditPackage pkg, String requested, boolean creating) {
        if (requested == null) {
            return;
        }
        String code = requested.trim();
        if (code.isEmpty()) {
            if (!creating && verifiedStoreSale(pkg.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "판매된 스토어 상품 ID는 비울 수 없습니다.");
            }
            pkg.setProductCode(null);
            return;
        }
        if (!PRODUCT_CODE.matcher(code).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "상품 ID는 credits_ 다음에 숫자 3자리 이상이어야 합니다.");
        }
        if (!creating && pkg.getProductCode() != null && !pkg.getProductCode().equals(code) && verifiedStoreSale(pkg.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "판매된 스토어 상품 ID는 바꿀 수 없습니다. 새 상품 ID를 만드세요.");
        }
        creditPackageRepository.findAll().stream()
                .filter(other -> code.equals(other.getProductCode()) && (pkg.getId() == null || !other.getId().equals(pkg.getId())))
                .findFirst()
                .ifPresent(other -> {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용 중인 상품 ID입니다.");
                });
        pkg.setProductCode(code);
    }

    private static void applyWindow(CreditPackage pkg, CreditPackageUpsertRequest body) {
        if (Boolean.TRUE.equals(body.getClearSaleWindow())) {
            pkg.setSaleStartsAt(null);
            pkg.setSaleEndsAt(null);
            return;
        }
        Instant start = body.getSaleStartsAt();
        Instant end = body.getSaleEndsAt();
        if (start == null && end == null) {
            return;
        }
        if (start != null && end != null && !end.isAfter(start)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "판매 종료는 시작보다 뒤여야 합니다.");
        }
        pkg.setSaleStartsAt(start);
        pkg.setSaleEndsAt(end);
    }

    private void replaceCountries(UUID packageId, List<String> requested) {
        if (requested == null) {
            return;
        }
        countries.deleteByPackageId(packageId);
        for (String raw : requested) {
            String code = CreditProductPolicy.normalizeCountry(raw);
            if (code == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "국가 코드는 2자리여야 합니다.");
            }
            CreditPackageCountry row = new CreditPackageCountry();
            row.setPackageId(packageId);
            row.setCountryCode(code);
            countries.save(row);
        }
    }

    private boolean verifiedStoreSale(UUID packageId) {
        Boolean sold = jdbc.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM iap_store_receipts
                    WHERE credit_package_id = ? AND verification_status = 'VERIFIED'
                )
                """, Boolean.class, packageId);
        return Boolean.TRUE.equals(sold);
    }

    private void log(String action, CreditPackage pkg, Map<String, Object> before, Map<String, Object> after) {
        UUID adminId = SecurityUtils.getCurrentUserId();
        if (adminId != null) {
            adminAuditLogService.log(adminId, action, "CREDIT_PACKAGE", pkg.getId().toString(), before, after);
        }
    }

    private Map<String, Object> packageSnapshot(CreditPackage pkg) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("id", pkg.getId() == null ? null : pkg.getId().toString());
        snapshot.put("productCode", pkg.getProductCode());
        snapshot.put("name", pkg.getName());
        snapshot.put("description", pkg.getDescription());
        snapshot.put("price", pkg.getPrice());
        snapshot.put("credits", pkg.getCredits());
        snapshot.put("bonusCredits", pkg.getBonusCredits());
        snapshot.put("active", pkg.isActive());
        snapshot.put("sortOrder", pkg.getSortOrder());
        snapshot.put("featured", pkg.isFeatured());
        snapshot.put("saleStartsAt", pkg.getSaleStartsAt() == null ? null : pkg.getSaleStartsAt().toString());
        snapshot.put("saleEndsAt", pkg.getSaleEndsAt() == null ? null : pkg.getSaleEndsAt().toString());
        snapshot.put("tossEnabled", pkg.isTossEnabled());
        snapshot.put("paypalEnabled", pkg.isPaypalEnabled());
        snapshot.put("personalLinkEnabled", pkg.isPersonalLinkEnabled());
        snapshot.put("countryCodes", countryCodes(pkg.getId()));
        return snapshot;
    }

    private CreditPackageResponse toDto(CreditPackage pkg) {
        CreditPackageResponse response = new CreditPackageResponse();
        response.setId(pkg.getId().toString());
        response.setName(pkg.getName());
        response.setPrice(pkg.getPrice());
        response.setCredits(pkg.getCredits());
        response.setBonusCredits(pkg.getBonusCredits());
        response.setActive(pkg.isActive());
        response.setSortOrder(pkg.getSortOrder());
        response.setCreatedAt(pkg.getCreatedAt());
        response.setUpdatedAt(pkg.getUpdatedAt());
        response.setProductCode(pkg.getProductCode());
        response.setDescription(pkg.getDescription());
        response.setFeatured(pkg.isFeatured());
        response.setSaleStartsAt(pkg.getSaleStartsAt());
        response.setSaleEndsAt(pkg.getSaleEndsAt());
        response.setTossEnabled(pkg.isTossEnabled());
        response.setPaypalEnabled(pkg.isPaypalEnabled());
        response.setPersonalLinkEnabled(pkg.isPersonalLinkEnabled());
        response.setCountryCodes(countryCodes(pkg.getId()));
        return response;
    }

    private List<String> countryCodes(UUID packageId) {
        if (packageId == null) {
            return List.of();
        }
        return countries.findByPackageId(packageId).stream()
                .map(CreditPackageCountry::getCountryCode)
                .map(code -> code.toUpperCase(Locale.ROOT))
                .sorted()
                .toList();
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
