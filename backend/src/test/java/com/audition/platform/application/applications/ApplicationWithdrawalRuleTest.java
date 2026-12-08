package com.audition.platform.application.applications;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationWithdrawalRuleTest {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    // 마감 2027-01-13 18:00 KST
    private static final Instant DEADLINE = Instant.parse("2027-01-13T09:00:00Z");

    @Test
    void deadlineDayIsInclusiveInAuditionZone() {
        assertTrue(ApplicationWithdrawalService.refundEligible(Instant.parse("2027-01-13T14:59:00Z"), DEADLINE, SEOUL, "OPEN")); // 13일 23:59 KST
        assertFalse(ApplicationWithdrawalService.refundEligible(Instant.parse("2027-01-13T15:00:00Z"), DEADLINE, SEOUL, "CLOSED")); // 14일 00:00 KST
        assertTrue(ApplicationWithdrawalService.refundEligible(Instant.parse("2027-01-01T00:00:00Z"), DEADLINE, SEOUL, "OPEN"));
    }

    @Test
    void noDeadlineRefundsOnlyWhileOpenAndCancelledNever() {
        assertTrue(ApplicationWithdrawalService.refundEligible(Instant.now(), null, SEOUL, "OPEN"));
        assertFalse(ApplicationWithdrawalService.refundEligible(Instant.now(), null, SEOUL, "CLOSED"));
        assertFalse(ApplicationWithdrawalService.refundEligible(Instant.parse("2027-01-01T00:00:00Z"), DEADLINE, SEOUL, "CANCELLED"));
    }

    @Test
    void zoneFromOwnerThenCountryThenUtc() {
        assertEquals("Asia/Tokyo", ApplicationWithdrawalService.auditionZone("Asia/Tokyo", "KR").getId());
        assertEquals("Asia/Seoul", ApplicationWithdrawalService.auditionZone(null, "kr").getId());
        assertEquals("Z", ApplicationWithdrawalService.auditionZone("bad/zone", "XX").getId());
    }
}
