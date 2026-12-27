package tech.arqyon.hireflow.config;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Serves the hand-written OpenAPI document. The same file lives at
 * docs/api/openapi.yaml in the repo; keep both copies in step.
 */
@RestController
public class OpenApiController {

    @GetMapping(value = "/api/v1/openapi.yaml",
        produces = "text/yaml")
    ResponseEntity<Resource> openApi() {
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType("text/yaml"))
            .body(new ClassPathResource("openapi.yaml"));
    }
}
