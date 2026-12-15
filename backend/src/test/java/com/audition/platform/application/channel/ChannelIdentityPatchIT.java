package com.audition.platform.application.channel;

import com.audition.platform.api.dto.me.PatchMyChannelRequest;
import com.audition.platform.application.me.MyChannelService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** 채널 설정 저장(PATCH /me/channel)이 닉네임·한 줄 소개를 프로필 API 와 같은 규칙으로 저장하는지. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestPropertySource(properties = {
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://localhost:5432/audition_engine_test}",
        "spring.datasource.username=${TEST_DB_USER:postgres}",
        "spring.datasource.password=${TEST_DB_PASSWORD:postgres}",
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "app.super-admin.bootstrap-enabled=false",
        "app.youtube.oembed-check.enabled=false",
})
class ChannelIdentityPatchIT {

    private static final String DOMAIN = "@channel.identity.test";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MyChannelService channels;

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
        String u = "(SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "')";
        jdbc.update("UPDATE users SET featured_video_id = NULL WHERE id IN " + u);
        jdbc.update("DELETE FROM channel_videos WHERE owner_id IN " + u);
        jdbc.update("DELETE FROM channels WHERE owner_id IN " + u);
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
    }

    private UUID applicant(String nick) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, username, display_name, nickname, name, country_code)
                VALUES (?, ?, 'x', 'APPLICANT', ?, ?, ?, '실명테스트', 'KR')
                """, id, nick.toLowerCase() + id.toString().substring(0, 6) + DOMAIN, nick.toLowerCase() + id.toString().substring(0, 6), nick, nick);
        return id;
    }

    private static void as(UUID id) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                id, null, List.of(new SimpleGrantedAuthority("ROLE_APPLICANT"))));
    }

    private String col(UUID id, String c) {
        return jdbc.queryForObject("SELECT " + c + " FROM users WHERE id = ?", String.class, id);
    }

    @Test
    void channelPatchSavesNicknameAndShortBio() {
        UUID a = applicant("idnA");
        as(a);
        channels.getChannel();
        PatchMyChannelRequest r = new PatchMyChannelRequest();
        r.setNickname(" 새이름A ");
        r.setShortBio("한 줄\n소개 A");
        var res = channels.patchChannel(r);
        assertEquals("새이름A", col(a, "nickname"));
        assertEquals("한 줄 소개 A", col(a, "short_bio"));
        assertEquals("새이름A", res.getNickname());
        assertEquals("새이름A", jdbc.queryForObject("SELECT name FROM channels WHERE owner_id = ?", String.class, a));
    }

    @Test
    void omittedFieldsKeepValuesAndEmptyShortBioClears() {
        UUID a = applicant("idnB");
        as(a);
        PatchMyChannelRequest r = new PatchMyChannelRequest();
        r.setShortBio("처음 소개");
        channels.patchChannel(r);
        channels.patchChannel(new PatchMyChannelRequest());
        assertEquals("idnB", col(a, "nickname"));
        assertEquals("처음 소개", col(a, "short_bio"));
        PatchMyChannelRequest clear = new PatchMyChannelRequest();
        clear.setShortBio("");
        channels.patchChannel(clear);
        assertNull(col(a, "short_bio"));
    }

    @Test
    void duplicateOrInvalidNicknameRejected() {
        UUID a = applicant("idnC");
        UUID b = applicant("idnD");
        as(b);
        PatchMyChannelRequest dup = new PatchMyChannelRequest();
        dup.setNickname("idnc");
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> channels.patchChannel(dup));
        assertEquals(409, ex.getStatusCode().value());
        PatchMyChannelRequest bad = new PatchMyChannelRequest();
        bad.setNickname("나쁜 이름!");
        assertEquals(422, assertThrows(ResponseStatusException.class, () -> channels.patchChannel(bad)).getStatusCode().value());
        assertEquals("idnD", col(b, "nickname"));
        assertEquals("idnC", col(a, "nickname"));
    }
}
