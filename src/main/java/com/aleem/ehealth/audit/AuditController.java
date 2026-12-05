package com.aleem.ehealth.audit;

import com.aleem.ehealth.common.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audit")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    // GET /api/audit                -> everything, newest first
    // GET /api/audit?patientId=2    -> who has looked at patient 2
    @GetMapping
    public PageResponse<AuditEntryResponse> list(
            @RequestParam(required = false) Long patientId,
            @PageableDefault(size = 50) Pageable pageable) {
        return PageResponse.from(auditService.list(patientId, pageable), AuditEntryResponse::from);
    }
}