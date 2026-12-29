package com.audition.platform.application.casting;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CastingThreadRulesTest {

    private static final Instant NOW = Instant.parse("2027-03-01T00:00:00Z");

    @Test
    void messageRequiresBodyAndHttpsMaterial() {
        var clean = CastingThreadRules.message("  안녕하세요  ", "https://example.com/a", " 음원 ", false);
        assertEquals("안녕하세요", clean.body());
        assertEquals("https://example.com/a", clean.materialUrl());
        assertEquals("음원", clean.materialLabel());
        assertEquals("MESSAGE_REQUIRED", reason(() -> CastingThreadRules.message("  ", null, null, false)));
        assertEquals("MATERIAL_URL_INVALID", reason(() -> CastingThreadRules.message("hi", "javascript:alert(1)", null, false)));
        assertEquals("MATERIAL_URL_INVALID", reason(() -> CastingThreadRules.message("hi", "http://example.com", null, false)));
        assertEquals("MATERIAL_URL_REQUIRED", reason(() -> CastingThreadRules.message("hi", null, "label", false)));
        assertEquals("MINOR_CONTACT_TEXT", reason(() -> CastingThreadRules.message("mail me a@b.com", null, null, true)));
        assertEquals("MINOR_CONTACT_TEXT", reason(() ->
                CastingThreadRules.message("자료", "https://t.me/secret", null, true)));
        assertEquals("MINOR_CONTACT_TEXT", reason(() ->
                CastingThreadRules.message("자료", "https://example.com/a", "연락 a@b.com", true)));
        assertEquals("MINOR_CONTACT_TEXT", reason(() ->
                CastingThreadRules.message("자료", "https://example.com/a", "010-1234-5678", true)));
        var allowed = CastingThreadRules.message("자료", "https://example.com/a", "악보", true);
        assertEquals("악보", allowed.materialLabel());
    }

    @Test
    void slotsMustBeFutureBoundedAndLimited() {
        var ok = CastingThreadRules.slots(List.of(slot(NOW.plus(Duration.ofHours(2)), Duration.ofMinutes(30))), NOW);
        assertEquals(1, ok.size());
        assertEquals("INTERVIEW_SLOT_BOUNDS", reason(() ->
                CastingThreadRules.slots(List.of(slot(NOW.plus(Duration.ofHours(2)), Duration.ofMinutes(-1))), NOW)));
        assertEquals("INTERVIEW_SLOT_PAST", reason(() ->
                CastingThreadRules.slots(List.of(slot(NOW.minusSeconds(1), Duration.ofMinutes(30))), NOW)));
        assertEquals("INTERVIEW_SLOT_TOO_LONG", reason(() ->
                CastingThreadRules.slots(List.of(slot(NOW.plus(Duration.ofHours(2)), Duration.ofHours(9))), NOW)));
        assertEquals("INTERVIEW_SLOTS_LIMIT", reason(() -> CastingThreadRules.slots(sixSlots(), NOW)));
        assertEquals("INTERVIEW_SLOTS_REQUIRED", reason(() -> CastingThreadRules.slots(List.of(), NOW)));
    }

    @Test
    void onlineScheduleRequiresHttpsAndOfflineRequiresVenue() {
        var online = CastingThreadRules.schedule("online", "Asia/Seoul", "https://meet.example.com/r", null, "note",
                List.of(slot(NOW.plus(Duration.ofDays(1)), Duration.ofHours(1))), NOW, false);
        assertEquals("ONLINE", online.mode());
        assertEquals("Asia/Seoul", online.displayTimezone());
        assertEquals("INTERVIEW_URL_INVALID", reason(() -> CastingThreadRules.schedule("ONLINE", "UTC", "javascript:alert(1)",
                null, null, List.of(slot(NOW.plus(Duration.ofDays(1)), Duration.ofHours(1))), NOW, false)));
        assertEquals("INTERVIEW_VENUE_REQUIRED", reason(() -> CastingThreadRules.schedule("OFFLINE", "UTC", null, " ",
                null, List.of(slot(NOW.plus(Duration.ofDays(1)), Duration.ofHours(1))), NOW, false)));
        assertEquals("INTERVIEW_TIMEZONE_INVALID", reason(() -> CastingThreadRules.schedule("OFFLINE", "Not/AZone", null,
                "Seoul hall", null, List.of(slot(NOW.plus(Duration.ofDays(1)), Duration.ofHours(1))), NOW, false)));
        assertEquals("MINOR_CONTACT_TEXT", reason(() -> CastingThreadRules.schedule("OFFLINE", "UTC", null,
                "010-1234-5678", null, List.of(slot(NOW.plus(Duration.ofDays(1)), Duration.ofHours(1))), NOW, true)));
    }

    private static CastingThreadRules.SlotInput slot(Instant start, Duration length) {
        return new CastingThreadRules.SlotInput(start, start.plus(length));
    }

    private static List<CastingThreadRules.SlotInput> sixSlots() {
        List<CastingThreadRules.SlotInput> slots = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            slots.add(slot(NOW.plus(Duration.ofDays(i)), Duration.ofHours(1)));
        }
        return slots;
    }

    private static String reason(Runnable action) {
        return assertThrows(ResponseStatusException.class, action::run).getReason();
    }
}
