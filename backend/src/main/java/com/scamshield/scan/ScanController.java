package com.scamshield.scan;

import com.scamshield.scan.ScanDtos.CreateScanRequest;
import com.scamshield.scan.ScanDtos.PageResponse;
import com.scamshield.scan.ScanDtos.ScanResponse;
import com.scamshield.security.UserPrincipal;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/scans")
public class ScanController {

    private final ScanService scanService;

    public ScanController(ScanService scanService) {
        this.scanService = scanService;
    }

    @PostMapping
    public ResponseEntity<ScanResponse> createScan(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateScanRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(scanService.createScan(principal.getId(), request));
    }

    @GetMapping
    public ResponseEntity<PageResponse<ScanResponse>> listScans(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String verdict
    ) {
        return ResponseEntity.ok(scanService.listUserScans(principal.getId(), page, size, verdict));
    }

    @GetMapping("/{scanId}")
    public ResponseEntity<ScanResponse> getScan(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID scanId
    ) {
        return ResponseEntity.ok(scanService.getUserScan(principal.getId(), scanId));
    }

    @DeleteMapping("/{scanId}")
    public ResponseEntity<Void> deleteScan(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable UUID scanId
    ) {
        scanService.deleteUserScan(principal.getId(), scanId);
        return ResponseEntity.noContent().build();
    }
}
