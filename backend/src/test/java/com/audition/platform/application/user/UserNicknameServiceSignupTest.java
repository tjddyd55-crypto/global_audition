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
        assertThat(nick).matches("member_\\d{4}");
        assertThatCode(() -> NicknamePolicy.validateOrThrow(nick)).doesNotThrowAnyException();
    }

    @Test
    void longSeedIsTruncatedSoSuffixFits() {
        when(repo.existsByNicknameIgnoreCase(anyString())).thenReturn(false);
        when(repo.existsByNicknameIgnoreCase(eq("abcdefghijklmn"))).thenReturn(true);
        String nick = service.generateSignupNickname("abcdefghijklmnopqrstuvwxyz");
        assertThat(nick).startsWith("abcdefghijklmn_").hasSizeLessThanOrEqualTo(NicknamePolicy.MAX_NEW_LEN);
    }
}
