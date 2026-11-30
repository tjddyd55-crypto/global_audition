package com.audition.platform.api;

import com.audition.platform.api.dto.TranslationErrorView;
import com.audition.platform.api.dto.TranslationQuotaPolicyPatchRequest;
import com.audition.platform.api.dto.TranslationQuotaPolicyView;
import com.audition.platform.api.dto.TranslationProbeView;
import com.audition.platform.api.dto.TranslationSettingsPatchRequest;
import com.audition.platform.api.dto.TranslationSettingsView;
import com.audition.platform.api.dto.TranslationUsageView;
import com.audition.platform.application.i18n.translation.GoogleCloudTranslationProvider;
import com.audition.platform.application.i18n.translation.TranslationAdminQuery;
import com.audition.platform.application.i18n.translation.TranslationSettingsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/translation-settings")
public class AdminTranslationSettingsController {

    private final TranslationSettingsService translationSettingsService;
    private final GoogleCloudTranslationProvider google;
    private final TranslationAdminQuery adminQuery;
    private final com.audition.platform.application.i18n.content.TranslationQuotaPolicyService quotaPolicy;

    public AdminTranslationSettingsController(
            TranslationSettingsService translationSettingsService,
            GoogleCloudTranslationProvider google,
            TranslationAdminQuery adminQuery,
            com.audition.platform.application.i18n.content.TranslationQuotaPolicyService quotaPolicy) {
        this.translationSettingsService = translationSettingsService;
        this.google = google;
        this.adminQuery = adminQuery;
        this.quotaPolicy = quotaPolicy;
    }

    @GetMapping
    public TranslationSettingsView get() {
        return translationSettingsService.view();
    }

    @PatchMapping
    public TranslationSettingsView patch(@RequestBody TranslationSettingsPatchRequest request) {
        return translationSettingsService.update(request);
    }

    @PostMapping("/google/connection-test")
    public TranslationProbeView testGoogle() {
        return google.testConnection();
    }

    @GetMapping("/google/languages")
    public TranslationProbeView googleLanguages() {
        return google.supportedLanguages();
    }

    @GetMapping("/usage")
    public TranslationUsageView usage(@RequestParam(required = false) String month) {
        return translationSettingsService.monthlyUsage(month);
    }

    @GetMapping("/policy")
    public TranslationQuotaPolicyView policy() {
        return quotaPolicy.view();
    }

    @PatchMapping("/policy")
    public TranslationQuotaPolicyView patchPolicy(@RequestBody TranslationQuotaPolicyPatchRequest request) {
        return quotaPolicy.update(request);
    }

    @GetMapping("/queue")
    public java.util.Map<String, Object> queue() {
        return adminQuery.queueStatus();
    }

    @PostMapping("/queue/retry-failed")
    public java.util.Map<String, Object> retryFailed(@RequestParam(defaultValue = "50") int limit) {
        return adminQuery.retryFailed(limit);
    }

    @GetMapping("/errors")
    public List<TranslationErrorView> errors() {
        return adminQuery.recentErrors();
    }
}
