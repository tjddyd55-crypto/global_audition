package com.audition.platform.application.casting;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.zone.ZoneRulesException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** 1:1 메시지와 면접 슬롯 입력 검증. 저장 전에 여기서 거절한다. */
public final class CastingThreadRules {

    public static final int MAX_BODY = 2000;
    public static final int MAX_LABEL = 80;
    public static final int MAX_NOTES = 1000;
    public static final int MAX_VENUE = 200;
    public static final int MAX_SLOTS = 5;
    public static final int MIN_SLOT_MINUTES = 15;
    public static final int MAX_SLOT_HOURS = 8;
    public static final int MAX_HORIZON_DAYS = 180;

    public static final Set<String> WRITABLE_OFFER = Set.of("SENT", "READ", "ACCEPTED");
    public static final String ONLINE = "ONLINE";
    public static final String OFFLINE = "OFFLINE";

    private static final Pattern MESSENGER_HOST = Pattern.compile(
            "(?i)(^|\\.)(t\\.me|wa\\.me|telegram\\.|instagram\\.|kakao|line\\.me|weixin|whatsapp\\.)");

    private CastingThreadRules() {
    }

    public record SlotInput(Instant startsAt, Instant endsAt) {
    }

    public record CleanMessage(String body, String materialUrl, String materialLabel) {
    }

    public record CleanSlot(Instant startsAt, Instant endsAt) {
    }

    public record CleanSchedule(
            String mode,
            String displayTimezone,
            String meetingUrl,
            String venueAddress,
            String notes,
            List<CleanSlot> slots) {
    }

    public static CleanMessage message(String body, String materialUrl, String materialLabel, boolean contactRestricted) {
        String text = required(body, MAX_BODY, "MESSAGE_REQUIRED", "MESSAGE_TOO_LONG");
        String url = https(materialUrl, "MATERIAL_URL_INVALID");
        String label = optional(materialLabel, MAX_LABEL, "MATERIAL_LABEL_TOO_LONG");
        if (url == null && label != null) {
            throw bad("MATERIAL_URL_REQUIRED");
        }
        if (contactRestricted && (CastingRules.containsContact(text) || CastingRules.containsContact(label) || messenger(url))) {
            throw bad("MINOR_CONTACT_TEXT");
        }
        return new CleanMessage(text, url, label);
    }

    public static CleanSchedule schedule(
            String mode,
            String timezone,
            String meetingUrl,
            String venue,
            String notes,
            List<SlotInput> slots,
            Instant now,
            boolean contactRestricted) {
        String place = code(mode);
        if (!ONLINE.equals(place) && !OFFLINE.equals(place)) {
            throw bad("INTERVIEW_MODE_INVALID");
        }
        String zone = timezone(timezone);
        String url = ONLINE.equals(place) ? requiredHttps(meetingUrl) : rejectIfPresent(meetingUrl);
        String address = OFFLINE.equals(place)
                ? required(venue, MAX_VENUE, "INTERVIEW_VENUE_REQUIRED", "INTERVIEW_VENUE_TOO_LONG")
                : absent(venue, "INTERVIEW_VENUE_UNEXPECTED");
        String memo = optional(notes, MAX_NOTES, "INTERVIEW_NOTES_TOO_LONG");
        if (contactRestricted && (CastingRules.containsContact(memo) || CastingRules.containsContact(address) || messenger(url))) {
            throw bad("MINOR_CONTACT_TEXT");
        }
        return new CleanSchedule(place, zone, url, address, memo, slots(slots, now));
    }

    public static List<CleanSlot> slots(List<SlotInput> raw, Instant now) {
        if (raw == null || raw.isEmpty()) {
            throw bad("INTERVIEW_SLOTS_REQUIRED");
        }
        if (raw.size() > MAX_SLOTS) {
            throw bad("INTERVIEW_SLOTS_LIMIT");
        }
        Instant horizon = now.plus(Duration.ofDays(MAX_HORIZON_DAYS));
        List<CleanSlot> out = new ArrayList<>();
        for (SlotInput slot : raw) {
            out.add(oneSlot(slot, now, horizon));
        }
        return List.copyOf(out);
    }

    public static boolean writableOffer(String effectiveStatus) {
        return WRITABLE_OFFER.contains(effectiveStatus);
    }

    public static boolean messenger(String url) {
        if (url == null) {
            return false;
        }
        try {
            String host = new java.net.URI(url).getHost();
            return host != null && MESSENGER_HOST.matcher(host).find();
        } catch (java.net.URISyntaxException ex) {
            return true;
        }
    }

    private static CleanSlot oneSlot(SlotInput slot, Instant now, Instant horizon) {
        if (slot == null || slot.startsAt() == null || slot.endsAt() == null || !slot.endsAt().isAfter(slot.startsAt())) {
            throw bad("INTERVIEW_SLOT_BOUNDS");
        }
        if (!slot.startsAt().isAfter(now)) {
            throw bad("INTERVIEW_SLOT_PAST");
        }
        if (slot.startsAt().isAfter(horizon)) {
            throw bad("INTERVIEW_SLOT_WINDOW");
        }
        Duration length = Duration.between(slot.startsAt(), slot.endsAt());
        if (length.toMinutes() < MIN_SLOT_MINUTES || length.compareTo(Duration.ofHours(MAX_SLOT_HOURS)) > 0) {
            throw bad("INTERVIEW_SLOT_TOO_LONG");
        }
        return new CleanSlot(slot.startsAt(), slot.endsAt());
    }

    private static String timezone(String raw) {
        if (raw == null || raw.isBlank() || raw.trim().length() > 64) {
            throw bad("INTERVIEW_TIMEZONE_INVALID");
        }
        try {
            return ZoneId.of(raw.trim()).getId();
        } catch (ZoneRulesException ex) {
            throw bad("INTERVIEW_TIMEZONE_INVALID");
        }
    }

    private static String requiredHttps(String raw) {
        String url = https(raw, "INTERVIEW_URL_INVALID");
        if (url == null) {
            throw bad("INTERVIEW_URL_INVALID");
        }
        return url;
    }

    private static String rejectIfPresent(String raw) {
        if (raw != null && !raw.isBlank()) {
            throw bad("INTERVIEW_URL_UNEXPECTED");
        }
        return null;
    }

    private static String https(String raw, String invalidCode) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String url = CastingHttpsUrls.httpsOrNull(raw);
        if (url == null) {
            throw bad(invalidCode);
        }
        return url;
    }

    private static String required(String raw, int max, String requiredCode, String tooLongCode) {
        if (raw == null || raw.trim().isEmpty()) {
            throw bad(requiredCode);
        }
        String text = raw.trim();
        if (text.length() > max) {
            throw bad(tooLongCode);
        }
        return text;
    }

    private static String optional(String raw, int max, String tooLongCode) {
        if (raw == null || raw.trim().isEmpty()) {
            return null;
        }
        String text = raw.trim();
        if (text.length() > max) {
            throw bad(tooLongCode);
        }
        return text;
    }

    private static String absent(String raw, String code) {
        if (raw != null && !raw.isBlank()) {
            throw bad(code);
        }
        return null;
    }

    private static String code(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toUpperCase(Locale.ROOT);
    }

    private static ResponseStatusException bad(String code) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, code);
    }
}
