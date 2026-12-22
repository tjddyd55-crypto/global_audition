package com.audition.platform.infra;

import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationYamlPaymentBindingTest {

    @Test
    void paypalModeApiBaseAndWebhookStayWithDevelopPaypalBlock() throws Exception {
        Map<String, Object> current = loadMainYaml();
        Map<String, Object> paypal = paypalBlock(current);
        assertEquals("${APP_PAYMENT_PAYPAL_LIVE_ENABLED:false}", nestedValue(paypal, "live", "enabled"));
        assertEquals("${APP_PAYMENT_PAYPAL_MODE:sandbox}", paypal.get("mode"));
        assertEquals("${APP_PAYMENT_PAYPAL_API_BASE:}", paypal.get("api-base"));
        assertEquals("${PAYPAL_WEBHOOK_ID:}", paypal.get("webhook-id"));

        Map<String, Object> iapGoogle = nested(current, "app", "iap", "google");
        assertEquals("${APP_IAP_GOOGLE_TEST_CHECKOUT_ENABLED:false}", nestedValue(iapGoogle, "test-checkout", "enabled"));
        assertEquals("${APP_IAP_GOOGLE_TEST_CHECKOUT_USER_IDS:}", nestedValue(iapGoogle, "test-checkout", "user-ids"));
        assertNull(iapGoogle.get("mode"));
        assertNull(iapGoogle.get("api-base"));
        assertNull(iapGoogle.get("webhook-id"));
        assertEquals("${APP_IAP_LIVE_ENABLED:false}", nested(current, "app", "iap", "live").get("enabled"));
        assertFalse(nested(current, "app", "iap").containsKey("paypal"));
    }

    @Test
    void paypalBlockMatchesDevelop() throws Exception {
        String developYaml = gitShowDevelopApplicationYaml();
        if (developYaml == null) {
            throw new AssertionError("origin/develop application.yml is required to compare PayPal structure");
        }
        Map<String, Object> developPaypal = paypalBlock(loadYaml(developYaml));
        Map<String, Object> currentPaypal = paypalBlock(loadMainYaml());
        assertEquals(developPaypal, currentPaypal);
    }

    @Test
    void paypalJavaBindingsStillReadOriginalPropertyNames() throws Exception {
        String props = Files.readString(resolve("src/main/java/com/audition/platform/application/payment/PayPalApiProperties.java"));
        String adapter = Files.readString(resolve("src/main/java/com/audition/platform/application/payment/gateway/PayPalAdapter.java"));
        assertTrue(props.contains("${app.payment.paypal.api-base:}"));
        assertTrue(props.contains("${app.payment.paypal.mode:sandbox}"));
        assertTrue(adapter.contains("${app.payment.paypal.webhook-id:}"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> paypalBlock(Map<String, Object> root) {
        Map<String, Object> app = nested(root, "app");
        Map<String, Object> payment = (Map<String, Object>) app.get("payment");
        if (payment != null && payment.get("paypal") instanceof Map<?, ?> nestedPaypal) {
            return (Map<String, Object>) nestedPaypal;
        }
        // develop currently nests mock/toss/paypal under customer-payment-link because that key is dedented.
        Map<String, Object> customerLink = nested(root, "app", "customer-payment-link");
        return nested(customerLink, "paypal");
    }

    private static Map<String, Object> loadMainYaml() throws Exception {
        return loadYaml(Files.readString(resolve("src/main/resources/application.yml")));
    }

    private static Path resolve(String relative) {
        Path path = Path.of(relative);
        if (Files.exists(path)) {
            return path;
        }
        return Path.of("backend").resolve(relative);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> loadYaml(String text) {
        Object loaded = new Yaml().load(text);
        assertNotNull(loaded);
        return (Map<String, Object>) loaded;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> nested(Map<String, Object> root, String... keys) {
        Map<String, Object> current = root;
        for (String key : keys) {
            Object next = current.get(key);
            assertNotNull(next, "missing YAML key: " + key);
            current = (Map<String, Object>) next;
        }
        return current;
    }

    @SuppressWarnings("unchecked")
    private static Object nestedValue(Map<String, Object> root, String parent, String child) {
        Object next = root.get(parent);
        assertNotNull(next, "missing YAML key: " + parent);
        return ((Map<String, Object>) next).get(child);
    }

    private static String gitShowDevelopApplicationYaml() throws Exception {
        Process process = new ProcessBuilder("git", "show", "origin/develop:backend/src/main/resources/application.yml")
                .directory(gitRoot().toFile())
                .redirectErrorStream(true)
                .start();
        boolean finished = process.waitFor(15, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            return null;
        }
        try (InputStream in = process.getInputStream()) {
            String output = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            if (process.exitValue() != 0 || output.isBlank()) {
                return null;
            }
            return output;
        }
    }

    private static Path gitRoot() {
        Path cwd = Path.of("").toAbsolutePath();
        if (Files.exists(cwd.resolve("backend/src/main/resources/application.yml"))) {
            return cwd;
        }
        return cwd.getParent();
    }
}
