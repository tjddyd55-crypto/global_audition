package com.audition.platform.api;

import com.audition.platform.api.dto.CreditPackageResponse;
import com.audition.platform.api.dto.CreditPackageUpsertRequest;
import com.audition.platform.application.credit.CreditCatalogSeedService;
import com.audition.platform.application.credit.CreditProductEconomicsService;
import com.audition.platform.application.credit.CreditPurchasePolicyService;
import com.audition.platform.application.credit.SuperAdminCreditPackageService;
import com.audition.platform.application.payment.StoreFeePolicyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/credit-packages")
public class SuperAdminCreditPackageController {

    private final SuperAdminCreditPackageService superAdminCreditPackageService;
    private final CreditCatalogSeedService seedService;
    private final CreditPurchasePolicyService purchasePolicyService;
    private final CreditProductEconomicsService economicsService;
    private final StoreFeePolicyService storeFeePolicyService;

    public SuperAdminCreditPackageController(
            SuperAdminCreditPackageService superAdminCreditPackageService,
            CreditCatalogSeedService seedService,
            CreditPurchasePolicyService purchasePolicyService,
            CreditProductEconomicsService economicsService,
            StoreFeePolicyService storeFeePolicyService) {
        this.superAdminCreditPackageService = superAdminCreditPackageService;
        this.seedService = seedService;
        this.purchasePolicyService = purchasePolicyService;
        this.economicsService = economicsService;
        this.storeFeePolicyService = storeFeePolicyService;
    }

    @PostMapping("/reconcile-catalog")
    public Map<String, Object> reconcileCatalog() {
        return seedService.reconcile();
    }

    @GetMapping("/purchase-policy")
    public Map<String, Object> purchasePolicy() {
        return purchasePolicyService.current();
    }

    @org.springframework.web.bind.annotation.PutMapping("/purchase-policy")
    public Map<String, Object> updatePurchasePolicy(@RequestBody PurchasePolicyBody body) {
        return purchasePolicyService.update(body.minCreditPurchase(), body.customerPaymentLinkTtlHours());
    }

    @GetMapping("/store-fee-policies")
    public List<Map<String, Object>> storeFeePolicies() {
        return storeFeePolicyService.list();
    }

    @org.springframework.web.bind.annotation.PutMapping("/store-fee-policies/{platform}")
    public Map<String, Object> updateStoreFeePolicy(
            @PathVariable String platform,
            @RequestBody StoreFeeBody body) {
        return storeFeePolicyService.update(platform, body.feeRateBps(), body.programStatus(), body.notes());
    }

    @GetMapping("/{id}/history")
    public List<Map<String, Object>> history(@PathVariable UUID id) {
        return superAdminCreditPackageService.history(id);
    }

    @GetMapping("/{id}/economics")
    public Map<String, Object> economics(@PathVariable UUID id) {
        return economicsService.forPackage(id);
    }

    @GetMapping
    public List<CreditPackageResponse> list() {
        return superAdminCreditPackageService.listAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreditPackageResponse create(@Valid @RequestBody CreditPackageUpsertRequest body) {
        return superAdminCreditPackageService.create(body);
    }

    @PutMapping("/{id}")
    public CreditPackageResponse update(@PathVariable UUID id, @Valid @RequestBody CreditPackageUpsertRequest body) {
        return superAdminCreditPackageService.update(id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        superAdminCreditPackageService.delete(id);
    }

    public record PurchasePolicyBody(int minCreditPurchase, int customerPaymentLinkTtlHours) {
    }

    public record StoreFeeBody(Integer feeRateBps, String programStatus, String notes) {
    }
}
