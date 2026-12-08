package com.audition.platform.infra;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

import java.nio.charset.StandardCharsets;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    public SecurityConfig(JwtAuthFilter jwtAuthFilter) {
        this.jwtAuthFilter = jwtAuthFilter;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults())
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e
                .authenticationEntryPoint((request, response, authException) -> writeApiError(response, 401, "로그인이 필요합니다."))
                .accessDeniedHandler((request, response, accessDeniedException) ->
                        writeApiError(response, 403, "접근 권한이 없습니다."))
            )
            .authorizeHttpRequests(auth -> auth
                // 인증 엔드포인트는 최우선 공개. /api/auth/me 는 JwtAuthFilter + AuthService 가 401을 책임진다.
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/uploads/**").permitAll()
                .requestMatchers("/api/health", "/api/version").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/uploads/health").permitAll()
                .requestMatchers("/actuator/**", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/credits/public/policies/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/credits/public/runtime").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/public/config").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/public/auditions/*/withdrawal-policy").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/public/r2/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/payments/public/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/customer-payment-links/c/*/bootstrap").permitAll()
                .requestMatchers("/api/customer-payment-links/c/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/iap/public/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/payments/webhooks/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/tags").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auditions/*/original").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/auditions/*/preview").authenticated()
                .requestMatchers("/api/auditions/*/translations", "/api/auditions/*/translations/**").authenticated()
                .requestMatchers("/api/auditions/*/translation-jobs", "/api/auditions/*/translation-provider").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/auditions", "/api/auditions/*").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auditions/*/votes").permitAll()
                // 투표를 켠 회차의 랭킹은 공개(공개 필드만). 서비스에서 게시 전 공고·투표 없는 회차를 처리한다.
                .requestMatchers(HttpMethod.GET, "/api/auditions/*/ranking").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/agencies/public", "/api/agencies/public/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/channels", "/api/channels/*").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/videos").permitAll()
                /** 둘러보기 목록 — 비로그인 허용(JwtAuthFilter 는 토큰 있으면 사용자만 설정). */
                .requestMatchers(HttpMethod.GET, "/api/videos/browse").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/videos/public").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/videos/*/public").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/videos/*/comments").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/videos/*/view").permitAll()
                // 이미지 업로드: 로그인(JWT)만 필수. 역할 제한 시 지원자 등 정상 세션에서 403 발생함.
                .requestMatchers(HttpMethod.POST, "/api/uploads/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/content-translations/USER_INTRO/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/content-translations/AGENCY_PROFILE/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/content-translations/CHANNEL_DESCRIPTION/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/content-translations/CHANNEL_VIDEO/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/content-translations/CHANNEL_CAREER/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/content-translations/APPLICATION_VIDEO/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/content-translations/AUDITION_ROUND/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/content-translations/AUDITION_POSTING/**").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/applications").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/applications/*/public").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/comments").permitAll()
                .requestMatchers(new AntPathRequestMatcher("/api/applications/*/view", "POST")).permitAll()
                .requestMatchers("/api/me/**").authenticated()
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private static void writeApiError(HttpServletResponse response, int status, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        String escaped = message.replace("\\", "\\\\").replace("\"", "\\\"");
        response.getWriter().write("{\"success\":false,\"message\":\"" + escaped + "\"}");
    }
}
