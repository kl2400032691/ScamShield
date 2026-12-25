package com.scamshield.scan;

import com.scamshield.common.ApiException;
import com.scamshield.scan.ScanDtos.CreateScanRequest;
import com.scamshield.scan.ScanDtos.PageResponse;
import com.scamshield.scan.ScanDtos.ScanResponse;
import com.scamshield.security.UserPrincipal;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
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
import org.springframework.web.multipart.MultipartFile;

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

    @PostMapping(value = "/screenshot", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ScanResponse> createScreenshotScan(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "language", required = false) String language
    ) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Choose a screenshot to analyze.");
        }
        try {
            return ResponseEntity.status(HttpStatus.CREATED).body(
                    scanService.createScreenshotScan(
                            principal.getId(),
                            file.getBytes(),
                            file.getOriginalFilename(),
                            file.getContentType(),
                            language
                    )
            );
        } catch (IOException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Could not read the uploaded screenshot.");
        }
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
