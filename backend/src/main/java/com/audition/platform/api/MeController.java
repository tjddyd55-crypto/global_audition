package com.audition.platform.api;

import com.audition.platform.api.dto.ApiEnvelope;
import com.audition.platform.api.dto.me.*;
import com.audition.platform.application.me.MeApplicationRoundService;
import com.audition.platform.application.me.MeApplicationService;
import com.audition.platform.application.me.MeDashboardService;
import com.audition.platform.application.me.MeNotificationService;
import com.audition.platform.application.me.MeProfileService;
import com.audition.platform.application.me.MeVaultService;
import com.audition.platform.api.dto.recovery.RecoveryCodeIssueResponse;
import com.audition.platform.application.me.MyChannelService;
import com.audition.platform.application.recovery.AuthRecoveryService;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import com.audition.platform.infra.SecurityUtils;
import com.audition.platform.application.channel.ChannelCareerService;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/me")
public class MeController {

    private final MeProfileService meProfileService;
    private final MeDashboardService meDashboardService;
    private final MeApplicationService meApplicationService;
    private final MyChannelService myChannelService;
    private final MeVaultService meVaultService;
    private final MeApplicationRoundService meApplicationRoundService;
    private final AuthRecoveryService authRecoveryService;
    private final UserRepository userRepository;
    private final MeNotificationService meNotificationService;
    private final ChannelCareerService channelCareerService;
    private final com.audition.platform.application.ApplicationVideoService applicationVideoService;

    public MeController(MeProfileService meProfileService,
                        MeDashboardService meDashboardService,
                        MeApplicationService meApplicationService,
                        MyChannelService myChannelService,
                        MeVaultService meVaultService,
                        MeApplicationRoundService meApplicationRoundService,
                        AuthRecoveryService authRecoveryService,
                        UserRepository userRepository,
                        MeNotificationService meNotificationService,
                        ChannelCareerService channelCareerService,
                        com.audition.platform.application.ApplicationVideoService applicationVideoService) {
        this.channelCareerService = channelCareerService;
        this.applicationVideoService = applicationVideoService;
        this.meProfileService = meProfileService;
        this.meDashboardService = meDashboardService;
        this.meApplicationService = meApplicationService;
        this.myChannelService = myChannelService;
        this.meVaultService = meVaultService;
        this.meApplicationRoundService = meApplicationRoundService;
        this.authRecoveryService = authRecoveryService;
        this.userRepository = userRepository;
        this.meNotificationService = meNotificationService;
    }

    /** 내 정보 관리 SSOT (프로필 + SNS 등) */
    @GetMapping({ "", "/" })
    public ApiEnvelope<MeProfileResponse> getMe() {
        return ApiEnvelope.ok(meProfileService.getProfile());
    }

    @PatchMapping({ "", "/" })
    public ApiEnvelope<MeProfileResponse> patchMe(@Valid @RequestBody PatchMeProfileRequest req) {
        return ApiEnvelope.ok(meProfileService.patchProfile(req));
    }

    @PatchMapping("/password")
    public ApiEnvelope<Boolean> patchPassword(@Valid @RequestBody com.audition.platform.api.dto.me.PatchMePasswordRequest req) {
        meProfileService.changePassword(req);
        return ApiEnvelope.ok(true);
    }

    /** 복구 코드가 없는 기존 계정만 1회 발급. 이미 있으면 재발급하지 않는다. */
    @PostMapping("/recovery-code")
    public ApiEnvelope<RecoveryCodeIssueResponse> issueRecoveryCodeIfMissing() {
        UUID userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "사용자를 찾을 수 없습니다."));
        if (user.getRecoveryCodeHash() != null && !user.getRecoveryCodeHash().isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 복구 코드가 발급되어 있습니다. 분실 시 관리자에게 요청하세요.");
        }
        String code = authRecoveryService.issueNewCode(user);
        return ApiEnvelope.ok(new RecoveryCodeIssueResponse(code, user.getEmail()));
    }

    @GetMapping("/profile")
    public ApiEnvelope<MeProfileResponse> profile() {
        return ApiEnvelope.ok(meProfileService.getProfile());
    }

    @PatchMapping("/profile")
    public ApiEnvelope<MeProfileResponse> patchProfile(@Valid @RequestBody PatchMeProfileRequest req) {
        return ApiEnvelope.ok(meProfileService.patchProfile(req));
    }

    @GetMapping("/dashboard")
    public ApiEnvelope<MeDashboardResponse> dashboard() {
        return ApiEnvelope.ok(meDashboardService.getDashboard());
    }

    @GetMapping("/notifications")
    public ApiEnvelope<List<MeNotificationItemResponse>> notifications() {
        return ApiEnvelope.ok(meNotificationService.listMine());
    }

    @PostMapping("/notifications/{notificationId}/read")
    public ApiEnvelope<MeNotificationItemResponse> markNotificationRead(@PathVariable UUID notificationId) {
        return ApiEnvelope.ok(meNotificationService.markRead(notificationId));
    }

    @GetMapping("/applications")
    public ApiEnvelope<MyApplicationsPageDto> applications() {
        return ApiEnvelope.ok(meApplicationService.listApplications());
    }

    @GetMapping("/applications/{applicationId}")
    public ApiEnvelope<MyApplicationDetailDto> applicationDetail(@PathVariable UUID applicationId) {
        return ApiEnvelope.ok(meApplicationService.getApplication(applicationId));
    }

    @GetMapping("/applications/{applicationId}/rounds/{roundId}/eligibility")
    public ApiEnvelope<MeRoundEligibilityDto> roundEligibility(
            @PathVariable UUID applicationId,
            @PathVariable UUID roundId) {
        return ApiEnvelope.ok(meApplicationRoundService.getEligibility(applicationId, roundId));
    }

    @PostMapping("/applications/{applicationId}/rounds/{roundId}/submit")
    public ApiEnvelope<MeRoundSubmitResponseDto> roundSubmit(
            @PathVariable UUID applicationId,
            @PathVariable UUID roundId,
            @Valid @RequestBody MeRoundSubmitRequest req) {
        return ApiEnvelope.ok(meApplicationRoundService.submit(applicationId, roundId, req));
    }

    @PostMapping("/applications/{applicationId}/videos")
    public ApiEnvelope<ApplicationVideoDto> addApplicationVideo(
            @PathVariable UUID applicationId,
            @Valid @RequestBody CreateMeApplicationVideoRequest req) {
        return ApiEnvelope.ok(meApplicationService.addVideo(applicationId, req));
    }

    @PostMapping("/applications/{applicationId}/videos/recheck")
    public ApiEnvelope<java.util.List<com.audition.platform.api.dto.ApplicationVideoResponse>> recheckApplicationVideos(
            @PathVariable UUID applicationId) {
        return ApiEnvelope.ok(applicationVideoService.recheck(applicationId));
    }

    @DeleteMapping("/applications/{applicationId}/videos/{videoId}")
    public ApiEnvelope<Boolean> deleteApplicationVideo(
            @PathVariable UUID applicationId,
            @PathVariable UUID videoId) {
        return ApiEnvelope.ok(meApplicationService.deleteVideo(applicationId, videoId));
    }

    @GetMapping("/channel")
    public ApiEnvelope<MyChannelResponse> channel() {
        return ApiEnvelope.ok(myChannelService.getChannel());
    }

    @PatchMapping("/channel")
    public ApiEnvelope<MyChannelResponse> patchChannel(@Valid @RequestBody PatchMyChannelRequest req) {
        return ApiEnvelope.ok(myChannelService.patchChannel(req));
    }

    @GetMapping("/channel/videos")
    public ApiEnvelope<MyChannelVideosPageDto> channelVideos() {
        return ApiEnvelope.ok(myChannelService.listVideos());
    }

    @PostMapping("/channel/videos")
    public ApiEnvelope<MyChannelVideoDto> createChannelVideo(@Valid @RequestBody CreateMyChannelVideoRequest req) {
        return ApiEnvelope.ok(myChannelService.createVideo(req));
    }

    @PatchMapping("/channel/videos/{videoId}")
    public ApiEnvelope<MyChannelVideoDto> patchChannelVideo(
            @PathVariable UUID videoId,
            @Valid @RequestBody PatchMyChannelVideoRequest req) {
        return ApiEnvelope.ok(myChannelService.patchVideo(videoId, req));
    }

    @DeleteMapping("/channel/videos/{videoId}")
    public ApiEnvelope<Boolean> deleteChannelVideo(@PathVariable UUID videoId) {
        myChannelService.deleteVideo(videoId);
        return ApiEnvelope.ok(true);
    }

    @PostMapping("/channel/videos/{videoId}/check")
    public ApiEnvelope<MyChannelVideoDto> recheckVideo(@PathVariable UUID videoId) {
        return ApiEnvelope.ok(myChannelService.recheckVideo(videoId));
    }

    @GetMapping("/channel/careers")
    public ApiEnvelope<java.util.List<ChannelCareerService.CareerView>> myCareers() {
        return ApiEnvelope.ok(channelCareerService.mine());
    }

    @PostMapping("/channel/careers")
    public ApiEnvelope<ChannelCareerService.CareerView> createCareer(@RequestBody ChannelCareerService.CareerInput body) {
        return ApiEnvelope.ok(channelCareerService.create(body));
    }

    @PatchMapping("/channel/careers/{careerId}")
    public ApiEnvelope<ChannelCareerService.CareerView> updateCareer(@PathVariable UUID careerId,
                                                                    @RequestBody ChannelCareerService.CareerInput body) {
        return ApiEnvelope.ok(channelCareerService.update(careerId, body));
    }

    @DeleteMapping("/channel/careers/{careerId}")
    public ApiEnvelope<Void> deleteCareer(@PathVariable UUID careerId) {
        channelCareerService.delete(careerId);
        return ApiEnvelope.ok(null);
    }

    @GetMapping("/vault")
    public ApiEnvelope<VaultItemsPageDto> vaultList() {
        return ApiEnvelope.ok(meVaultService.list());
    }

    @GetMapping("/vault/{vaultItemId}")
    public ApiEnvelope<VaultItemDetailDto> vaultDetail(@PathVariable UUID vaultItemId) {
        return ApiEnvelope.ok(meVaultService.getDetail(vaultItemId));
    }

    @PostMapping(value = "/vault", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiEnvelope<VaultItemDetailDto> vaultCreateMultipart(
            @RequestParam("title") String title,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam("assetType") String assetType,
            @RequestParam(value = "declaredCreationType", required = false) String declaredCreationType,
            @RequestParam("accessControl") String accessControl,
            @RequestPart(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "textContent", required = false) String textContent) {
        return ApiEnvelope.ok(meVaultService.createMultipart(
                title, description, assetType, declaredCreationType, accessControl, file, textContent));
    }

    @PatchMapping("/vault/{vaultItemId}")
    public ApiEnvelope<VaultItemDetailDto> vaultPatch(
            @PathVariable UUID vaultItemId,
            @Valid @RequestBody PatchVaultItemRequest req) {
        return ApiEnvelope.ok(meVaultService.patch(vaultItemId, req));
    }

    @DeleteMapping("/vault/{vaultItemId}")
    public ApiEnvelope<Boolean> vaultDelete(@PathVariable UUID vaultItemId) {
        meVaultService.delete(vaultItemId);
        return ApiEnvelope.ok(true);
    }
}
