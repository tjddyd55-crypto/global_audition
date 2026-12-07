package com.audition.platform.application.user;

import com.audition.platform.application.org.CountryCodes;
import com.audition.platform.domain.user.User;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * 일반 지원자 가입의 국가·시간대.
 * 국가 코드는 countries 테이블의 ISO 3166-1 alpha-2 만 받고, 시간대는 IANA 만 받는다.
 * 둘 다 UI 언어(ko/en/mn)와 연결하지 않는다.
 */
@Service
public class ApplicantSignupProfileService {

    private final JdbcTemplate jdbc;

    public ApplicantSignupProfileService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void apply(User user, String requestedRole, String countryCode, String timezone) {
        user.setTimezone(Timezones.optional(timezone));
        // 지원자와 기획사 신청 모두 가입 화면의 국가를 거주 국가로 저장한다. 기획사는 신청 국가가 곧 활동 국가이며,
        // 프로필에서 언제든 바꿀 수 있다(예전에는 기획사 가입이 이 값을 버려 프로필이 '선택 안 함'으로 보였다).
        if (!"APPLICANT".equals(requestedRole) && !"AGENCY".equals(requestedRole)) {
            return;
        }
        if (countryCode == null || countryCode.isBlank()) {
            return;
        }
        String country = CountryCodes.iso2(countryCode);
        SignupCountries.ensureRegistered(jdbc, country);
        user.setCountryCode(country);
    }

    /**
     * 프로필의 거주 국가와 IANA 시간대. 국적(nationality)은 바꾸지 않는다.
     * null 필드는 그대로 두고, 빈 문자열은 값을 지운다.
     */
    public void updateResidence(User user, String countryCode, String timezone) {
        if (countryCode != null) {
            user.setCountryCode(countryOrNull(countryCode));
        }
        if (timezone != null) {
            user.setTimezone(Timezones.optional(timezone));
        }
    }

    private String countryOrNull(String countryCode) {
        if (countryCode.isBlank()) {
            return null;
        }
        String country = CountryCodes.iso2(countryCode);
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM countries WHERE code = ?", Integer.class, country);
        if (count == null || count == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "COUNTRY_NOT_FOUND");
        }
        return country;
    }
}
