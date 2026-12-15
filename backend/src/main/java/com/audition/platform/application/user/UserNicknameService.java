package com.audition.platform.application.user;

import com.audition.platform.domain.user.NicknamePolicy;
import com.audition.platform.domain.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.UUID;

@Service
public class UserNicknameService {

    /** 가입 화면에서 닉네임을 받지 않을 때 쓰는 기본 접두어. 이메일 앞부분은 공개 닉네임에 쓰지 않는다(개인정보). */
    static final String DEFAULT_SEED = "member";
    /** 무작위 접미사 길이. 소문자+숫자 8자리 = 36^8(약 2.8조) 가지라 같은 접두어를 모두가 써도 고갈되지 않는다. */
    static final int SUFFIX_LEN = 8;
    private static final String SUFFIX_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    /** 접두어 + "_" + 접미사가 정책 최대 길이를 넘지 않도록 접두어 길이를 제한한다. */
    static final int SEED_MAX = NicknamePolicy.MAX_NEW_LEN - 1 - SUFFIX_LEN;
    private static final int MAX_ATTEMPTS = 10;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;

    public UserNicknameService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * trim → 형식 검증 → 대소문자 무시 중복 검사 후 정규화된 닉네임 반환.
     *
     * @param excludeUserId 변경 시 자기 자신 제외(신규 가입은 null)
     */
    public String prepareNicknameOrThrow(String raw, UUID excludeUserId) {
        String n = NicknamePolicy.normalizeInput(raw);
        if (n.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "닉네임이 필요합니다.");
        }
        try {
            NicknamePolicy.validateOrThrow(n);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, e.getMessage());
        }
        boolean taken = excludeUserId == null
                ? userRepository.existsByNicknameIgnoreCase(n)
                : userRepository.existsByNicknameIgnoreCaseAndIdNot(n, excludeUserId);
        if (taken) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다.");
        }
        return n;
    }

    /**
     * 가입 시 닉네임 입력이 없으면 서버가 정책에 맞는 고유 닉네임을 만든다.
     * 로그인 아이디는 이메일 하나이고, 닉네임은 화면용이라 나중에 프로필에서 바꿀 수 있다.
     *
     * @param seed 기획사는 회사명, 그 외는 null. 허용 문자만 남기고, 쓸 수 없으면 {@value #DEFAULT_SEED}.
     */
    public String generateSignupNickname(String seed) {
        String base = sanitizeSeed(seed);
        if (!userRepository.existsByNicknameIgnoreCase(base)) {
            return base;
        }
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            String candidate = base + "_" + randomSuffix();
            if (!userRepository.existsByNicknameIgnoreCase(candidate)) {
                return candidate;
            }
        }
        throw new ResponseStatusException(HttpStatus.CONFLICT, "닉네임을 만들 수 없습니다. 잠시 후 다시 시도해 주세요.");
    }

    private static String randomSuffix() {
        StringBuilder sb = new StringBuilder(SUFFIX_LEN);
        for (int i = 0; i < SUFFIX_LEN; i++) {
            sb.append(SUFFIX_ALPHABET.charAt(RANDOM.nextInt(SUFFIX_ALPHABET.length())));
        }
        return sb.toString();
    }

    static String sanitizeSeed(String seed) {
        String cleaned = seed == null ? "" : seed.trim().replaceAll("[^a-zA-Z0-9가-힣._]", "");
        if (cleaned.length() > SEED_MAX) {
            cleaned = cleaned.substring(0, SEED_MAX);
        }
        try {
            NicknamePolicy.validateOrThrow(cleaned);
        } catch (IllegalArgumentException e) {
            return DEFAULT_SEED;
        }
        return cleaned;
    }

    /**
     * 닉네임 변경의 단일 경로(프로필 API·채널 API 공용): 검증·중복 검사 후 users.nickname 과 channels.name 을 함께 바꾼다.
     * 비어 있으면 변경하지 않는다.
     */
    @org.springframework.transaction.annotation.Transactional
    public void applyNicknameChange(com.audition.platform.domain.user.User user, String raw,
                                    com.audition.platform.domain.channel.ChannelRepository channelRepository) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        String next = prepareNicknameOrThrow(raw, user.getId());
        user.setNickname(next);
        channelRepository.findByOwnerId(user.getId()).ifPresent(ch -> {
            ch.setName(next);
            ch.setUpdatedAt(java.time.Instant.now());
            channelRepository.save(ch);
        });
    }
}
