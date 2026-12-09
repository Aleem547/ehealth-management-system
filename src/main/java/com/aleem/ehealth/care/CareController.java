package com.aleem.ehealth.care;

import com.aleem.ehealth.security.AccessGuard;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/care")
public class CareController {

    private final AccessGuard accessGuard;
    private final CareService careService;

    public CareController(AccessGuard accessGuard, CareService careService) {
        this.accessGuard = accessGuard;
        this.careService = careService;
    }

    // The logged-in user is read here, on the request's own thread, before any model runs
    @PostMapping
    public CareResponse chat(@Valid @RequestBody CareRequest request) {
        return careService.handle(accessGuard.currentUser(), request);
    }
}
