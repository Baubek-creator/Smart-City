package kz.shymkent.smartcity.audit.presentation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Browsers report blocked content here. Only a short, harmless form of the report is logged. */
@RestController
public class CspReportController {

    private static final Logger log = LoggerFactory.getLogger(CspReportController.class);

    @PostMapping(value = "/api/security/csp-report", consumes = {"application/csp-report", "application/reports+json"})
    @PreAuthorize("permitAll()")
    public ResponseEntity<Void> report(@RequestBody byte[] body) {
        String text = new String(body, 0, Math.min(body.length, 600), java.nio.charset.StandardCharsets.UTF_8);
        log.warn("CSP report: {}", text.replaceAll("[^\\p{Print}]", " "));
        return ResponseEntity.noContent().build();
    }
}
