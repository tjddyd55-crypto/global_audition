package com.audition.platform.application.i18n.content;

import com.audition.platform.api.dto.TranslationQuotaPolicyPatchRequest;
import com.audition.platform.api.dto.TranslationQuotaPolicyView;
import com.audition.platform.application.credit.SuperAdminAuthHelper;
import com.audition.platform.application.i18n.LocaleRegistry;
import com.audition.platform.application.payment.PaymentEnvironmentGuard;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;

@Service
public class TranslationQuotaPolicyService {

    private final JdbcTranslationQuotaPolicyStore store;
    private final TranslationQueueProperties ceilings;
    private final EffectiveTranslationQueueLimits limits;
    private final PaymentEnvironmentGuard paymentGuard;
    private final LocaleRegistry locales;
    private final JdbcTemplate jdbc;

    public TranslationQuotaPolicyService(
            JdbcTranslationQuotaPolicyStore store,
            TranslationQueueProperties ceilings,
            EffectiveTranslationQueueLimits limits,
            PaymentEnvironmentGuard paymentGuard,
            LocaleRegistry locales,
            JdbcTemplate jdbc) {
        this.store = store;
        this.ceilings = ceilings;
        this.limits = limits;
        this.paymentGuard = paymentGuard;
        this.locales = locales;
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public TranslationQuotaPolicyView view() {
        SuperAdminAuthHelper.requireSuperAdmin();
        return buildView(store.require());
    }

    @Transactional
    public TranslationQuotaPolicyView update(TranslationQuotaPolicyPatchRequest request) {
        SuperAdminAuthHelper.requireSuperAdmin();
        TranslationQuotaPolicyRow current = store.require();
        boolean auto = request.getAutoTranslationEnabled() == null
                ? current.autoTranslationEnabled() : request.getAutoTranslationEnabled();
        long globalDaily = pick(request.getGlobalDailyBilledCharacters(), current.globalDailyBilledCharacters());
        long globalMonthly = pick(request.getGlobalMonthlyBilledCharacters(), current.globalMonthlyBilledCharacters());
        long userDaily = pick(request.getUserDailyBilledCharacters(), current.userDailyBilledCharacters());
        long userMonthly = pick(request.getUserMonthlyBilledCharacters(), current.userMonthlyBilledCharacters());
        long agencyDaily = pick(request.getAgencyDailyBilledCharacters(), current.agencyDailyBilledCharacters());
        long agencyMonthly = pick(request.getAgencyMonthlyBilledCharacters(), current.agencyMonthlyBilledCharacters());
        int forceCooldown = pickInt(request.getAuditionForceCooldownSeconds(), current.auditionForceCooldownSeconds());
        int forceDaily = pickInt(request.getAuditionForceMaxPerDay(), current.auditionForceMaxPerDay());
        int agencyForceDaily = pickInt(request.getAgencyForceMaxPerDay(), current.agencyForceMaxPerDay());

        validateAdmin(globalDaily, ceilings.getGlobalDailyBilledCharacters(), "전역 일 문자 상한");
        validateAdmin(globalMonthly, ceilings.getGlobalMonthlyBilledCharacters(), "전역 월 문자 상한");
        validateAdmin(userDaily, ceilings.getUserDailyBilledCharacters(), "사용자 일 문자 상한");
        validateAdmin(userMonthly, ceilings.getUserMonthlyBilledCharacters(), "사용자 월 문자 상한");
        validateAdmin(agencyDaily, ceilings.getAgencyDailyBilledCharacters(), "기획사 일 문자 상한");
        validateAdmin(agencyMonthly, ceilings.getAgencyMonthlyBilledCharacters(), "기획사 월 문자 상한");
        validateAdminInt(forceCooldown, ceilings.getAuditionForceCooldownSeconds(), "오디션 force 쿨다운(초)");
        validateAdminInt(forceDaily, ceilings.getAuditionForceMaxPerDay(), "오디션 일 force 최대");
        validateAdminInt(agencyForceDaily, ceilings.getAgencyForceMaxPerDay(), "기획사 일 force 최대");

        if (paymentGuard.production()) {
            if (globalDaily <= 0 || globalMonthly <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "운영 환경에서는 전역 일·월 문자 상한을 0(무제한)으로 저장할 수 없습니다.");
            }
        }

        Instant now = Instant.now();
        TranslationQuotaPolicyRow next = new TranslationQuotaPolicyRow(
                auto, globalDaily, globalMonthly, userDaily, userMonthly, agencyDaily, agencyMonthly,
                forceCooldown, forceDaily, agencyForceDaily, now, SecurityUtils.getCurrentUserId());
        store.update(next);
        return buildView(next);
    }

    private TranslationQuotaPolicyView buildView(TranslationQuotaPolicyRow admin) {
        YearMonth month = YearMonth.now(ZoneOffset.UTC);
        Instant dayStart = Instant.now().atZone(ZoneOffset.UTC).toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant monthStart = month.atDay(1).atStartOfDay().toInstant(ZoneOffset.UTC);

        long dailyUsed = sumEffectiveSince(dayStart);
        long monthlyUsed = sumEffectiveSince(monthStart);
        long cost = sumCostSince(monthStart);

        TranslationQuotaPolicyView view = new TranslationQuotaPolicyView();
        view.setAutoTranslationEnabled(admin.autoTranslationEnabled() && ceilings.isEnabled());
        view.setActiveTranslationTargets(locales.activeTargets());
        view.setAutoTranslationTargetCount(locales.activeTargets().size());
        view.setViewingDefault(locales.viewingDefault());
        view.setAgencyUiLocale(locales.agencyUiLocale());
        view.setSuperAdminUiLocale(locales.superAdminUiLocale());
        view.setPublicSelector(locales.publicSelector());
        view.setUiLocales(locales.uiLocales());
        view.setGlobalMonthlyCostMicroUsd(ceilings.getGlobalMonthlyCostMicroUsd());
        view.setAdminGlobalDailyBilledCharacters(admin.globalDailyBilledCharacters());
        view.setAdminGlobalMonthlyBilledCharacters(admin.globalMonthlyBilledCharacters());
        view.setAdminUserDailyBilledCharacters(admin.userDailyBilledCharacters());
        view.setAdminUserMonthlyBilledCharacters(admin.userMonthlyBilledCharacters());
        view.setAdminAgencyDailyBilledCharacters(admin.agencyDailyBilledCharacters());
        view.setAdminAgencyMonthlyBilledCharacters(admin.agencyMonthlyBilledCharacters());
        view.setAdminAuditionForceCooldownSeconds(admin.auditionForceCooldownSeconds());
        view.setAdminAuditionForceMaxPerDay(admin.auditionForceMaxPerDay());
        view.setAdminAgencyForceMaxPerDay(admin.agencyForceMaxPerDay());

        view.setCeilingGlobalDailyBilledCharacters(ceilings.getGlobalDailyBilledCharacters());
        view.setCeilingGlobalMonthlyBilledCharacters(ceilings.getGlobalMonthlyBilledCharacters());
        view.setCeilingUserDailyBilledCharacters(ceilings.getUserDailyBilledCharacters());
        view.setCeilingUserMonthlyBilledCharacters(ceilings.getUserMonthlyBilledCharacters());
        view.setCeilingAgencyDailyBilledCharacters(ceilings.getAgencyDailyBilledCharacters());
        view.setCeilingAgencyMonthlyBilledCharacters(ceilings.getAgencyMonthlyBilledCharacters());
        view.setCeilingAuditionForceCooldownSeconds(ceilings.getAuditionForceCooldownSeconds());
        view.setCeilingAuditionForceMaxPerDay(ceilings.getAuditionForceMaxPerDay());
        view.setCeilingAgencyForceMaxPerDay(ceilings.getAgencyForceMaxPerDay());

        view.setEffectiveGlobalDailyBilledCharacters(limits.getGlobalDailyBilledCharacters());
        view.setEffectiveGlobalMonthlyBilledCharacters(limits.getGlobalMonthlyBilledCharacters());
        view.setEffectiveUserDailyBilledCharacters(limits.getUserDailyBilledCharacters());
        view.setEffectiveUserMonthlyBilledCharacters(limits.getUserMonthlyBilledCharacters());
        view.setEffectiveAgencyDailyBilledCharacters(limits.getAgencyDailyBilledCharacters());
        view.setEffectiveAgencyMonthlyBilledCharacters(limits.getAgencyMonthlyBilledCharacters());
        view.setEffectiveAuditionForceCooldownSeconds(limits.getAuditionForceCooldownSeconds());
        view.setEffectiveAuditionForceMaxPerDay(limits.getAuditionForceMaxPerDay());
        view.setEffectiveAgencyForceMaxPerDay(limits.getAgencyForceMaxPerDay());

        view.setUsageDailyBilledCharacters(dailyUsed);
        view.setUsageMonthlyBilledCharacters(monthlyUsed);
        view.setEstimatedCostMicroUsd(cost);
        view.setUsageMonth(month.toString());
        view.setUpdatedAt(admin.updatedAt());

        long effDaily = limits.getGlobalDailyBilledCharacters();
        long effMonthly = limits.getGlobalMonthlyBilledCharacters();
        view.setRemainingDailyCharacters(effDaily > 0 ? Math.max(0, effDaily - dailyUsed) : null);
        view.setRemainingMonthlyCharacters(effMonthly > 0 ? Math.max(0, effMonthly - monthlyUsed) : null);
        view.setOverDailyLimit(effDaily > 0 && dailyUsed >= effDaily);
        view.setOverMonthlyLimit(effMonthly > 0 && monthlyUsed >= effMonthly);
        return view;
    }

    private long sumEffectiveSince(Instant since) {
        Long value = jdbc.queryForObject("""
                SELECT COALESCE(SUM(
                    CASE
                        WHEN status = 'PENDING' AND reserved_billed_characters IS NOT NULL THEN reserved_billed_characters
                        WHEN billed_characters IS NOT NULL THEN billed_characters
                        ELSE 0
                    END), 0)
                FROM content_translation_attempts
                WHERE started_at >= ?
                """, Long.class, Timestamp.from(since));
        return value == null ? 0L : value;
    }

    private long sumCostSince(Instant since) {
        Long value = jdbc.queryForObject("""
                SELECT COALESCE(SUM(estimated_cost_micro_usd), 0)
                FROM content_translation_attempts
                WHERE started_at >= ?
                """, Long.class, Timestamp.from(since));
        return value == null ? 0L : value;
    }

    private static long pick(Long requested, long current) {
        return requested == null ? current : requested;
    }

    private static int pickInt(Integer requested, int current) {
        return requested == null ? current : requested;
    }

    private void validateAdmin(long admin, long ceiling, String label) {
        if (admin < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + "은 0 이상이어야 합니다.");
        }
        if (ceiling > 0 && admin > ceiling) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    label + "은 환경 변수 상한(" + ceiling + ")을 초과할 수 없습니다.");
        }
    }

    private void validateAdminInt(int admin, int ceiling, String label) {
        if (admin < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + "은 0 이상이어야 합니다.");
        }
        if (ceiling > 0 && admin > ceiling) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    label + "은 환경 변수 상한(" + ceiling + ")을 초과할 수 없습니다.");
        }
    }
}