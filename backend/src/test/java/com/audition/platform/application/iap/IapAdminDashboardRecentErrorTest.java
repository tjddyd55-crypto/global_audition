package com.audition.platform.application.iap;

import com.audition.platform.application.payment.PaymentCatalogStore;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class IapAdminDashboardRecentErrorTest {

    @Test
    void nullOrderNoDoesNotThrow() {
        // RTDN_AUTH_INVALID rows have order_no = NULL; Map.of used to NPE and 500 the dashboard.
        Instant now = Instant.now();
        Map<String, Object> view = IapAdminDashboardService.recentErrorView(new PaymentCatalogStore.ErrorLogRow(
                UUID.randomUUID(), null, "GOOGLE_PLAY", "RTDN_AUTH_INVALID", "Pub/Sub auth failed", false, "OPEN", now, null, null));
        assertNull(view.get("orderNo"));
        assertEquals("RTDN_AUTH_INVALID", view.get("code"));
        assertEquals(now, view.get("createdAt"));
    }
}
