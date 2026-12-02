package com.audition.platform.api;

import com.audition.platform.application.payment.CustomerPaymentLinkService;
import com.audition.platform.application.payment.CustomerPaymentLinkService.IssueCommand;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/customer-payment-links")
public class CustomerPaymentLinkAdminController {

    private final CustomerPaymentLinkService service;

    public CustomerPaymentLinkAdminController(CustomerPaymentLinkService service) {
        this.service = service;
    }

    @GetMapping("/feature")
    public Map<String, Object> feature() {
        return service.featureStatus();
    }

    @PatchMapping("/feature")
    public Map<String, Object> patchFeature(@RequestBody FeaturePatch body) {
        return service.patchFeature(body.enabled());
    }

    @GetMapping("/members/lookup")
    public Map<String, Object> lookup(@RequestParam String q) {
        return service.lookupMember(q);
    }

    @GetMapping("/history")
    public Page<Map<String, Object>> history(
            @PageableDefault(size = 30, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.history(pageable);
    }

    @PostMapping
    public Map<String, Object> issue(@RequestBody IssueBody body) {
        return service.issue(new IssueCommand(
                body.targetUserId(),
                body.packageId(),
                body.allowUserPackageChoice(),
                body.issueReason(),
                body.supportTicketRef(),
                body.validHours() == null ? 72 : body.validHours(),
                body.maxSuccessfulPayments() == null ? 1 : body.maxSuccessfulPayments()));
    }

    @PostMapping("/{linkId}/revoke")
    public Map<String, Object> revoke(@PathVariable UUID linkId) {
        return service.revoke(linkId);
    }

    @PostMapping("/{linkId}/reissue")
    public Map<String, Object> reissue(@PathVariable UUID linkId, @RequestBody(required = false) IssueBody body) {
        IssueBody safe = body == null ? new IssueBody(null, null, false, null, null, 72, 1) : body;
        return service.reissue(linkId, new IssueCommand(
                safe.targetUserId(),
                safe.packageId(),
                safe.allowUserPackageChoice(),
                safe.issueReason(),
                safe.supportTicketRef(),
                safe.validHours() == null ? 72 : safe.validHours(),
                safe.maxSuccessfulPayments() == null ? 1 : safe.maxSuccessfulPayments()));
    }

    @GetMapping("/{linkId}/email-preview")
    public Map<String, String> emailPreview(@PathVariable UUID linkId, @RequestParam(required = false) String locale) {
        return service.emailPreview(linkId, locale);
    }

    public record FeaturePatch(boolean enabled) {
    }

    public record IssueBody(
            UUID targetUserId,
            UUID packageId,
            boolean allowUserPackageChoice,
            String issueReason,
            String supportTicketRef,
            Integer validHours,
            Integer maxSuccessfulPayments) {
    }
}