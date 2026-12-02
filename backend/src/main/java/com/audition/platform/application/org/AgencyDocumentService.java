package com.audition.platform.application.org;

import com.audition.platform.application.org.JdbcCrmStore.AgencyRow;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 기획사 신청 서류(사업자등록증). 비공개 객체 저장소에만 두고 공개 URL 은 만들지 않는다.
 * 신청자 본인이 결정 전(대기·보완) 상태에서만 올리고, 보는 것은 같은 나라 국가 관리자·직원(배정)과 본사뿐이다.
 */
@Service
public class AgencyDocumentService {

    /** crm_agencies.business_license_document_url 에 남기는 비공개 객체 참조 접두사. */
    public static final String PRIVATE_PREFIX = "private:";
    public static final int MAX_BYTES = 10 * 1024 * 1024;
    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/webp", "webp",
            "application/pdf", "pdf");

    private final JdbcCrmStore crm;
    private final JdbcOrgStore org;
    private final OrgAccess access;
    private final ContractObjectStorage storage;

    public AgencyDocumentService(JdbcCrmStore crm, JdbcOrgStore org, OrgAccess access, ContractObjectStorage storage) {
        this.crm = crm;
        this.org = org;
        this.access = access;
        this.storage = storage;
    }

    @Transactional
    public void uploadOwn(byte[] body, String declaredType) {
        OrgAccess.Actor actor = access.requireUser();
        List<AgencyRow> rows = crm.findByLinkedUser(actor.id());
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "AGENCY_APPLICATION_NOT_FOUND");
        }
        AgencyRow row = rows.get(rows.size() - 1);
        if (!AgencyApproval.open(row.approvalState())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "AGENCY_APPLICATION_CLOSED");
        }
        if (body == null || body.length == 0 || body.length > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "DOCUMENT_SIZE_INVALID");
        }
        String mime = sniff(body);
        if (mime == null || (declaredType != null && !declaredType.isBlank()
                && EXTENSIONS.containsKey(declaredType.toLowerCase()) && !declaredType.equalsIgnoreCase(mime)
                && !(declaredType.equalsIgnoreCase("image/jpg") && "image/jpeg".equals(mime)))) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "DOCUMENT_TYPE_INVALID");
        }
        if (!storage.ready()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "STORAGE_UNAVAILABLE");
        }
        String key = "agency-documents/" + row.id() + "/" + UUID.randomUUID() + "." + EXTENSIONS.get(mime);
        storage.put(key, body, mime);
        crm.updateLicenseDocument(row.id(), PRIVATE_PREFIX + key);
        org.audit(UUID.randomUUID(), "AGENCY_DOCUMENT_UPLOADED", actor.id(), row.countryCode(), "CRM_AGENCY",
                row.id().toString(), mime + " " + body.length);
    }

    /** 검토자용 단기 링크. 외부 URL(예전 가입 데이터)은 그대로 돌려준다. */
    public Presign presignForReviewer(UUID agencyId) {
        AgencyRow row = crm.find(agencyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "AGENCY_NOT_FOUND"));
        OrgAccess.Actor actor = access.requireCountry(row.countryCode());
        access.requireAssignedAgency(actor, row.countryCode(), agencyId);
        String ref = row.businessLicenseDocumentUrl();
        if (ref == null || ref.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "DOCUMENT_NOT_FOUND");
        }
        if (!ref.startsWith(PRIVATE_PREFIX)) {
            return new Presign(ref, null);
        }
        if (!storage.ready()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "STORAGE_UNAVAILABLE");
        }
        String url = storage.presignGet(ref.substring(PRIVATE_PREFIX.length()), ContractObjectStorage.DOWNLOAD_TTL);
        org.audit(UUID.randomUUID(), "AGENCY_DOCUMENT_VIEWED", actor.id(), row.countryCode(), "CRM_AGENCY",
                agencyId.toString(), null);
        return new Presign(url, Instant.now().plus(ContractObjectStorage.DOWNLOAD_TTL));
    }

    public static boolean submitted(String ref) {
        return ref != null && !ref.isBlank();
    }

    /** 내용으로 형식을 판정한다(확장자·선언 타입만 믿지 않는다). */
    static String sniff(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "image/webp";
        }
        if (b.length >= 5 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F' && b[4] == '-') {
            return "application/pdf";
        }
        return null;
    }

    public record Presign(String url, Instant expiresAt) {
    }
}
