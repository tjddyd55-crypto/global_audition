package com.audition.platform.application.me;

import com.audition.platform.api.dto.AuditionRoundSummaryDto;
import com.audition.platform.api.dto.me.*;
import com.audition.platform.application.audition.cancel.ApplicationRefundViewService;
import com.audition.platform.application.i18n.AuditionLocalizationService;
import com.audition.platform.application.media.ApplicationVideoValidation;
import com.audition.platform.application.media.VideoLinkValidation;
import com.audition.platform.application.i18n.ContentLocaleResolver;
import com.audition.platform.application.round.AuditionProcessModes;
import com.audition.platform.application.round.AuditionRoundService;
import com.audition.platform.domain.audition.Application;
import com.audition.platform.domain.audition.ApplicationRepository;
import com.audition.platform.domain.audition.ApplicationSnsLink;
import com.audition.platform.domain.audition.ApplicationSnsLinkRepository;
import com.audition.platform.domain.audition.ApplicationVideo;
import com.audition.platform.domain.audition.ApplicationVideoRepository;
import com.audition.platform.domain.audition.Audition;
import com.audition.platform.domain.audition.AuditionRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MeApplicationService {

    private final ApplicationRepository applicationRepository;
    private final ApplicationVideoRepository applicationVideoRepository;
    private final ApplicationSnsLinkRepository applicationSnsLinkRepository;
    private final AuditionRepository auditionRepository;
    private final AuditionRoundService auditionRoundService;
    private final AuditionLocalizationService auditionLocalizationService;
    private final ContentLocaleResolver contentLocaleResolver;
    private final VideoLinkValidation videoLinks;
    private final ApplicationRefundViewService refundViews;
    private final ApplicationVideoValidation videoValidation;

    public MeApplicationService(
            ApplicationRepository applicationRepository,
            ApplicationVideoRepository applicationVideoRepository,
            ApplicationSnsLinkRepository applicationSnsLinkRepository,
            AuditionRepository auditionRepository,
            AuditionRoundService auditionRoundService,
            AuditionLocalizationService auditionLocalizationService,
            ContentLocaleResolver contentLocaleResolver,
            VideoLinkValidation videoLinks,
            ApplicationRefundViewService refundViews,
            ApplicationVideoValidation videoValidation) {
        this.applicationRepository = applicationRepository;
        this.applicationVideoRepository = applicationVideoRepository;
        this.applicationSnsLinkRepository = applicationSnsLinkRepository;
        this.auditionRepository = auditionRepository;
        this.auditionRoundService = auditionRoundService;
        this.auditionLocalizationService = auditionLocalizationService;
        this.contentLocaleResolver = contentLocaleResolver;
        this.videoLinks = videoLinks;
        this.refundViews = refundViews;
        this.videoValidation = videoValidation;
    }

    private com.audition.platform.domain.user.UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setUserRepository(com.audition.platform.domain.user.UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** 요청 로케일 → 없으면 회원 언어(languages[0] · 프로필 원문 언어) → 기본값. */
    String viewerLocale(UUID userId) {
        String explicit = contentLocaleResolver.resolveExplicit();
        if (explicit != null) {
            return explicit;
        }
        if (userRepository != null) {
            String fromUser = userRepository.findById(userId).map(u -> {
                for (String l : u.getLanguages()) {
                    if (com.audition.platform.application.i18n.ContentLocales.isSupported(l)) {
                        return com.audition.platform.application.i18n.ContentLocales.normalize(l);
                    }
                }
                String src = u.getTextSourceLocale();
                return com.audition.platform.application.i18n.ContentLocales.isSupported(src)
                        ? com.audition.platform.application.i18n.ContentLocales.normalize(src) : null;
            }).orElse(null);
            if (fromUser != null) {
                return fromUser;
            }
        }
        return contentLocaleResolver.resolve();
    }

    private UUID requireApplicant() {
        UUID userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        if (!SecurityUtils.hasRole("APPLICANT") && !SecurityUtils.hasRole("ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "지원자만 이용할 수 있습니다.");
        }
        return userId;
    }

    private String auditionTitle(UUID auditionId, String requestedLocale) {
        Audition audition = auditionRepository.findById(auditionId).orElse(null);
        if (audition == null) {
            return "";
        }
        return auditionLocalizationService.titleForViewer(audition, requestedLocale);
    }

    private Application requireOwnedApplication(UUID applicationId, UUID applicantId) {
        Application app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "해당 지원서를 찾을 수 없습니다."));
        if (!app.getApplicantId().equals(applicantId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "해당 지원서를 찾을 수 없습니다.");
        }
        return app;
    }

    private void assertCanEditVideos(Application app) {
        String s = app.getStatus();
        if ("ACCEPTED".equals(s) || "REJECTED".equals(s) || "WITHDRAWN".equals(s)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검토 완료된 지원서는 영상을 수정할 수 없습니다.");
        }
    }

    public MyApplicationsPageDto listApplications() {
        UUID userId = requireApplicant();
        String requestedLocale = viewerLocale(userId);
        List<Application> all = applicationRepository.findByApplicantIdOrderByCreatedAtDesc(userId);
        List<MyApplicationListItemDto> items = all.stream().map(app -> {
            MyApplicationListItemDto dto = new MyApplicationListItemDto();
            dto.setApplicationId(app.getId().toString());
            dto.setAuditionId(app.getAuditionId().toString());
            dto.setAuditionTitle(auditionTitle(app.getAuditionId(), requestedLocale));
            dto.setAppliedAt(app.getCreatedAt());
            dto.setStatus(MeApiMapping.applicationStatusToApi(app.getStatus()));
            refundViews.enrichMe(app.getId(), app.getAuditionId(), dto);
            return dto;
        }).collect(Collectors.toList());
        MyApplicationsPageDto page = new MyApplicationsPageDto();
        page.setItems(items);
        page.setTotal(items.size());
        return page;
    }

    public MyApplicationDetailDto getApplication(UUID applicationId) {
        UUID userId = requireApplicant();
        Application app = requireOwnedApplication(applicationId, userId);
        return toDetail(app);
    }

    private MyApplicationDetailDto toDetail(Application app) {
        Audition audition = auditionRepository.findById(app.getAuditionId()).orElse(null);
        MyApplicationDetailDto dto = new MyApplicationDetailDto();
        dto.setApplicationId(app.getId().toString());
        dto.setAuditionId(app.getAuditionId().toString());
        dto.setAuditionTitle(audition != null ? audition.getTitle() : "");
        dto.setAppliedAt(app.getCreatedAt());
        dto.setStatus(MeApiMapping.applicationStatusToApi(app.getStatus()));
        dto.setCurrentRoundNumber(app.getCurrentRoundNumber());
        if (audition != null) {
            dto.setProcessMode(audition.getProcessMode() != null ? audition.getProcessMode() : "SINGLE");
            if (AuditionProcessModes.isMultiRound(audition.getProcessMode())) {
                dto.setRoundSummaries(auditionRoundService.listRounds(app.getAuditionId()).stream()
                        .map(x -> new AuditionRoundSummaryDto(x.getId().toString(), x.getRoundNumber()))
                        .collect(Collectors.toList()));
            }
        }
        dto.setName(app.getApplicantName());
        if (app.getBirthDate() != null) {
            dto.setBirthDate(app.getBirthDate().toString());
        }
        dto.setAge(app.getAge());
        dto.setNationality(app.getNationality());
        dto.setIntroText(app.getIntroText());

        List<ApplicationVideo> videos = applicationVideoRepository.findByApplicationIdOrderByCreatedAtDesc(app.getId());
        dto.setVideos(videos.stream().map(this::toVideoDto).collect(Collectors.toList()));
        if (!videos.isEmpty()) {
            dto.setVideoUrl(videos.get(0).getVideoUrl());
        } else if (app.getVideoUrl() != null && !app.getVideoUrl().isBlank()) {
            dto.setVideoUrl(app.getVideoUrl().trim());
        }

        List<ApplicationSnsLink> snsLinks = applicationSnsLinkRepository.findByApplicationIdOrderByCreatedAtAsc(app.getId());
        dto.setSnsLinks(snsLinks.stream().map(link -> {
            MeSnsLinkDto row = new MeSnsLinkDto();
            row.setPlatform(link.getPlatform());
            row.setUrl(link.getUrl());
            return row;
        }).collect(Collectors.toList()));
        refundViews.enrichMe(app.getId(), app.getAuditionId(), dto);
        return dto;
    }

    private ApplicationVideoDto toVideoDto(ApplicationVideo v) {
        ApplicationVideoDto dto = new ApplicationVideoDto();
        dto.setVideoId(v.getId().toString());
        dto.setTitle(v.getTitle() != null ? v.getTitle() : "Audition Video");
        dto.setVideoUrl(v.getVideoUrl());
        dto.setThumbnailUrl(v.getThumbnailUrl());
        dto.setValidationStatus(v.getValidationStatus());
        dto.setValidationReason(v.getValidationReason());
        dto.setProvider(v.getProvider());
        return dto;
    }

    @Transactional
    public ApplicationVideoDto addVideo(UUID applicationId, CreateMeApplicationVideoRequest req) {
        UUID userId = requireApplicant();
        Application app = requireOwnedApplication(applicationId, userId);
        assertCanEditVideos(app);
        ApplicationVideo video = new ApplicationVideo();
        video.setApplicationId(applicationId);
        String canonical = videoLinks.audition(req.getVideoUrl());
        video.setVideoUrl(canonical);
        String title = req.getTitle();
        video.setTitle(title != null && !title.isBlank() ? title.trim() : "Audition Video");
        videoValidation.persist(video, canonical);
        video = applicationVideoRepository.save(video);
        return toVideoDto(video);
    }

    @Transactional
    public boolean deleteVideo(UUID applicationId, UUID videoId) {
        UUID userId = requireApplicant();
        Application app = requireOwnedApplication(applicationId, userId);
        assertCanEditVideos(app);
        ApplicationVideo video = applicationVideoRepository.findByIdAndApplicationId(videoId, applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "영상을 찾을 수 없습니다."));
        applicationVideoRepository.delete(video);
        return true;
    }
}
