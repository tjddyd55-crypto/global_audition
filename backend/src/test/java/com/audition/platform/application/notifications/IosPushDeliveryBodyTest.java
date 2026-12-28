package com.audition.platform.application.notifications;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IosPushDeliveryBodyTest {

    @Test
    void localizesGenericPushBodyForPrimaryLocales() {
        assertEquals("새 알림이 도착했습니다.", IosPushDelivery.genericBody("ko"));
        assertEquals("You have a new notification.", IosPushDelivery.genericBody("en"));
        assertEquals("新しいお知らせが届きました。", IosPushDelivery.genericBody("ja"));
        assertEquals("您有一条新通知。", IosPushDelivery.genericBody("zh-CN"));
        assertEquals("您有一則新通知。", IosPushDelivery.genericBody("zh-TW"));
    }
}
