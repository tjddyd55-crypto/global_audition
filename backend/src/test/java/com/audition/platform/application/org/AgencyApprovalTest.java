package com.audition.platform.application.org;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AgencyApprovalTest {

    @Test
    void legacyCountryReviewThenHqApprovalStillActivates() {
        String reviewed = AgencyApproval.next(AgencyApproval.PENDING, AgencyApproval.SUBMIT, false);
        assertEquals(AgencyApproval.COUNTRY_REVIEW, reviewed);
        String waiting = AgencyApproval.next(reviewed, AgencyApproval.RECOMMEND, false);
        assertEquals(AgencyApproval.HQ_REVIEW, waiting);
        assertEquals(AgencyApproval.APPROVED, AgencyApproval.next(waiting, AgencyApproval.HQ_APPROVE, true));
    }

    @Test
    void countryAdminApprovesDirectlyFromAnyOpenState() {
        for (String open : AgencyApproval.OPEN) {
            assertEquals(AgencyApproval.APPROVED, AgencyApproval.next(open, AgencyApproval.COUNTRY_APPROVE, false));
            assertEquals(AgencyApproval.REJECTED, AgencyApproval.next(open, AgencyApproval.COUNTRY_REJECT, false));
        }
    }

    @Test
    void countryCannotDecideClosedApplications() {
        for (String closed : new String[] {AgencyApproval.APPROVED, AgencyApproval.REJECTED, AgencyApproval.SUSPENDED}) {
            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> AgencyApproval.next(closed, AgencyApproval.COUNTRY_APPROVE, false));
            assertEquals(409, ex.getStatusCode().value());
            assertThrows(ResponseStatusException.class,
                    () -> AgencyApproval.next(closed, AgencyApproval.COUNTRY_REJECT, false));
        }
    }

    @Test
    void hqActionsStayHqOnly() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> AgencyApproval.next(AgencyApproval.HQ_REVIEW, AgencyApproval.HQ_APPROVE, false));
        assertEquals(403, ex.getStatusCode().value());
        assertEquals("HQ_APPROVAL_REQUIRED", ex.getReason());
        ResponseStatusException suspend = assertThrows(ResponseStatusException.class,
                () -> AgencyApproval.next(AgencyApproval.APPROVED, AgencyApproval.SUSPEND, false));
        assertEquals("HQ_ONLY", suspend.getReason());
    }

    @Test
    void hqOverridesAtAnyStage() {
        assertEquals(AgencyApproval.APPROVED, AgencyApproval.next(AgencyApproval.PENDING, AgencyApproval.HQ_APPROVE, true));
        assertEquals(AgencyApproval.APPROVED, AgencyApproval.next(AgencyApproval.COUNTRY_REVIEW, AgencyApproval.HQ_APPROVE, true));
        assertEquals(AgencyApproval.APPROVED, AgencyApproval.next(AgencyApproval.REJECTED, AgencyApproval.HQ_APPROVE, true));
        assertEquals(AgencyApproval.APPROVED, AgencyApproval.next(AgencyApproval.SUSPENDED, AgencyApproval.HQ_APPROVE, true));
        assertEquals(AgencyApproval.REJECTED, AgencyApproval.next(AgencyApproval.APPROVED, AgencyApproval.HQ_REJECT, true));
        assertEquals(AgencyApproval.REJECTED, AgencyApproval.next(AgencyApproval.PENDING, AgencyApproval.HQ_REJECT, true));
        assertEquals(AgencyApproval.SUSPENDED, AgencyApproval.next(AgencyApproval.APPROVED, AgencyApproval.SUSPEND, true));
        assertThrows(ResponseStatusException.class,
                () -> AgencyApproval.next(AgencyApproval.APPROVED, AgencyApproval.HQ_APPROVE, true));
        assertThrows(ResponseStatusException.class,
                () -> AgencyApproval.next(AgencyApproval.PENDING, AgencyApproval.SUSPEND, true));
    }
}
