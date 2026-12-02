package com.audition.platform.application.org;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

/**
 * 기획사 승인 상태 전이.
 * 기본 경로: 국가 관리자가 자기 나라 신청을 최종 승인·반려한다(COUNTRY_APPROVE / COUNTRY_REJECT).
 * 본사(SUPER_ADMIN)는 어느 단계에서든 승인·반려(HQ_APPROVE / HQ_REJECT)로 결정을 덮어쓸 수 있고, 정지(SUSPEND)는 본사만 한다.
 * 예전 경로(SUBMIT → RECOMMEND → HQ_APPROVE)도 그대로 동작한다.
 */
public final class AgencyApproval {

    public static final String PENDING = "PENDING";
    public static final String COUNTRY_REVIEW = "COUNTRY_REVIEW";
    public static final String HQ_REVIEW = "HQ_REVIEW";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";
    public static final String SUSPENDED = "SUSPENDED";

    public static final String SUBMIT = "SUBMIT";
    public static final String SUPPLEMENT = "SUPPLEMENT";
    public static final String RECOMMEND = "RECOMMEND";
    public static final String COUNTRY_APPROVE = "COUNTRY_APPROVE";
    public static final String COUNTRY_REJECT = "COUNTRY_REJECT";
    public static final String HQ_APPROVE = "HQ_APPROVE";
    public static final String HQ_REJECT = "HQ_REJECT";
    public static final String SUSPEND = "SUSPEND";

    /** 아직 결정되지 않은 신청 상태. */
    public static final Set<String> OPEN = Set.of(PENDING, COUNTRY_REVIEW, HQ_REVIEW);

    private AgencyApproval() {
    }

    public static boolean open(String state) {
        return OPEN.contains(state);
    }

    public static String next(String current, String action, boolean hq) {
        if ((HQ_APPROVE.equals(action) || HQ_REJECT.equals(action)) && !hq) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "HQ_APPROVAL_REQUIRED");
        }
        if (SUSPEND.equals(action) && !hq) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "HQ_ONLY");
        }
        if (action == null) {
            throw invalid();
        }
        return switch (action) {
            case SUBMIT -> {
                if (!PENDING.equals(current)) {
                    throw invalid();
                }
                yield COUNTRY_REVIEW;
            }
            case SUPPLEMENT -> {
                if (!open(current)) {
                    throw invalid();
                }
                yield current;
            }
            case RECOMMEND -> {
                if (!PENDING.equals(current) && !COUNTRY_REVIEW.equals(current)) {
                    throw invalid();
                }
                yield HQ_REVIEW;
            }
            case COUNTRY_APPROVE -> {
                if (!open(current)) {
                    throw invalid();
                }
                yield APPROVED;
            }
            case COUNTRY_REJECT -> {
                if (!open(current)) {
                    throw invalid();
                }
                yield REJECTED;
            }
            case HQ_APPROVE -> {
                // 본사 덮어쓰기: 대기 중이거나 반려·정지된 신청을 승인(복구)한다.
                if (!open(current) && !REJECTED.equals(current) && !SUSPENDED.equals(current)) {
                    throw invalid();
                }
                yield APPROVED;
            }
            case HQ_REJECT -> {
                // 본사 덮어쓰기: 대기 중이거나 국가가 승인한 신청도 반려한다.
                if (!open(current) && !APPROVED.equals(current)) {
                    throw invalid();
                }
                yield REJECTED;
            }
            case SUSPEND -> {
                if (!APPROVED.equals(current)) {
                    throw invalid();
                }
                yield SUSPENDED;
            }
            default -> throw invalid();
        };
    }

    private static ResponseStatusException invalid() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "APPROVAL_TRANSITION_DENIED");
    }
}
