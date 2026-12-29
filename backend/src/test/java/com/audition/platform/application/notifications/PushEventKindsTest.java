package com.audition.platform.application.notifications;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PushEventKindsTest {

    @Test
    void castingThreadEventsAreDispatchedToAndroidAndIos() {
        for (String type : new String[]{
                "CASTING_THREAD_MESSAGE",
                "CASTING_INTERVIEW_PROPOSED",
                "CASTING_INTERVIEW_CONFIRMED",
                "CASTING_INTERVIEW_RESCHEDULE_REQUESTED",
                "CASTING_INTERVIEW_CANCELLED"
        }) {
            assertTrue(PushEventKinds.userNotification(type));
            assertTrue(PushEventKinds.userNotificationInClause().contains("'" + type + "'"));
            assertTrue(AndroidPushDelivery.enqueueSql().contains("'" + type + "'"));
            assertTrue(IosPushDelivery.enqueueSql().contains("'" + type + "'"));
        }
        assertTrue(PushEventKinds.userNotification("CASTING_OFFER_NEW"));
        assertFalse(AndroidPushDelivery.enqueueSql().contains("/*USER_KINDS*/"));
        assertFalse(IosPushDelivery.enqueueSql().contains("/*USER_KINDS*/"));
    }
}
