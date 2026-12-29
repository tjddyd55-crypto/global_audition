package com.audition.platform.api;

import com.audition.platform.application.casting.CastingRules;
import com.audition.platform.application.casting.CastingService;
import com.audition.platform.application.casting.CastingThreadRules;
import com.audition.platform.application.casting.CastingThreadService;
import com.audition.platform.application.casting.CastingThreadViews;
import com.audition.platform.application.casting.CastingViews;
import com.audition.platform.application.casting.TalentSearchService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 승인 기획사 전용: 인재 검색, 저장 인재, 캐스팅 제안. 권한은 서비스에서 매번 확인한다. 대량 발송 API 없음. */
@RestController
@RequestMapping("/api/agency")
public class AgencyCastingController {

    private final TalentSearchService talents;
    private final CastingService casting;
    private final CastingThreadService threads;

    public AgencyCastingController(TalentSearchService talents, CastingService casting, CastingThreadService threads) {
        this.talents = talents;
        this.casting = casting;
        this.threads = threads;
    }

    @GetMapping("/talents/search")
    public TalentSearchService.Page search(@RequestParam(required = false) String q,
                                           @RequestParam(required = false) String nationality,
                                           @RequestParam(required = false) String residence,
                                           @RequestParam(required = false) List<String> ageBand,
                                           @RequestParam(required = false) String field,
                                           @RequestParam(required = false) String language,
                                           @RequestParam(required = false) Boolean hasCareer,
                                           @RequestParam(required = false) Integer activeWithinDays,
                                           @RequestParam(required = false) Boolean acceptsOffers,
                                           @RequestParam(required = false) String sort,
                                           @RequestParam(required = false) Integer limit,
                                           @RequestParam(required = false) Integer offset,
                                           @RequestParam(required = false) String gender) {
        return talents.search(new TalentSearchService.Filter(q, nationality, residence, ageBand, field, language,
                hasCareer, activeWithinDays, acceptsOffers, sort, limit, offset, gender));
    }

    public record SaveBody(String group, String memo) {
    }

    @GetMapping("/talents/saved")
    public List<TalentSearchService.SavedView> saved(@RequestParam(required = false) String group) {
        return talents.saved(group);
    }

    @GetMapping("/talents/saved/groups")
    public List<String> groups() {
        return talents.groups();
    }

    @PostMapping("/talents/saved/{talentId}")
    public TalentSearchService.SavedView save(@PathVariable UUID talentId, @RequestBody(required = false) SaveBody body) {
        return talents.save(talentId, body == null ? null : body.group(), body == null ? null : body.memo());
    }

    @PutMapping("/talents/saved/{talentId}")
    public TalentSearchService.SavedView update(@PathVariable UUID talentId, @RequestBody SaveBody body) {
        return talents.update(talentId, body.group(), body.memo());
    }

    @DeleteMapping("/talents/saved/{talentId}")
    public Map<String, Boolean> unsave(@PathVariable UUID talentId) {
        talents.remove(talentId);
        return Map.of("ok", true);
    }

    @GetMapping("/casting-offers/quota")
    public CastingViews.Quota quota() {
        return casting.quota();
    }

    @PostMapping("/casting-offers/preview")
    public CastingViews.Preview preview(@RequestBody CastingRules.OfferInput body) {
        return casting.preview(body);
    }

    @PostMapping("/casting-offers")
    public CastingViews.OfferView send(@RequestBody CastingRules.OfferInput body) {
        return casting.send(body);
    }

    @GetMapping("/casting-offers")
    public List<CastingViews.OfferView> list(@RequestParam(required = false) String status,
                                             @RequestParam(required = false) UUID talentId) {
        return casting.agencyOffers(status, talentId);
    }

    @GetMapping("/casting-offers/{id}")
    public CastingViews.OfferView detail(@PathVariable UUID id) {
        return casting.agencyOffer(id);
    }

    public record NoteBody(String note) {
    }

    @PostMapping("/casting-offers/{id}/withdraw")
    public CastingViews.OfferView withdraw(@PathVariable UUID id, @RequestBody(required = false) NoteBody body) {
        return casting.withdraw(id, body == null ? null : body.note());
    }

    @GetMapping("/casting-offers/{id}/thread")
    public CastingThreadViews.Conversation thread(@PathVariable UUID id) {
        return threads.conversation(id, CastingThreadService.AGENCY);
    }

    public record MessageBody(String body, String materialUrl, String materialLabel) {
    }

    @PostMapping("/casting-offers/{id}/thread/messages")
    public CastingThreadViews.Conversation post(@PathVariable UUID id, @RequestBody MessageBody body) {
        return threads.post(id, CastingThreadService.AGENCY, body.body(), body.materialUrl(), body.materialLabel());
    }

    @PostMapping("/casting-offers/{id}/thread/read")
    public CastingThreadViews.Conversation read(@PathVariable UUID id) {
        return threads.markRead(id, CastingThreadService.AGENCY);
    }

    public record SlotBody(Instant startsAt, Instant endsAt) {
    }

    public record ProposeBody(String mode, String displayTimezone, String meetingUrl, String venueAddress, String notes,
                              List<SlotBody> slots) {
    }

    @PostMapping("/casting-offers/{id}/interviews")
    public CastingThreadViews.Conversation propose(@PathVariable UUID id, @RequestBody ProposeBody body) {
        return threads.propose(id, body.mode(), body.displayTimezone(), body.meetingUrl(), body.venueAddress(),
                body.notes(), slotInputs(body.slots()));
    }

    public record SlotsBody(List<SlotBody> slots) {
    }

    @PostMapping("/casting-offers/{id}/interviews/{scheduleId}/slots")
    public CastingThreadViews.Conversation replace(@PathVariable UUID id, @PathVariable UUID scheduleId,
                                                   @RequestBody SlotsBody body) {
        return threads.replaceSlots(id, scheduleId, slotInputs(body.slots()));
    }

    @PostMapping("/casting-offers/{id}/interviews/{scheduleId}/cancel")
    public CastingThreadViews.Conversation cancel(@PathVariable UUID id, @PathVariable UUID scheduleId) {
        return threads.cancel(id, scheduleId);
    }

    private static List<CastingThreadRules.SlotInput> slotInputs(List<SlotBody> slots) {
        if (slots == null) {
            return List.of();
        }
        return slots.stream()
                .map(slot -> new CastingThreadRules.SlotInput(slot == null ? null : slot.startsAt(), slot == null ? null : slot.endsAt()))
                .toList();
    }
}
