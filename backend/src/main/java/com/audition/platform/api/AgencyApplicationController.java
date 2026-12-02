package com.audition.platform.api;

import com.audition.platform.api.dto.ApiEnvelope;
import com.audition.platform.application.org.AgencyDocumentService;
import com.audition.platform.application.org.CrmService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

@RestController
@RequestMapping("/api/me/agency-application")
public class AgencyApplicationController {

    private final CrmService crm;
    private final AgencyDocumentService documents;

    public AgencyApplicationController(CrmService crm, AgencyDocumentService documents) {
        this.crm = crm;
        this.documents = documents;
    }

    @GetMapping
    public ApiEnvelope<CrmService.AgencyApplicationView> mine() {
        return ApiEnvelope.ok(crm.myApplication());
    }

    /** 본인 신청에 사업자등록증(JPEG·PNG·WEBP·PDF, 10MB)을 붙인다. 결정 전 상태에서만. */
    @PostMapping(value = "/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiEnvelope<CrmService.AgencyApplicationView> upload(@RequestParam("file") MultipartFile file) {
        try {
            documents.uploadOwn(file.getBytes(), file.getContentType());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "DOCUMENT_READ_FAILED");
        }
        return ApiEnvelope.ok(crm.myApplication());
    }
}
