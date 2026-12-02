package com.audition.platform.application.org;

import com.audition.platform.application.casting.UserNotificationService;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 기획사 신청 알림(user_notifications → 앱 알림함, Android 푸시 대상).
 * 문구는 클라이언트 카탈로그 키로만 남기고 연락처·사업자번호는 넣지 않는다.
 */
@Component
public class AgencyApplicationNotifier {

    public static final String NEW = "AGENCY_APPLICATION_NEW";
    public static final String APPROVED = "AGENCY_APPLICATION_APPROVED";
    public static final String REJECTED = "AGENCY_APPLICATION_REJECTED";
    public static final String SUPPLEMENT = "AGENCY_APPLICATION_SUPPLEMENT";
    public static final String SUSPENDED = "AGENCY_APPLICATION_SUSPENDED";

    public static final List<String> TYPES = List.of(NEW, APPROVED, REJECTED, SUPPLEMENT, SUSPENDED);

    /** 신청자 화면(웹 /my/studio/agency-application, 앱은 같은 링크를 신청 상태 화면으로 연다). */
    public static final String APPLICANT_LINK = "/my/studio/agency-application";
    public static final String COUNTRY_LINK = "/admin/country/approvals";
    public static final String HQ_LINK = "/admin/super/agencies";

    private final UserNotificationService notifications;
    private final JdbcOrgStore org;

    public AgencyApplicationNotifier(UserNotificationService notifications, JdbcOrgStore org) {
        this.notifications = notifications;
        this.org = org;
    }

    /** 새 신청: 그 나라 국가 관리자에게. 국가 관리자가 없으면 본사에 알린다. */
    public void newApplication(UUID agencyId, String countryCode, String displayName) {
        Map<String, String> params = params(displayName, countryCode, null);
        String dedupe = "agency-app-new:" + agencyId;
        var rep = org.activeRepUser(countryCode);
        if (rep.isPresent()) {
            notifications.notify(rep.get(), NEW, params, COUNTRY_LINK, dedupe);
            return;
        }
        for (UUID hq : org.activeHqUsers()) {
            notifications.notify(hq, NEW, params, HQ_LINK, dedupe);
        }
    }

    /** 결정 결과: 신청한 사용자에게. SUBMIT·RECOMMEND 같은 내부 단계는 알리지 않는다. */
    public void decision(UUID eventId, UUID applicantUserId, String action, String nextState,
                         String countryCode, String displayName, String reason) {
        if (applicantUserId == null) {
            return;
        }
        String type = switch (action) {
            case AgencyApproval.SUPPLEMENT -> SUPPLEMENT;
            case AgencyApproval.SUSPEND -> SUSPENDED;
            default -> AgencyApproval.APPROVED.equals(nextState) ? APPROVED
                    : AgencyApproval.REJECTED.equals(nextState) ? REJECTED : null;
        };
        if (type == null) {
            return;
        }
        String shownReason = SUPPLEMENT.equals(type) ? reason : null;
        notifications.notify(applicantUserId, type, params(displayName, countryCode, shownReason), APPLICANT_LINK,
                "agency-app:" + eventId);
    }

    private static Map<String, String> params(String displayName, String countryCode, String reason) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("agency", displayName == null ? "" : displayName);
        params.put("country", countryCode == null ? "" : countryCode);
        if (reason != null && !reason.isBlank()) {
            params.put("reason", reason.trim());
        }
        return params;
    }
}
