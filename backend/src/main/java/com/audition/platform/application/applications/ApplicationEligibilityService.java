package com.audition.platform.application.applications;

import com.audition.platform.application.recommend.AgeEligibility;
import com.audition.platform.domain.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Array;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.util.UUID;

/**
 * 공고 지원 자격(나이·출생연도) 사전 판단. 공고 자격 문장에서 범위를 확실히 읽은 경우에만 INELIGIBLE 로 막고,
 * 읽지 못하면 UNKNOWN(막지 않음)이다. 미성년자 보호자 동의 규칙은 별도(MinorPolicyService)로 그대로 적용된다.
 */
@Service
public class ApplicationEligibilityService {
    public static final String AGE_NOT_ELIGIBLE = "AGE_NOT_ELIGIBLE";

    public record View(String status, Integer minAge, Integer maxAge, Integer birthYearFrom, Integer birthYearTo,
                       Integer age, boolean birthDateMissing) {}

    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final Clock clock;

    public ApplicationEligibilityService(JdbcTemplate jdbc, UserRepository users) {
        this.jdbc = jdbc;
        this.users = users;
        this.clock = Clock.systemDefaultZone();
    }

    public View forUser(UUID auditionId, UUID userId) {
        LocalDate birth = userId == null ? null : users.findById(userId).map(u -> u.getBirthDate()).orElse(null);
        return evaluate(qualifications(auditionId), birth);
    }

    /** 제출된 생년월일 기준으로 자격 범위를 벗어나면 막는다(범위를 확실히 읽은 경우만). */
    public void requireEligible(UUID auditionId, LocalDate birthDate) {
        if (birthDate == null) return;
        if ("INELIGIBLE".equals(evaluate(qualifications(auditionId), birthDate).status())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, AGE_NOT_ELIGIBLE);
        }
    }

    View evaluate(String[] qualifications, LocalDate birth) {
        AgeEligibility.Range range = AgeEligibility.parse(qualifications);
        Integer age = birth == null ? null : Period.between(birth, LocalDate.now(clock)).getYears();
        Integer year = birth == null ? null : birth.getYear();
        AgeEligibility.Status status = AgeEligibility.evaluate(qualifications, age, year);
        return new View(status.name(), range.minInclusive(), range.maxInclusive(), range.birthYearFrom(),
                range.birthYearTo(), age, birth == null && !range.empty());
    }

    private String[] qualifications(UUID auditionId) {
        return jdbc.query("SELECT qualifications FROM auditions WHERE id=?", (rs, n) -> toArray(rs.getArray(1)), auditionId)
                .stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "오디션을 찾을 수 없습니다."));
    }

    private static String[] toArray(Array array) throws SQLException {
        if (array == null) return new String[0];
        Object raw = array.getArray();
        return raw instanceof String[] s ? s : new String[0];
    }
}
