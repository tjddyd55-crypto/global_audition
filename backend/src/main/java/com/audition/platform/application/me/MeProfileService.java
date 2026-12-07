package com.audition.platform.application.me;

import com.audition.platform.application.consent.ProfileCodes;
import com.audition.platform.application.points.PointRewards;
import com.audition.platform.api.dto.me.MeProfileResponse;
import com.audition.platform.api.dto.me.MeUserSnsLinkDto;
import com.audition.platform.api.dto.me.PatchMePasswordRequest;
import com.audition.platform.api.dto.me.PatchMeProfileRequest;
import com.audition.platform.application.user.ApplicantSignupProfileService;
import com.audition.platform.application.user.UserNicknameService;
import com.audition.platform.application.user.UserSnsLinkReplacementService;
import com.audition.platform.domain.channel.Channel;
import com.audition.platform.domain.channel.ChannelRepository;
import com.audition.platform.domain.channel.ChannelVideoRepository;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import com.audition.platform.domain.user.UserSnsLink;
import com.audition.platform.domain.user.UserSnsLinkRepository;
import com.audition.platform.infra.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class MeProfileService {
    private final PointRewards pointRewards;

    private final UserRepository userRepository;
    private final UserNicknameService userNicknameService;
    private final UserSnsLinkRepository userSnsLinkRepository;
    private final UserSnsLinkReplacementService userSnsLinkReplacementService;
    private final PasswordEncoder passwordEncoder;
    private final ChannelVideoRepository channelVideoRepository;
    private final ChannelRepository channelRepository;
    private final ApplicantSignupProfileService applicantSignupProfileService;

    @org.springframework.beans.factory.annotation.Autowired
    private com.audition.platform.application.consent.GuardianService guardianService;

    public MeProfileService(
            UserRepository userRepository,
            UserNicknameService userNicknameService,
            UserSnsLinkRepository userSnsLinkRepository,
            UserSnsLinkReplacementService userSnsLinkReplacementService,
            PasswordEncoder passwordEncoder,
            ChannelVideoRepository channelVideoRepository,
            ChannelRepository channelRepository,
            ApplicantSignupProfileService applicantSignupProfileService,
            PointRewards pointRewards) {
        this.pointRewards = pointRewards;
        this.userRepository = userRepository;
        this.userNicknameService = userNicknameService;
        this.userSnsLinkRepository = userSnsLinkRepository;
        this.userSnsLinkReplacementService = userSnsLinkReplacementService;
        this.passwordEncoder = passwordEncoder;
        this.channelVideoRepository = channelVideoRepository;
        this.channelRepository = channelRepository;
        this.applicantSignupProfileService = applicantSignupProfileService;
    }

    private UUID requireUserId() {
        UUID id = SecurityUtils.getCurrentUserId();
        if (id == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.");
        }
        return id;
    }

    public MeProfileResponse getProfile() {
        UUID userId = requireUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "사용자를 찾을 수 없습니다."));
        return toResponse(user);
    }

    @Transactional
    public MeProfileResponse patchProfile(PatchMeProfileRequest req) {
        UUID userId = requireUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "사용자를 찾을 수 없습니다."));
        if (req.getNickname() != null && !req.getNickname().isBlank()) {
            String next = userNicknameService.prepareNicknameOrThrow(req.getNickname(), userId);
            user.setNickname(next);
            channelRepository.findByOwnerId(userId).ifPresent(ch -> {
                ch.setName(next);
                ch.setUpdatedAt(Instant.now());
                channelRepository.save(ch);
            });
        }
        if (req.getName() != null) {
            user.setName(req.getName().trim().isEmpty() ? null : req.getName().trim());
        }
        if (req.getProfileImageUrl() != null) {
            String p = req.getProfileImageUrl().trim().isEmpty() ? null : req.getProfileImageUrl().trim();
            user.setProfileImageUrl(p);
            channelRepository.findByOwnerId(userId).ifPresent(ch -> {
                ch.setProfileImageUrl(p);
                ch.setUpdatedAt(Instant.now());
                channelRepository.save(ch);
            });
        }
        if (req.getShortBio() != null) {
            UserChannelProfilePatchSupport.applyShortBio(user, req.getShortBio());
        }
        if (req.getBio() != null) {
            UserChannelProfilePatchSupport.applyChannelLongBio(user, req.getBio());
        }
        if (req.getBirthDate() != null) {
            // 생년월일은 한 번 저장하면 회원이 바꿀 수 없다(관리자 정정만). 기존 회원 중 생년월일이 없는 경우만 처음 입력 허용.
            String raw = req.getBirthDate().trim();
            LocalDate next;
            try {
                next = raw.isEmpty() ? null : LocalDate.parse(raw);
            } catch (DateTimeParseException e) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "생년월일 형식이 올바르지 않습니다.");
            }
            if (user.getBirthDate() != null) {
                if (!user.getBirthDate().equals(next)) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "BIRTH_DATE_LOCKED");
                }
            } else if (next != null) {
                if (next.isAfter(LocalDate.now()) || next.isBefore(LocalDate.now().minusYears(120))) {
                    throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "생년월일 형식이 올바르지 않습니다.");
                }
                user.setBirthDate(next);
            }
        }
        if (req.resolveNationalityInput() != null) {
            UserChannelProfilePatchSupport.applyNationality(user, req.resolveNationalityInput());
        }
        applicantSignupProfileService.updateResidence(user, req.getCountryCode(), req.getTimezone());
        if (req.getIntroText() != null) {
            user.setIntroText(req.getIntroText().trim().isEmpty() ? null : req.getIntroText().trim());
        }

        UserChannelProfilePatchSupport.applyCategories(user, req.getCategories());
        UserChannelProfilePatchSupport.applyFeaturedVideo(user, userId, channelVideoRepository, req.getFeaturedVideoId());

        if (req.getSnsLinks() != null) {
            userSnsLinkReplacementService.replaceAll(userId, req.getSnsLinks());
        }
        if (req.getCareerText() != null) {
            String career = req.getCareerText().trim();
            if (career.length() > 4000) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "경력은 4000자 이하여야 합니다.");
            }
            user.setCareerText(career.isEmpty() ? null : career);
        }
        if (req.getGender() != null) {
            user.setGender("APPLICANT".equals(user.getRole())
                    ? ProfileCodes.signupGender(req.getGender())
                    : emptyToNull(ProfileCodes.gender(req.getGender())));
        }
        if (req.getActivityFields() != null) {
            try {
                user.setActivityFields(ProfileActivityFields.normalize(req.getActivityFields()));
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "활동 분야는 8개, 각 40자까지입니다.");
            }
        }

        user.setUpdatedAt(Instant.now());
        // The points wallet snapshots the committed-to-this-transaction country through JDBC.
        User saved = userRepository.saveAndFlush(user);
        pointRewards.recordProfile(saved);
        if (guardianService != null) {
            // 국적·거주국(적용 국가)이나 생년월일이 바뀌면 연령 정책을 다시 판정한다.
            guardianService.reconcile(userId);
        }
        return toResponse(saved);
    }

    @Transactional
    public void changePassword(PatchMePasswordRequest req) {
        UUID userId = requireUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "사용자를 찾을 수 없습니다."));
        if (!passwordEncoder.matches(req.getCurrentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "현재 비밀번호가 일치하지 않습니다.");
        }
        if (req.getCurrentPassword().equals(req.getNewPassword())) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "새 비밀번호는 현재 비밀번호와 달라야 합니다.");
        }
        user.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        user.setUpdatedAt(Instant.now());
        userRepository.save(user);
    }

    private MeProfileResponse toResponse(User user) {
        MeProfileResponse r = new MeProfileResponse();
        r.setId(user.getId().toString());
        r.setEmail(user.getEmail());
        r.setUsername(user.getUsername());
        r.setNickname(user.getNickname());
        r.setName(user.getName());
        r.setDisplayName(user.getPublicDisplayLabel());
        r.setRole(MeApiMapping.userRoleToApi(user.getRole()));
        r.setProfileImageUrl(user.getProfileImageUrl());
        r.setShortBio(user.getShortBio());
        r.setBio(user.getBio());
        r.setBirthDate(user.getBirthDate() != null ? user.getBirthDate().toString() : null);
        r.setNationality(user.getNationality());
        r.setIntroText(user.getIntroText());
        String[] cats = user.getChannelCategories();
        r.setCategories(cats != null && cats.length > 0 ? Arrays.asList(cats) : List.of());
        r.setFeaturedVideoId(user.getFeaturedVideoId() != null ? user.getFeaturedVideoId().toString() : null);
        r.setCareerText(trimToNull(user.getCareerText()));
        String[] activity = user.getActivityFields();
        r.setActivityFields(activity != null && activity.length > 0 ? Arrays.asList(activity) : List.of());
        r.setGender(user.getGender());
        List<UserSnsLink> links = userSnsLinkRepository.findByUserIdOrderByCreatedAtAsc(user.getId());
        r.setSnsLinks(links.stream().map(l -> {
            MeUserSnsLinkDto d = new MeUserSnsLinkDto();
            d.setPlatform(l.getPlatform());
            d.setUrl(l.getUrl());
            return d;
        }).collect(Collectors.toList()));
        r.setCountryCode(user.getCountryCode());
        r.setTimezone(user.getTimezone());
        return r;
    }

    private static String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static String emptyToNull(String v) {
        return v == null || v.isEmpty() ? null : v;
    }
}
