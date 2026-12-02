package com.audition.platform.api;

import com.audition.platform.application.iap.IapAppleNotificationService;
import com.audition.platform.application.iap.IapGoogleRtdnService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IapStoreWebhookControllerTest {

    private final IapGoogleRtdnService google = Mockito.mock(IapGoogleRtdnService.class);
    private final IapStoreWebhookController controller =
            new IapStoreWebhookController(google, Mockito.mock(IapAppleNotificationService.class));

    @Test
    void authInvalidIs401SoPubSubRetries() {
        Mockito.when(google.receivePubSubPush("{}", null)).thenReturn(Map.of("status", "AUTH_INVALID"));
        ResponseEntity<Map<String, Object>> res = controller.googlePlay("{}", null);
        assertEquals(HttpStatus.UNAUTHORIZED, res.getStatusCode());
        assertEquals("AUTH_INVALID", res.getBody().get("status"));
    }

    @Test
    void permanentOutcomesStay2xx() {
        for (String status : new String[] {"IGNORED", "PACKAGE_MISMATCH", "PARSE_FAILED", "PROCESSED"}) {
            Mockito.when(google.receivePubSubPush("{}", "Bearer x")).thenReturn(Map.of("status", status));
            assertEquals(HttpStatus.OK, controller.googlePlay("{}", "Bearer x").getStatusCode(), status);
        }
    }
}
