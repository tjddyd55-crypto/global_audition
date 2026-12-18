package com.audition.platform.application.i18n.content;

import com.audition.platform.application.me.ChannelShownFields;
import com.audition.platform.domain.audition.Audition;
import com.audition.platform.domain.audition.AuditionRepository;
import com.audition.platform.domain.user.User;
import com.audition.platform.domain.user.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PublicTranslationFieldsTest {
    @Test
    void postingIncludesLocationAndKeepsListBoundaries() {
        UUID id = UUID.randomUUID();
        AuditionRepository auditions = mock(AuditionRepository.class);
        Audition posting = mock(Audition.class);
        when(auditions.findById(id)).thenReturn(Optional.of(posting));
        when(posting.getId()).thenReturn(id);
        when(posting.getLocation()).thenReturn("서울 광진구");
        when(posting.getQualifications()).thenReturn(new String[]{"국적 무관"});
        when(posting.getSchedules()).thenReturn(new String[]{"개별 안내"});
        when(posting.getBenefits()).thenReturn(new String[]{"연습생 계약", "보컬 교육"});
        var fields = new AuditionPostingSource(auditions, null).load(id).orElseThrow().fields();
        assertEquals("서울 광진구", fields.get("location"));
        assertEquals("국적 무관", fields.get("qualifications"));
        assertEquals("개별 안내", fields.get("schedules"));
        assertEquals("연습생 계약\n보컬 교육", fields.get("benefits"));
    }

    @Test
    void careerAndTalentTranslationFollowPublicProfileSelection() {
        UUID id = UUID.randomUUID();
        UserRepository users = mock(UserRepository.class);
        User owner = mock(User.class);
        when(users.findById(id)).thenReturn(Optional.of(owner));
        when(owner.getId()).thenReturn(id);
        when(owner.isChannelPublic()).thenReturn(true);
        when(owner.getCareerText()).thenReturn("Kpop idol");
        when(owner.getTalents()).thenReturn("Vocals");
        var source = new UserIntroSource(users, null);
        assertFalse(source.load(id).orElseThrow().fields().containsKey("careerText"));
        when(owner.getChannelShownFields()).thenReturn(new String[]{ChannelShownFields.CAREER});
        var fields = source.load(id).orElseThrow().fields();
        assertEquals("Kpop idol", fields.get("careerText"));
        assertFalse(fields.containsKey("talents"));
        when(owner.isChannelPublic()).thenReturn(false);
        assertFalse(source.load(id).orElseThrow().fields().containsKey("careerText"));
    }
}
