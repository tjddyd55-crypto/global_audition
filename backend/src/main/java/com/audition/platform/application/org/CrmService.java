package com.audition.platform.application.org;

import com.audition.platform.application.org.JdbcCrmStore.AgencyRow;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class CrmService {

    private static final Set<String> STAGES = Set.of(
            "LEAD", "CONTACTED", "MEETING", "REVIEW", "CONTRACTED", "ACTIVE", "STOPPED", "REJECTED", "DORMANT");
    private static final Set<String> COUNTRY_DECISIONS = Set.of(
            AgencyApproval.SUBMIT, AgencyApproval.SUPPLEMENT, AgencyApproval.RECOMMEND,
            AgencyApproval.COUNTRY_APPROVE, AgencyApproval.COUNTRY_REJECT);
    /** 신청 결정으로 기획사 역할을 주는 대상 역할. 국가·본사 역할은 덮어쓰지 않는다. */
    private static final Set<String> GRANTABLE_ROLES = Set.of("APPLICANT", "USER", OrgRoles.AGENCY, OrgRoles.AGENCY_ADMIN);

    private final JdbcCrmStore crm;
    private final JdbcOrgStore org;
    private final OrgAccess access;
    private final AgencyApplicationNotifier notifier;

    public CrmService(JdbcCrmStore crm, JdbcOrgStore org, OrgAccess access, AgencyApplicationNotifier notifier) {
        this.crm = crm;
        this.org = org;
        this.access = access;
        this.notifier = notifier;
    }

    @Transactional
    public AgencyRow register(AgencyDraft draft) {
        String code = CountryCodes.iso2(draft.countryCode());
        OrgAccess.Actor actor = access.requireCountry(code);
        access.requireStaffPermission(actor, code, OrgRoles.PERM_CRM_WRITE);
        if (draft.displayName() == null || draft.displayName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "AGENCY_NAME_REQUIRED");
        }
        UUID id = UUID.randomUUID();
        AgencyRow row = new AgencyRow(
                id, code, draft.displayName().trim(), draft.legalName(), draft.businessRegistration(),
                draft.contactName(), draft.contactEmail(), draft.contactPhone(), draft.website(),
                draft.assignedStaffUserId(), "LEAD", AgencyApproval.PENDING, draft.linkedUserId(), draft.notes(),
                null, null, null, null, null);
        crm.insertAgency(row);
        crm.stageEvent(UUID.randomUUID(), id, null, "LEAD", actor.id(), "REGISTERED");
        crm.approvalEvent(UUID.randomUUID(), id, null, AgencyApproval.PENDING, "REGISTER", actor.id(), null);
        if (OrgRoles.countryStaff(actor.role())) {
            org.activeStaffAssignment(code, actor.id()).ifPresent(assignment -> crm.assign(assignment, id));
        }
        if (draft.assignedStaffUserId() != null) {
            org.activeStaffAssignment(code, draft.assignedStaffUserId()).ifPresent(assignment -> crm.assign(assignment, id));
        }
        org.audit(UUID.randomUUID(), "CRM_AGENCY_REGISTERED", actor.id(), code, "CRM_AGENCY", id.toString(), null);
        return row;
    }

    public List<AgencyRow> list(String rawCountry) {
        String code = CountryCodes.iso2(rawCountry);
        OrgAccess.Actor actor = access.requireCountry(code);
        if (OrgRoles.countryStaff(actor.role())) {
            access.requireStaffPermission(actor, code, OrgRoles.PERM_CRM_READ);
            return crm.listAssigned(actor.id(), code);
        }
        return crm.listCountry(code);
    }

    @Transactional
    public AgencyRow updateContact(UUID id, String country, String name, String contactName, String contactPhone) {
        AgencyRow current = requireVisible(id);
        verifyCountry(current, country);
        OrgAccess.Actor actor = access.requireCountry(current.countryCode());
        access.requireStaffPermission(actor, current.countryCode(), OrgRoles.PERM_CRM_WRITE);
        crm.updateContact(id, name.trim(), contactName, contactPhone);
        org.audit(UUID.randomUUID(), "CRM_AGENCY_CONTACT_UPDATED", actor.id(), current.countryCode(), "CRM_AGENCY",
                id.toString(), current.displayName() + " → " + name.trim());
        return crm.find(id).orElseThrow();
    }

    @Transactional
    public AgencyRow changeStage(UUID id, String stage, String reason) {
        return changeStage(id, stage, reason, null);
    }

    @Transactional
    public AgencyRow changeStage(UUID id, String stage, String reason, String country) {
        AgencyRow current = requireVisible(id, true);
        verifyCountry(current, country);
        if (!STAGES.contains(stage)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "STAGE_INVALID");
        }
        OrgAccess.Actor actor = access.requireCountry(current.countryCode());
        access.requireStaffPermission(actor, current.countryCode(), OrgRoles.PERM_CRM_WRITE);
        access.requireAssignedAgency(actor, current.countryCode(), id);
        crm.updateState(id, stage, current.approvalState(), null);
        crm.stageEvent(UUID.randomUUID(), id, current.stage(), stage, actor.id(), reason);
        org.audit(UUID.randomUUID(), "CRM_STAGE_UPDATED", actor.id(), current.countryCode(), "CRM_AGENCY", id.toString(),
                current.stage() + " → " + stage + (reason == null ? "" : " · " + reason));
        return crm.find(id).orElseThrow();
    }

    @Transactional
    public AgencyRow decide(UUID id, String action, String reason, UUID linkedUserId) {
        return decide(id, action, reason, linkedUserId, null);
    }

    @Transactional
    public AgencyRow decide(UUID id, String action, String reason, UUID linkedUserId, String country) {
        AgencyRow current = requireVisible(id, true);
        verifyCountry(current, country);
        OrgAccess.Actor actor = access.requireCountry(current.countryCode());
        boolean hq = OrgRoles.hq(actor.role());
        if (country != null && (action == null || !COUNTRY_DECISIONS.contains(action) || linkedUserId != null)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "COUNTRY_WORKSPACE_DECISION_ONLY");
        }
        if (!hq) {
            access.requireStaffPermission(actor, current.countryCode(), OrgRoles.PERM_AGENCY_REVIEW);
            access.requireAssignedAgency(actor, current.countryCode(), id);
            // 최종 승인은 국가 관리자(대표)만. 직원은 접수·보완·요청·반려까지.
            if (AgencyApproval.COUNTRY_APPROVE.equals(action) && !OrgRoles.countryAdmin(actor.role())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "COUNTRY_ADMIN_APPROVAL_REQUIRED");
            }
        }
        String next = AgencyApproval.next(current.approvalState(), action, hq && country == null);
        if (linkedUserId != null && !(hq && AgencyApproval.HQ_APPROVE.equals(action))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "HQ_APPROVAL_REQUIRED");
        }
        String stage = current.stage();
        if (AgencyApproval.APPROVED.equals(next)) {
            stage = "ACTIVE";
        } else if (AgencyApproval.REJECTED.equals(next)) {
            stage = "REJECTED";
        } else if (AgencyApproval.SUSPENDED.equals(next)) {
            stage = "STOPPED";
        }
        UUID link = linkedUserId != null ? linkedUserId : current.linkedUserId();
        String trimmedReason = reason == null || reason.isBlank() ? null : reason.trim();
        crm.updateState(id, stage, next, link);
        UUID eventId = UUID.randomUUID();
        crm.approvalEvent(eventId, id, current.approvalState(), next, action, actor.id(), trimmedReason);
        if (!stage.equals(current.stage())) {
            crm.stageEvent(UUID.randomUUID(), id, current.stage(), stage, actor.id(), trimmedReason);
        }
        if (link != null) {
            if (AgencyApproval.APPROVED.equals(next)) {
                if (GRANTABLE_ROLES.contains(org.roleOf(link))) {
                    org.setRoleIfNotHq(link, OrgRoles.AGENCY);
                }
            } else if (AgencyApproval.REJECTED.equals(next) || AgencyApproval.SUSPENDED.equals(next)) {
                // 승인 취소·정지는 운영 역할도 거둔다. 다른 승인 기획사가 있으면 유지한다.
                org.revokeAgencyRoleIfNoApprovedAgency(link);
            }
        }
        org.audit(UUID.randomUUID(), "CRM_APPROVAL_" + action, actor.id(), current.countryCode(), "CRM_AGENCY", id.toString(),
                current.approvalState() + " → " + next + (trimmedReason == null ? "" : " · " + trimmedReason));
        notifier.decision(eventId, link, action, next, current.countryCode(), current.displayName(), trimmedReason);
        return crm.find(id).orElseThrow();
    }

    /** 본사 전체 검토 목록. states 비어 있으면 대기 중(PENDING·COUNTRY_REVIEW·HQ_REVIEW). ALL 이면 전체. */
    public List<AgencyRow> hqQueue(List<String> states) {
        access.requireHq();
        if (states != null && states.contains("ALL")) {
            return crm.listAll(List.of());
        }
        List<String> wanted = states == null || states.isEmpty() ? List.copyOf(AgencyApproval.OPEN) : states;
        return crm.listAll(wanted);
    }

    /** 승인 이력: 누가(역할 포함) 언제 어떤 결정을 했는지. 국가 범위 검사 후 보여 준다. */
    public List<JdbcCrmStore.ApprovalEventRow> approvalHistory(UUID id) {
        requireVisible(id);
        return crm.approvalEvents(id);
    }

    @Transactional
    public void logConsult(UUID id, String body) {
        logConsult(id, body, null);
    }

    @Transactional
    public void logConsult(UUID id, String body, LocalDate followUpOn) {
        logConsult(id, body, followUpOn, null);
    }

    @Transactional
    public void logConsult(UUID id, String body, LocalDate followUpOn, String country) {
        AgencyRow current = requireVisible(id);
        verifyCountry(current, country);
        OrgAccess.Actor actor = access.requireCountry(current.countryCode());
        access.requireStaffPermission(actor, current.countryCode(), OrgRoles.PERM_CONSULT_LOG);
        access.requireAssignedAgency(actor, current.countryCode(), id);
        if (body == null || body.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "NOTE_REQUIRED");
        }
        UUID activityId = UUID.randomUUID();
        crm.activity(activityId, id, current.countryCode(), actor.id(), "CONSULT", body.trim(), followUpOn);
        org.audit(UUID.randomUUID(), "CRM_CONSULT_ADDED", actor.id(), current.countryCode(), "CRM_ACTIVITY", activityId.toString(), id.toString());
    }

    @Transactional
    public JdbcCrmStore.ActivityRow editConsult(UUID activityId, String body, LocalDate followUpOn) {
        return editConsult(activityId, body, followUpOn, null);
    }

    @Transactional
    public JdbcCrmStore.ActivityRow editConsult(UUID activityId, String body, LocalDate followUpOn, String country) {
        JdbcCrmStore.ActivityRow current = crm.findActivity(activityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "CONSULT_NOT_FOUND"));
        if (!"CONSULT".equals(current.kind())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CONSULT_ONLY");
        }
        AgencyRow agency = requireVisible(current.agencyId());
        verifyCountry(agency, country);
        OrgAccess.Actor actor = access.requireCountry(agency.countryCode());
        access.requireStaffPermission(actor, agency.countryCode(), OrgRoles.PERM_CONSULT_LOG);
        access.requireAssignedAgency(actor, agency.countryCode(), agency.id());
        if (body == null || body.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "NOTE_REQUIRED");
        }
        UUID onlyStaff = OrgRoles.countryStaff(actor.role()) ? actor.id() : null;
        if (crm.updateConsult(activityId, agency.countryCode(), onlyStaff, body.trim(), followUpOn) != 1) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "CONSULT_NOT_OWNED");
        }
        org.audit(UUID.randomUUID(), "CRM_CONSULT_EDITED", actor.id(), agency.countryCode(), "CRM_ACTIVITY", activityId.toString(), null);
        return crm.findActivity(activityId).orElseThrow();
    }

    @Transactional
    public void linkAudition(UUID agencyId, UUID auditionId) {
        AgencyRow agency = requireVisible(agencyId);
        OrgAccess.Actor actor = access.requireCountry(agency.countryCode());
        if (OrgRoles.countryStaff(actor.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "STAFF_PERMISSION_DENIED");
        }
        if (!AgencyApproval.APPROVED.equals(agency.approvalState())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "AGENCY_NOT_APPROVED");
        }
        if (crm.linkAudition(agencyId, auditionId) != 1) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "AUDITION_NOT_FOUND");
        }
        org.audit(UUID.randomUUID(), "AUDITION_BRANCH_LINKED", actor.id(), agency.countryCode(), "AUDITION", auditionId.toString(), agencyId.toString());
    }

    public List<JdbcCrmStore.ActivityRow> activityLog(String rawCountry, UUID agencyId) {
        String code = CountryCodes.iso2(rawCountry);
        OrgAccess.Actor actor = access.requireCountry(code);
        UUID only = OrgRoles.countryStaff(actor.role()) ? actor.id() : null;
        if (only != null) {
            access.requireStaffPermission(actor, code, OrgRoles.PERM_CONSULT_LOG);
            if (agencyId != null) {
                access.requireAssignedAgency(actor, code, agencyId);
            }
        }
        return crm.activities(code, only, agencyId);
    }

    public List<AgencySelf> own() {
        OrgAccess.Actor actor = access.requireUser();
        if (!OrgRoles.agencyOperator(actor.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "AGENCY_ONLY");
        }
        return crm.findByLinkedUser(actor.id()).stream()
                .map(row -> new AgencySelf(row.id(), row.countryCode(), row.displayName(), row.stage(), row.approvalState()))
                .toList();
    }

    /** 로그인 사용자가 자신의 기획사 신청만 본다. 신청이 없으면 null 이고 오류가 아니다. */
    public AgencyApplicationView myApplication() {
        OrgAccess.Actor actor = access.requireUser();
        List<AgencyRow> rows = crm.findByLinkedUser(actor.id());
        if (rows.isEmpty()) {
            return null;
        }
        AgencyRow row = rows.get(rows.size() - 1);
        return new AgencyApplicationView(
                row.id(), row.countryCode(), row.displayName(), row.legalName(),
                row.businessRegistration(), row.contactName(), row.contactEmail(), row.contactPhone(),
                row.website(), row.city(),
                row.stage(), row.approvalState(), row.notes(),
                AgencyApproval.open(row.approvalState()) ? crm.latestReason(row.id(), AgencyApproval.SUPPLEMENT) : null,
                AgencyDocumentService.submitted(row.businessLicenseDocumentUrl()),
                AgencyApproval.open(row.approvalState()));
    }

    public List<JdbcCrmStore.ActivityCount> activities(String rawCountry) {
        String code = CountryCodes.iso2(rawCountry);
        OrgAccess.Actor actor = access.requireCountry(code);
        UUID only = OrgRoles.countryStaff(actor.role()) ? actor.id() : null;
        if (only != null) {
            access.requireStaffPermission(actor, code, OrgRoles.PERM_CONSULT_LOG);
        }
        return crm.activityCounts(code, only);
    }

    private AgencyRow requireVisible(UUID id) {
        return requireVisible(id, false);
    }

    private AgencyRow requireVisible(UUID id, boolean lock) {
        AgencyRow row = (lock ? crm.lock(id) : crm.find(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "AGENCY_NOT_FOUND"));
        OrgAccess.Actor actor = access.requireCountry(row.countryCode());
        access.requireAssignedAgency(actor, row.countryCode(), id);
        return row;
    }

    private static void verifyCountry(AgencyRow row, String selectedCountry) {
        if (selectedCountry != null && !row.countryCode().equals(CountryCodes.iso2(selectedCountry))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "COUNTRY_SCOPE_DENIED");
        }
    }

    public record AgencySelf(UUID id, String countryCode, String displayName, String stage, String approvalState) {
    }

    public record AgencyApplicationView(
            UUID id,
            String countryCode,
            String displayName,
            String legalName,
            String businessRegistration,
            String contactName,
            String contactEmail,
            String contactPhone,
            String website,
            String city,
            String stage,
            String approvalState,
            String origin,
            String supplementReason,
            boolean licenseDocumentSubmitted,
            boolean documentUploadAllowed) {
    }

    public record AgencyDraft(
            String countryCode,
            String displayName,
            String legalName,
            String businessRegistration,
            String contactName,
            String contactEmail,
            String contactPhone,
            String website,
            UUID assignedStaffUserId,
            UUID linkedUserId,
            String notes) {
    }
}
