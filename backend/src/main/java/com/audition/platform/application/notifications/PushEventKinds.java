package com.audition.platform.application.notifications;

import java.util.List;
import java.util.regex.Pattern;

/**
 * 인앱 알림 중 Android/iOS 푸시로 넘기는 종류.
 * 스케줄러 SQL 의 IN 목록은 이 상수만 사용한다.
 */
public final class PushEventKinds {

    private static final Pattern SAFE = Pattern.compile("[A-Z0-9_]+");

    public static final List<String> USER_NOTIFICATIONS = List.of(
            "APPLICATION_RESULT",
            "CASTING_OFFER_NEW",
            "CASTING_OFFER_ACCEPTED",
            "CASTING_OFFER_DECLINED",
            "CASTING_OFFER_WITHDRAWN",
            "SAVED_AUDITION_DEADLINE",
            "NEW_MATCHING_AUDITION",
            "AGENCY_APPLICATION_NEW",
            "AGENCY_APPLICATION_APPROVED",
            "AGENCY_APPLICATION_REJECTED",
            "AGENCY_APPLICATION_SUPPLEMENT",
            "AGENCY_APPLICATION_SUSPENDED",
            "CASTING_THREAD_MESSAGE",
            "CASTING_INTERVIEW_PROPOSED",
            "CASTING_INTERVIEW_CONFIRMED",
            "CASTING_INTERVIEW_RESCHEDULE_REQUESTED",
            "CASTING_INTERVIEW_CANCELLED");

    private PushEventKinds() {
    }

    public static boolean userNotification(String type) {
        return type != null && USER_NOTIFICATIONS.contains(type);
    }

    /** SQL IN (...) 리터럴. 상수가 식별자가 아니면 기동 시점에 실패한다. */
    public static String userNotificationInClause() {
        StringBuilder sql = new StringBuilder();
        for (String type : USER_NOTIFICATIONS) {
            if (!SAFE.matcher(type).matches()) {
                throw new IllegalStateException("unsafe push kind");
            }
            if (!sql.isEmpty()) {
                sql.append(',');
            }
            sql.append('\'').append(type).append('\'');
        }
        return sql.toString();
    }
}
