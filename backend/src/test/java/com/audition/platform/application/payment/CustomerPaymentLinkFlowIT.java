package com.audition.platform.application.payment;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

import com.audition.platform.infra.JwtService;
import com.audition.platform.infra.TestDatabase;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 고객지원 개인 결제 링크: 관리자 API로 기능 ON → 발급·재발급·폐기·결제·USED 까지 HTTP 경로 검증.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "audition.voting-db-verify=false",
        "app.translation.queue.enabled=false",
        "RAILWAY_ENVIRONMENT_NAME=development",
        "app.payment.mock.allowed=true",
        "app.payment.customer-payment-link.enabled=true",
        "app.super-admin.bootstrap-enabled=false",
})
class CustomerPaymentLinkFlowIT {

    private static final String DOMAIN = "@cpl.api.flow.it";

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        TestDatabase.register(r);
        byte[] key = new byte[64];
        new SecureRandom().nextBytes(key);
        r.add("app.jwt.secret", () -> Base64.getUrlEncoder().withoutPadding().encodeToString(key));
    }

    @BeforeAll
    static void guard() {
        TestDatabase.assertLocal();
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JwtService jwt;
    @Autowired private ObjectMapper json;

    private UUID pkg;
    private String adminToken;
    private String targetToken;
    private String otherToken;

    @AfterEach
    void cleanup() {
        jdbc.update("UPDATE platform_payment_settings SET customer_payment_link_enabled = FALSE WHERE id = 1");
        String users = "SELECT id FROM users WHERE email LIKE '%" + DOMAIN + "'";
        jdbc.update("DELETE FROM payment_orders WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM customer_payment_links WHERE target_user_id IN (" + users + ")");
        jdbc.update("DELETE FROM credit_transactions WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM user_credits WHERE user_id IN (" + users + ")");
        jdbc.update("DELETE FROM users WHERE email LIKE '%" + DOMAIN + "'");
        if (pkg != null) {
            jdbc.update("DELETE FROM credit_packages WHERE id = ?", pkg);
        }
    }

    @Test
    void adminApiFeatureIssueReissueRevokePayAndUsed() throws Exception {
        UUID adminId = user("admin" + DOMAIN, "SUPER_ADMIN");
        UUID targetId = user("target" + DOMAIN, "APPLICANT");
        UUID otherId = user("other" + DOMAIN, "APPLICANT");
        adminToken = bearer(adminId, "SUPER_ADMIN");
        targetToken = bearer(targetId, "APPLICANT");
        otherToken = bearer(otherId, "APPLICANT");

        jdbc.update("UPDATE platform_payment_settings SET min_credit_purchase = 1 WHERE id = 1");
        pkg = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO credit_packages (id, name, price, credits, bonus_credits, active, sort_order, created_at, updated_at)
                VALUES (?, 'cpl-pkg', 3, 3, 0, TRUE, 0, NOW(), NOW())
                """, pkg);

        mvc.perform(patch("/api/admin/customer-payment-links/feature")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dbEnabled").value(true))
                .andExpect(jsonPath("$.operational").value(true));

        String issueBody = """
                {"targetUserId":"%s","packageId":"%s","allowUserPackageChoice":false,"issueReason":"support","supportTicketRef":"T-1","validHours":72,"maxSuccessfulPayments":1}
                """.formatted(targetId, pkg);
        MvcResult issued = mvc.perform(post("/api/admin/customer-payment-links")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueBody))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode issueJson = json.readTree(issued.getResponse().getContentAsString());
        String linkId = issueJson.path("id").asText();
        String urlToken = issueJson.path("urlToken").asText();
        assertFalse(urlToken.isBlank());

        mvc.perform(get("/api/customer-payment-links/c/" + urlToken + "/bootstrap"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkStatus").value("ISSUED"))
                .andExpect(jsonPath("$.loggedIn").value(false));

        mvc.perform(get("/api/customer-payment-links/c/" + urlToken + "/bootstrap"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkStatus").value("ISSUED"));

        MvcResult reissued = mvc.perform(post("/api/admin/customer-payment-links/" + linkId + "/reissue")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andReturn();
        String reissueToken = json.readTree(reissued.getResponse().getContentAsString()).path("urlToken").asText();
        String newLinkId = json.readTree(reissued.getResponse().getContentAsString()).path("id").asText();

        mvc.perform(get("/api/customer-payment-links/c/" + urlToken + "/bootstrap"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkStatus").value("REVOKED"));

        mvc.perform(get("/api/customer-payment-links/c/" + reissueToken + "/session").header("Authorization", otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberMatches").value(false))
                .andExpect(jsonPath("$.blocked").value(true));

        mvc.perform(get("/api/customer-payment-links/c/" + reissueToken + "/session").header("Authorization", targetToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberMatches").value(true));

        MvcResult orderCreated = mvc.perform(post("/api/customer-payment-links/c/" + reissueToken + "/orders")
                        .header("Authorization", targetToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"packageId":"%s","paymentCountry":"US","providerId":"MOCK","methodCode":"MOCK_CARD","idempotencyKey":"cpl-api-1"}
                                """.formatted(pkg)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode orderJson = json.readTree(orderCreated.getResponse().getContentAsString());
        String orderNo = orderJson.path("orderNo").asText();
        long minor = orderJson.path("chargeAmountMinor").asLong();

        mvc.perform(post("/api/customer-payment-links/c/" + reissueToken + "/orders/" + orderNo + "/confirm")
                        .header("Authorization", targetToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"scenario":"SUCCESS","chargeAmountMinor":%d}
                                """.formatted(minor)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.linkStatus").value("USED"));

        mvc.perform(post("/api/customer-payment-links/c/" + reissueToken + "/orders")
                        .header("Authorization", targetToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"packageId":"%s","paymentCountry":"US","providerId":"MOCK","methodCode":"MOCK_CARD","idempotencyKey":"cpl-api-2"}
                                """.formatted(pkg)))
                .andExpect(status().isGone());

        MvcResult disposable = mvc.perform(post("/api/admin/customer-payment-links")
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(issueBody.replace("T-1", "T-2")))
                .andExpect(status().isOk())
                .andReturn();
        String disposableId = json.readTree(disposable.getResponse().getContentAsString()).path("id").asText();

        mvc.perform(post("/api/admin/customer-payment-links/" + disposableId + "/revoke")
                        .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkStatus").value("REVOKED"));

        assertNotNull(newLinkId);
    }

    private UUID user(String email, String role) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO users (id, email, password_hash, role, signup_intent, nickname, username, display_name, account_status, country_code, birth_date, created_at, updated_at)
                VALUES (?, ?, 'hash', ?, 'APPLICANT', ?, ?, ?, 'ACTIVE', 'US', '1995-01-01', NOW(), NOW())
                """, id, email, role, email, email, email);
        jdbc.update("INSERT INTO user_credits (user_id, balance, updated_at) VALUES (?, 0, NOW())", id);
        return id;
    }

    private String bearer(UUID userId, String role) {
        String email = jdbc.queryForObject("SELECT email FROM users WHERE id = ?", String.class, userId);
        return "Bearer " + jwt.createToken(userId, email, role);
    }
}