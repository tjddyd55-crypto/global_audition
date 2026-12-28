package com.audition.platform.application.applications;

import com.audition.platform.api.dto.AgencyApplicantsListDto;
import com.audition.platform.api.dto.ApplicationAgencyDetailDto;
import com.audition.platform.api.dto.ApplicationResponse;
import com.audition.platform.api.dto.ManageApplicationsPageDataDto;
import com.audition.platform.application.ApplicationService;
import com.audition.platform.application.audition.ApplicantCardMetricsLoader;
import com.audition.platform.application.me.MeApiMapping;
import com.audition.platform.application.round.AuditionManageAccess;
import com.audition.platform.domain.audition.Application;
import com.audition.platform.domain.audition.ApplicationRepository;
import com.audition.platform.domain.audition.ApplicationVideo;
import com.audition.platform.domain.audition.ApplicationVideoRepository;
import com.audition.platform.domain.audition.ApplicationRoundSubmissionRepository;
import com.audition.platform.domain.audition.ApplicationSnsLink;
import com.audition.platform.domain.audition.ApplicationSnsLinkRepository;
import com.audition.platform.domain.audition.Audition;
import com.audition.platform.domain.audition.AuditionRepository;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 기획사/관리자 관점의 지원자 관리 유스케이스 경계.
 *
 * <p>지원자 단순 목록, 상세 조회, 관리 보드 조회는 이 서비스 경계가 담당한다.
 * 레거시 상태 변경 경로는 아직 기존 {@link ApplicationService} 에 위임한다.</p>
 */
@Service
public class AgencyApplicationManageService {

    private final ApplicationEntryNumbers entryNumbers;
    private final ApplicationRoundSubmissionRepository roundSubmissions;
    private final ApplicationService applicationService;
    private final AgencyApplicantsListQueryService agencyApplicantsListQueryService;
    private final ManageApplicationsQueryService manageApplicationsQueryService;
    private final ApplicationRepository applicationRepository;
    private final AuditionRepository auditionRepository;
    private final UserRepository userRepository;
    private final ApplicantCardMetricsLoader metricsLoader;
    private final ApplicationSnsLinkRepository applicationSnsLinkRepository;
    private final AuditionManageAccess auditionManageAccess;
    private final ApplicationVideoRepository applicationVideoRepository;

    public AgencyApplicationManageService(
            ApplicationService applicationService,
            AgencyApplicantsListQueryService agencyApplicantsListQueryService,
            ManageApplicationsQueryService manageApplicationsQueryService,
            ApplicationRepository applicationRepository,
            AuditionRepository auditionRepository,
            UserRepository userRepository,
            ApplicantCardMetricsLoader metricsLoader,
            ApplicationSnsLinkRepository applicationSnsLinkRepository,
            AuditionManageAccess auditionManageAccess,
            ApplicationEntryNumbers entryNumbers, ApplicationRoundSubmissionRepository roundSubmissions,
            ApplicationVideoRepository applicationVideoRepository) {
        this.roundSubmissions = roundSubmissions;
        this.entryNumbers = entryNumbers;
        this.applicationService = applicationService;
        this.agencyApplicantsListQueryService = agencyApplicantsListQueryService;
        this.manageApplicationsQueryService = manageApplicationsQueryService;
        this.applicationRepository = applicationRepository;
        this.auditionRepository = auditionRepository;
        this.userRepository = userRepository;
        this.metricsLoader = metricsLoader;
        this.applicationSnsLinkRepository = applicationSnsLinkRepository;
        this.auditionManageAccess = auditionManageAccess;
        this.applicationVideoRepository = applicationVideoRepository;
    }

    public AgencyApplicantsListDto listAgencyApplicants(UUID auditionId) {
        return agencyApplicantsListQueryService.listAgencyApplicants(auditionId);
    }

    public ManageApplicationsPageDataDto listManageApplications(
            UUID auditionId,
            String category,
            Integer minAge,
            Integer maxAge,
            String nationality,
            Boolean hasSns,
            String boardStatus,
            Integer round, Integer applicantNumber) {
        return manageApplicationsQueryService.listManageApplications(
                auditionId, category, minAge, maxAge, nationality, hasSns, boardStatus, round, applicantNumber);
    }

    public ManageApplicationsPageDataDto listManageApplications(UUID auditionId, String category, Integer minAge, Integer maxAge, String nationality, Boolean hasSns, String boardStatus, Integer round, Integer applicantNumber, boolean savedOnly, String name, String sort, int page, int size) {
        return manageApplicationsQueryService.listManageApplications(auditionId, category, minAge, maxAge, nationality, hasSns, boardStatus, round, applicantNumber, savedOnly, name, sort, page, size);
    }

    public ApplicationAgencyDetailDto getApplicationAgencyDetail(UUID id) {
        return getApplicationAgencyDetail(id, null);
    }

    public ApplicationAgencyDetailDto getApplicationAgencyDetail(UUID id, Integer reviewRound) {
        UUID currentUserId = SecurityUtils.getCurrentUserId();
        if (currentUserId == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        Application app = applicationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "지원서를 찾을 수 없습니다."));
        Audition audition = auditionRepository.findById(app.getAuditionId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "오디션을 찾을 수 없습니다."));
        auditionManageAccess.assertCanRead(audition);

        User applicant = userRepository.findById(app.getApplicantId()).orElse(null);
        var metrics = metricsLoader.resolve(app);
        String displayName = applicant != null ? applicant.getPublicDisplayLabel() : "";
        if (StringUtils.hasText(app.getApplicantName())) {
            displayName = app.getApplicantName();
        }

        ApplicationAgencyDetailDto dto = new ApplicationAgencyDetailDto();
        dto.setNumberHistory(entryNumbers.history(app.getId()));
        dto.setId(app.getId().toString());
        dto.setAuditionId(app.getAuditionId().toString());
        dto.setName(displayName);
        if (app.getBirthDate() != null) {
            dto.setBirthDate(app.getBirthDate().toString());
        }
        dto.setAge(app.getAge());
        dto.setNationality(app.getNationality());
        dto.setVideoUrl(metrics.videoUrl());
        dto.setThumbnailUrl(metrics.thumbnailUrl());
        applicationVideoRepository.findFirstByApplicationIdOrderByCreatedAtDesc(app.getId()).ifPresent(video -> {
            dto.setVideoValidationStatus(video.getValidationStatus());
            dto.setVideoValidationReason(video.getValidationReason());
            dto.setVideoProvider(video.getProvider());
            if (video.getThumbnailUrl() != null && !video.getThumbnailUrl().isBlank()) {
                dto.setThumbnailUrl(video.getThumbnailUrl());
            }
        });
        if (reviewRound != null && reviewRound > 0 && "MULTI_ROUND".equals(audition.getProcessMode())) {
            roundSubmissions.findByApplicationIdOrderByRoundNumberAsc(id).stream()
                    .filter(submission -> submission.getRoundNumber() == reviewRound)
                    .findFirst()
                    .ifPresent(submission -> {
                        dto.setReviewRoundId(submission.getRoundId().toString());
                        if (StringUtils.hasText(submission.getVideoUrl()) || reviewRound > 1) {
                            dto.setVideoUrl(submission.getVideoUrl());
                            dto.setThumbnailUrl(null);
                        }
                    });
        }
        dto.setIntroText(app.getIntroText());
        dto.setStatus(MeApiMapping.agencyBoardStatusToApi(app.getStatus()));
        dto.setRound(app.getCurrentRoundNumber());
        dto.setCreatedAt(app.getCreatedAt() != null ? app.getCreatedAt().toString() : null);

        List<ApplicationSnsLink> links = applicationSnsLinkRepository.findByApplicationIdOrderByCreatedAtAsc(id);
        List<ApplicationAgencyDetailDto.SnsLinkRow> rows = new ArrayList<>();
        for (ApplicationSnsLink link : links) {
            ApplicationAgencyDetailDto.SnsLinkRow row = new ApplicationAgencyDetailDto.SnsLinkRow();
            row.setPlatform(link.getPlatform());
            row.setUrl(link.getUrl());
            rows.add(row);
        }
        dto.setSnsLinks(rows);
        return dto;
    }

    public ApplicationResponse decide(UUID id, String status) {
        return applicationService.decide(id, status);
    }

    public ApplicationResponse markReviewed(UUID id) {
        return applicationService.markReviewed(id);
    }
}
