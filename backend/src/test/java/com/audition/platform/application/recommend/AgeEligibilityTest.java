package com.audition.platform.application.recommend;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AgeEligibilityTest {

    @Test
    void koreanMinAndExclusiveMax() {
        AgeEligibility.Range range = AgeEligibility.parse(new String[] {"만 14세 이상", "만 19세 미만"});
        assertEquals(14, range.minInclusive());
        assertEquals(18, range.maxInclusive());
        assertEquals(AgeEligibility.Status.ELIGIBLE, AgeEligibility.evaluate(new String[] {"만 14세 이상", "만 19세 미만"}, 14));
        assertEquals(AgeEligibility.Status.ELIGIBLE, AgeEligibility.evaluate(new String[] {"만 14세 이상", "만 19세 미만"}, 18));
        assertEquals(AgeEligibility.Status.INELIGIBLE, AgeEligibility.evaluate(new String[] {"만 14세 이상", "만 19세 미만"}, 13));
        assertEquals(AgeEligibility.Status.INELIGIBLE, AgeEligibility.evaluate(new String[] {"만 14세 이상", "만 19세 미만"}, 19));
    }

    @Test
    void numericRangeAndEnglishMin() {
        AgeEligibility.Range span = AgeEligibility.parse(new String[] {"14-25세"});
        assertEquals(14, span.minInclusive());
        assertEquals(25, span.maxInclusive());
        assertEquals(AgeEligibility.Status.ELIGIBLE, AgeEligibility.evaluate(new String[] {"18+"}, 20));
        assertEquals(AgeEligibility.Status.INELIGIBLE, AgeEligibility.evaluate(new String[] {"18 and over"}, 17));
    }

    @Test
    void freeTextWithoutParsableAgeIsUnknown() {
        assertEquals(AgeEligibility.Status.UNKNOWN, AgeEligibility.evaluate(new String[] {"청소년 우대", "신입 가능"}, 16));
        assertEquals(AgeEligibility.Status.UNKNOWN, AgeEligibility.evaluate(new String[] {}, 16));
        assertEquals(AgeEligibility.Status.UNKNOWN, AgeEligibility.evaluate(new String[] {"만 14세 이상"}, null));
        assertNull(AgeEligibility.parse(new String[] {"나이는 문의"}).minInclusive());
        assertEquals(AgeEligibility.Status.UNKNOWN, AgeEligibility.evaluate(new String[] {"나이는 문의"}, 20));
    }

    @Test
    void birthYearRangeWithAgeHint() {
        String[] q = {"2003년 1월 1일 ~ 2012년 12월 31일 출생자 (만 14세~24세), 국적 무관"};
        AgeEligibility.Range r = AgeEligibility.parse(q);
        assertEquals(2003, r.birthYearFrom());
        assertEquals(2012, r.birthYearTo());
        assertEquals(14, r.minInclusive());
        assertEquals(24, r.maxInclusive());
        assertEquals(AgeEligibility.Status.INELIGIBLE, AgeEligibility.evaluate(q, 36, 1990));
        assertEquals(AgeEligibility.Status.ELIGIBLE, AgeEligibility.evaluate(q, 21, 2005));
        assertEquals(AgeEligibility.Status.INELIGIBLE, AgeEligibility.evaluate(q, 36));
    }

    @Test
    void shortBirthYearRangeDoesNotLeakIntoAgeRange() {
        String[] q = {"2003~2012년생"};
        AgeEligibility.Range r = AgeEligibility.parse(q);
        assertEquals(2003, r.birthYearFrom());
        assertNull(r.minInclusive());
        assertNull(r.maxInclusive());
        assertEquals(AgeEligibility.Status.ELIGIBLE, AgeEligibility.evaluate(q, 20, 2006));
        assertEquals(AgeEligibility.Status.UNKNOWN, AgeEligibility.evaluate(q, 20, null));
    }
}
