package com.audition.platform.application.casting;

import com.audition.platform.application.casting.CastingOfferStore.Offer;
import com.audition.platform.application.casting.CastingThreadRules.CleanMessage;
import com.audition.platform.application.casting.CastingThreadRules.CleanSchedule;
import com.audition.platform.application.casting.CastingThreadRules.CleanSlot;
import com.audition.platform.application.casting.CastingThreadRules.SlotInput;
import com.audition.platform.application.casting.CastingThreadStore.Message;
import com.audition.platform.application.casting.CastingThreadStore.Schedule;
import com.audition.platform.application.casting.CastingThreadStore.Slot;
import com.audition.platform.application.casting.CastingThreadViews.Conversation;
import com.audition.platform.application.casting.CastingThreadViews.MessageView;
import com.audition.platform.application.casting.CastingThreadViews.ScheduleView;
import com.audition.platform.application.casting.CastingThreadViews.SlotView;
import com.audition.platform.application.consent.MinorPolicyService;
import com.audition.platform.application.org.OrgRoles;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 캐스팅 제안의 1:1 메시지와 오디션·면접 일정.
 * 쓰기와 읽기는 그 제안의 기획사 계정과 대상 지원자만 한다.
 */
@Service
public class CastingThreadService {

    public static final String AGENCY = "AGENCY";
    public static final String APPLICANT = "APPLICANT";

    private final CastingOfferStore offers;
    private final CastingThreadStore threads;
    private final CastingSafetyStore safety;
    private final UserRepository users;
    private final UserNotificationService notifications;
    private final MinorPolicyService minorPolicy;

    public CastingThreadService(CastingOfferStore offers, CastingThreadStore threads, CastingSafetyStore safety,
                                UserRepository users, UserNotificationService notifications, MinorPolicyService minorPolicy) {
        this.offers = offers;
        this.threads = threads;
        this.safety = safety;
        this.users = users;
        this.notifications = notifications;
        this.minorPolicy = minorPolicy;
    }

    public Conversation conversation(UUID offerId, String side) {
        Participant party = require(offerId, side);
        return present(party.offer(), party.userId(), false);
    }

    @Transactional
    public Conversation markRead(UUID offerId, String side) {
        Participant party = require(offerId, side);
        threads.markRead(offerId, party.userId());
        return present(party.offer(), party.userId(), false);
    }

    @Transactional
    public Conversation post(UUID offerId, String side, String body, String materialUrl, String materialLabel) {
        Participant party = require(offerId, side);
        Guard guard = guardWrite(party.offer());
        CleanMessage clean = CastingThreadRules.message(body, materialUrl, materialLabel, guard.contactRestricted());
        UUID messageId = threads.insertMessage(offerId, party.userId(), side, clean);
        notifyOther(party, UserNotificationService.CASTING_THREAD_MESSAGE, "thread-msg:" + messageId);
        return present(reload(offerId), party.userId(), false);
    }

    @Transactional
    public Conversation propose(UUID offerId, String mode, String timezone, String meetingUrl, String venue,
                                String notes, List<SlotInput> slots) {
        Participant party = require(offerId, AGENCY);
        // 철회·거절이 먼저 커밋되면, 잠금 뒤에 다시 읽은 상태로 쓰기를 막는다.
        threads.lockOffer(offerId);
        Offer locked = reload(offerId);
        Guard guard = guardWrite(locked);
        if (threads.hasOpenSchedule(offerId)) {
            throw conflict("INTERVIEW_ALREADY_OPEN");
        }
        CleanSchedule clean = CastingThreadRules.schedule(mode, timezone, meetingUrl, venue, notes, slots, Instant.now(),
                guard.contactRestricted());
        UUID scheduleId = threads.insertSchedule(offerId, party.userId(), clean);
        notifyOther(new Participant(party.userId(), locked, party.side()),
                UserNotificationService.CASTING_INTERVIEW_PROPOSED, "interview-proposed:" + scheduleId);
        return present(reload(offerId), party.userId(), false);
    }

    @Transactional
    public Conversation replaceSlots(UUID offerId, UUID scheduleId, List<SlotInput> slots) {
        Participant party = require(offerId, AGENCY);
        guardWrite(party.offer());
        Schedule locked = lock(scheduleId, offerId);
        requireOpenForEdit(locked);
        List<CleanSlot> clean = CastingThreadRules.slots(slots, Instant.now());
        if (!threads.replaceSlots(scheduleId, locked.version(), clean)) {
            throw conflict("INTERVIEW_STATE_CONFLICT");
        }
        notifyOther(party, UserNotificationService.CASTING_INTERVIEW_PROPOSED, "interview-proposed:" + scheduleId + ":" + (locked.version() + 1));
        return present(reload(offerId), party.userId(), false);
    }

    @Transactional
    public Conversation cancel(UUID offerId, UUID scheduleId) {
        Participant party = require(offerId, AGENCY);
        guardWrite(party.offer());
        Schedule locked = lock(scheduleId, offerId);
        if (!threads.cancel(scheduleId, locked.version())) {
            throw conflict("INTERVIEW_STATE_CONFLICT");
        }
        notifyOther(party, UserNotificationService.CASTING_INTERVIEW_CANCELLED, "interview-cancelled:" + scheduleId);
        return present(reload(offerId), party.userId(), false);
    }

    @Transactional
    public Conversation confirm(UUID offerId, UUID scheduleId, UUID slotId) {
        Participant party = require(offerId, APPLICANT);
        guardWrite(party.offer());
        Schedule locked = lock(scheduleId, offerId);
        if (!"PROPOSED".equals(locked.status())) {
            throw conflict(terminalReason(locked.status()));
        }
        Slot slot = threads.slot(scheduleId, slotId).orElseThrow(() -> bad("INTERVIEW_SLOT_UNKNOWN"));
        if (!slot.startsAt().isAfter(Instant.now())) {
            throw conflict("INTERVIEW_SLOT_EXPIRED");
        }
        if (!threads.confirm(scheduleId, slotId, locked.version())) {
            throw conflict("INTERVIEW_STATE_CONFLICT");
        }
        notifyOther(party, UserNotificationService.CASTING_INTERVIEW_CONFIRMED, "interview-confirmed:" + scheduleId);
        return present(reload(offerId), party.userId(), false);
    }

    @Transactional
    public Conversation requestReschedule(UUID offerId, UUID scheduleId) {
        Participant party = require(offerId, APPLICANT);
        guardWrite(party.offer());
        Schedule locked = lock(scheduleId, offerId);
        if (!threads.requestReschedule(scheduleId, locked.version())) {
            throw conflict(terminalReason(locked.status()));
        }
        notifyOther(party, UserNotificationService.CASTING_INTERVIEW_RESCHEDULE_REQUESTED,
                "interview-reschedule:" + scheduleId);
        return present(reload(offerId), party.userId(), false);
    }

    /** 제안이 거절·철회·만료되면 열린 면접을 취소한다. 별도 알림은 제안 알림에 맡긴다. */
    @Transactional
    public void seal(UUID offerId) {
        if (offerId != null) {
            threads.seal(offerId);
        }
    }

    public Conversation audit(UUID offerId, Offer offer) {
        return present(offer, null, true);
    }

    private Conversation present(Offer offer, UUID viewerId, boolean audit) {
        MinorPolicyService.Status minor = minorPolicy.status(users.findById(offer.talentUserId()).orElse(null));
        String status = CastingService.effectiveStatus(offer);
        boolean contactRestricted = !minor.contactSharingAllowed();
        boolean blocked = safety.blocked(offer.talentUserId(), offer.agencyUserId());
        List<Message> messages = threads.messages(offer.id());
        List<Schedule> schedules = threads.schedules(offer.id());
        Map<UUID, List<Slot>> slots = slotsBySchedule(schedules);
        int unread = countUnread(messages, viewerId);
        return new Conversation(offer.id().toString(), status,
                !audit && CastingThreadRules.writableOffer(status) && !blocked,
                minor.minor(), minor.minor(), contactRestricted, unread,
                messages.stream().map(m -> messageView(m, viewerId)).toList(),
                schedules.stream().map(s -> scheduleView(s, slots.getOrDefault(s.id(), List.of()))).toList());
    }

    private Map<UUID, List<Slot>> slotsBySchedule(List<Schedule> schedules) {
        List<UUID> ids = schedules.stream().map(Schedule::id).toList();
        return threads.slotsFor(ids).stream().collect(java.util.stream.Collectors.groupingBy(Slot::scheduleId));
    }

    private static int countUnread(List<Message> messages, UUID viewerId) {
        if (viewerId == null) {
            return 0;
        }
        int n = 0;
        for (Message message : messages) {
            if (message.readAt() == null && !viewerId.equals(message.senderUserId())) {
                n++;
            }
        }
        return n;
    }

    private static MessageView messageView(Message message, UUID viewerId) {
        return new MessageView(message.id().toString(), message.senderUserId().toString(), message.senderRole(),
                message.body(), message.materialUrl(), message.materialLabel(), message.readAt(), message.createdAt(),
                viewerId != null && viewerId.equals(message.senderUserId()));
    }

    private static ScheduleView scheduleView(Schedule schedule, List<Slot> slots) {
        return new ScheduleView(schedule.id().toString(), schedule.mode(), schedule.displayTimezone(),
                schedule.meetingUrl(), schedule.venueAddress(), schedule.notes(), schedule.status(),
                schedule.confirmedSlotId() == null ? null : schedule.confirmedSlotId().toString(),
                schedule.confirmedAt(), schedule.cancelledAt(), schedule.createdAt(), schedule.updatedAt(),
                schedule.version(), slots.stream().map(CastingThreadService::slotView).toList());
    }

    private static SlotView slotView(Slot slot) {
        return new SlotView(slot.id().toString(), slot.startsAt(), slot.endsAt());
    }

    private Guard guardWrite(Offer offer) {
        if (!CastingThreadRules.writableOffer(CastingService.effectiveStatus(offer))) {
            throw conflict("THREAD_CLOSED");
        }
        if (safety.blocked(offer.talentUserId(), offer.agencyUserId())) {
            throw forbidden("THREAD_BLOCKED");
        }
        User talent = users.findById(offer.talentUserId()).orElse(null);
        boolean restricted = !minorPolicy.status(talent).contactSharingAllowed();
        return new Guard(restricted);
    }

    private Schedule lock(UUID scheduleId, UUID offerId) {
        return threads.lockSchedule(scheduleId, offerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "INTERVIEW_NOT_FOUND"));
    }

    private static void requireOpenForEdit(Schedule schedule) {
        if (!"PROPOSED".equals(schedule.status()) && !"RESCHEDULE_REQUESTED".equals(schedule.status())) {
            throw conflict(terminalReason(schedule.status()));
        }
    }

    private static String terminalReason(String status) {
        if ("CONFIRMED".equals(status)) {
            return "INTERVIEW_ALREADY_CONFIRMED";
        }
        if ("CANCELLED".equals(status)) {
            return "INTERVIEW_NOT_OPEN";
        }
        if ("RESCHEDULE_REQUESTED".equals(status)) {
            return "INTERVIEW_STATE_CONFLICT";
        }
        return "INTERVIEW_NOT_OPEN";
    }

    private void notifyOther(Participant party, String type, String dedupeKey) {
        boolean agency = AGENCY.equals(party.side());
        UUID recipient = agency ? party.offer().talentUserId() : party.offer().agencyUserId();
        String link = agency ? "/my/studio/casting/" + party.offer().id() : "/my/casting/" + party.offer().id();
        String name = displayName(party.userId());
        notifications.notify(recipient, type, Map.of("name", name, "title", party.offer().title()), link, dedupeKey);
    }

    private String displayName(UUID userId) {
        return users.findById(userId)
                .map(u -> first(u.getNickname(), u.getDisplayName()))
                .orElse("");
    }

    private static String first(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value.trim();
            }
        }
        return "";
    }

    private Offer reload(UUID offerId) {
        return offers.find(offerId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "OFFER_NOT_FOUND"));
    }

    private Participant require(UUID offerId, String side) {
        UUID me = SecurityUtils.getCurrentUserId();
        if (me == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "LOGIN_REQUIRED");
        }
        Offer offer = offers.find(offerId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "OFFER_NOT_FOUND"));
        if (AGENCY.equals(side)) {
            requireAgency(me, offer);
        } else if (APPLICANT.equals(side)) {
            requireApplicant(me, offer);
        } else {
            throw forbidden("CASTING_THREAD_FORBIDDEN");
        }
        return new Participant(me, offer, side);
    }

    private void requireAgency(UUID me, Offer offer) {
        User user = users.findById(me).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "LOGIN_REQUIRED"));
        if (!OrgRoles.agencyOperator(user.getRole()) || !me.equals(offer.agencyUserId())) {
            throw forbidden("CASTING_THREAD_FORBIDDEN");
        }
    }

    private static void requireApplicant(UUID me, Offer offer) {
        if (!me.equals(offer.talentUserId())) {
            throw forbidden("CASTING_THREAD_FORBIDDEN");
        }
    }

    private static ResponseStatusException forbidden(String code) {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, code);
    }

    private static ResponseStatusException conflict(String code) {
        return new ResponseStatusException(HttpStatus.CONFLICT, code);
    }

    private static ResponseStatusException bad(String code) {
        return new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, code);
    }

    private record Participant(UUID userId, Offer offer, String side) {
    }

    private record Guard(boolean contactRestricted) {
    }
}
