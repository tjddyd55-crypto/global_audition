package com.audition.platform.application.org;

import com.audition.platform.application.org.JdbcCrmStore.AgencyRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgencyDocumentServiceTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};
    private static final byte[] PDF = {'%', 'P', 'D', 'F', '-', '1', '.', '7'};

    private JdbcCrmStore crm;
    private OrgAccess access;
    private ContractObjectStorage storage;
    private AgencyDocumentService service;
    private final UUID user = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        crm = mock(JdbcCrmStore.class);
        access = mock(OrgAccess.class);
        storage = mock(ContractObjectStorage.class);
        service = new AgencyDocumentService(crm, mock(JdbcOrgStore.class), access, storage);
        when(access.requireUser()).thenReturn(new OrgAccess.Actor(user, "APPLICANT"));
        when(storage.ready()).thenReturn(true);
    }

    @Test
    void sniffsByContentNotName() {
        assertEquals("image/png", AgencyDocumentService.sniff(PNG));
        assertEquals("application/pdf", AgencyDocumentService.sniff(PDF));
        assertEquals("image/jpeg", AgencyDocumentService.sniff(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}));
        assertNull(AgencyDocumentService.sniff("<html>".getBytes()));
    }

    @Test
    void ownerUploadsToPrivateStorageWhileOpen() {
        AgencyRow row = row(AgencyApproval.PENDING);
        when(crm.findByLinkedUser(user)).thenReturn(List.of(row));
        service.uploadOwn(PNG, "image/png");
        verify(storage).put(anyString(), eq(PNG), eq("image/png"));
        verify(crm).updateLicenseDocument(eq(row.id()), any());
    }

    @Test
    void rejectsUnknownTypesClosedApplicationsAndMissingStorage() {
        when(crm.findByLinkedUser(user)).thenReturn(List.of(row(AgencyApproval.PENDING)));
        assertEquals(415, assertThrows(ResponseStatusException.class,
                () -> service.uploadOwn("<html>".getBytes(), "image/png")).getStatusCode().value());
        assertEquals(415, assertThrows(ResponseStatusException.class,
                () -> service.uploadOwn(PDF, "image/png")).getStatusCode().value());
        when(storage.ready()).thenReturn(false);
        assertEquals("STORAGE_UNAVAILABLE", assertThrows(ResponseStatusException.class,
                () -> service.uploadOwn(PNG, "image/png")).getReason());
        when(crm.findByLinkedUser(user)).thenReturn(List.of(row(AgencyApproval.APPROVED)));
        assertEquals("AGENCY_APPLICATION_CLOSED", assertThrows(ResponseStatusException.class,
                () -> service.uploadOwn(PNG, "image/png")).getReason());
        verify(storage, never()).put(anyString(), any(), anyString());
    }

    @Test
    void reviewerGetsShortLivedLinkForPrivateObjectOnly() {
        UUID id = UUID.randomUUID();
        AgencyRow row = new AgencyRow(id, "KR", "A", null, null, null, null, null, null, null, "LEAD",
                AgencyApproval.PENDING, user, null, null, null, null, null, "private:agency-documents/x.png");
        when(crm.find(id)).thenReturn(java.util.Optional.of(row));
        when(access.requireCountry("KR")).thenReturn(new OrgAccess.Actor(UUID.randomUUID(), "COUNTRY_ADMIN"));
        when(storage.presignGet(eq("agency-documents/x.png"), any())).thenReturn("https://signed.example/x");
        var presign = service.presignForReviewer(id);
        assertEquals("https://signed.example/x", presign.url());
        assertTrue(presign.expiresAt() != null);
    }

    private AgencyRow row(String state) {
        return new AgencyRow(UUID.randomUUID(), "KR", "A", null, null, null, null, null, null, null, "LEAD",
                state, user, null, null, null, null, null, null);
    }
}
