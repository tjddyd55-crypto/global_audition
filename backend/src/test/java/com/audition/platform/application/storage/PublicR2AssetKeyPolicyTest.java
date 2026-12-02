package com.audition.platform.application.storage;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PublicR2AssetKeyPolicyTest {

    @Test
    void allowsUploadPrefixes() {
        assertTrue(PublicR2AssetKeyPolicy.isAllowedObjectKey("audition/" + "abc.jpg"));
        assertTrue(PublicR2AssetKeyPolicy.isAllowedObjectKey("profile/m/id_thumb.webp"));
        assertTrue(PublicR2AssetKeyPolicy.isAllowedObjectKey("thumbnail/t/x.png"));
    }

    @Test
    void rejectsContractsAndTraversal() {
        assertFalse(PublicR2AssetKeyPolicy.isAllowedObjectKey("contracts/1/2.pdf"));
        assertNull(PublicR2AssetKeyPolicy.normalizePathToKey("../audition/x.jpg"));
        assertNull(PublicR2AssetKeyPolicy.normalizePathToKey("audition/../contracts/x"));
        assertNull(PublicR2AssetKeyPolicy.normalizePathToKey("vault/secret"));
    }

    @Test
    void normalizeDecodesSafePath() {
        assertEquals(
                "audition/test.jpg",
                PublicR2AssetKeyPolicy.normalizePathToKey("audition/test.jpg")
        );
    }
}