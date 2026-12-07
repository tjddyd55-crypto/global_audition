package com.audition.platform.application.user;

import com.audition.platform.domain.user.NicknamePolicy;
import com.audition.platform.domain.user.UserRepository;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserNicknameServiceSignupTest {

    private final UserRepository repo = mock(UserRepository.class);
    private final UserNicknameService service = new UserNicknameService(repo);

    @Test
    void usesSanitizedCompanyNameWhenFree() {
        when(repo.existsByNicknameIgnoreCase(anyString())).thenReturn(false);
        assertThat(service.generateSignupNickname("올인원솔루션 (주)")).isEqualTo("올인원솔루션주");
    }

    @Test
    void fallsBackToMemberWhenSeedMissingOrReserved() {
        when(repo.existsByNicknameIgnoreCase(anyString())).thenReturn(false);
        assertThat(service.generateSignupNickname(null)).isEqualTo("member");
        assertThat(service.generateSignupNickname("admin")).isEqualTo("member");
        assertThat(service.generateSignupNickname("!")).isEqualTo("member");
    }

    @Test
    void appendsSuffixWhenTakenAndStaysWithinPolicy() {
        when(repo.existsByNicknameIgnoreCase(anyString())).thenReturn(false);
        when(repo.existsByNicknameIgnoreCase(eq("member"))).thenReturn(true);
        String nick = service.generateSignupNickname(null);
        assertThat(nick).matches("member_[a-z0-9]{" + UserNicknameService.SUFFIX_LEN + "}");
        assertThatCode(() -> NicknamePolicy.validateOrThrow(nick)).doesNotThrowAnyException();
    }

    @Test
    void longSeedIsTruncatedSoSuffixFits() {
        when(repo.existsByNicknameIgnoreCase(anyString())).thenReturn(false);
        String seed = "abcdefghijklmnopqrstuvwxyz".substring(0, UserNicknameService.SEED_MAX);
        when(repo.existsByNicknameIgnoreCase(eq(seed))).thenReturn(true);
        String nick = service.generateSignupNickname("abcdefghijklmnopqrstuvwxyz");
        assertThat(nick).startsWith(seed + "_").hasSizeLessThanOrEqualTo(NicknamePolicy.MAX_NEW_LEN);
        assertThatCode(() -> NicknamePolicy.validateOrThrow(nick)).doesNotThrowAnyException();
    }

    @Test
    void manyTakenNamesStillYieldAUniqueNickname() {
        // 접두어와 첫 후보들이 이미 쓰였어도 넓은 접미사 공간에서 계속 고유 닉네임을 만든다.
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        when(repo.existsByNicknameIgnoreCase(anyString())).thenAnswer(inv -> calls.getAndIncrement() < 5);
        String nick = service.generateSignupNickname(null);
        assertThat(nick).startsWith("member_");
    }
}
