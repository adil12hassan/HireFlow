package tech.arqyon.hireflow.network;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.network.NetworkDtos.BlockResponse;
import tech.arqyon.hireflow.network.NetworkDtos.CreateReportRequest;
import tech.arqyon.hireflow.network.NetworkDtos.PageResponse;
import tech.arqyon.hireflow.network.NetworkDtos.ProfileSummary;
import tech.arqyon.hireflow.network.NetworkDtos.ReportResponse;

/** Blocks and reports. Blocking is idempotent: 201 first, 200 after. */
@RestController
public class SafetyController {

    private final BlockService blockService;
    private final ReportService reportService;

    public SafetyController(BlockService blockService,
                            ReportService reportService) {
        this.blockService = blockService;
        this.reportService = reportService;
    }

    @PostMapping("/api/v1/blocks/{profileId}")
    ResponseEntity<BlockResponse> block(@AuthenticationPrincipal Jwt jwt,
                                        @PathVariable UUID profileId) {
        BlockService.BlockResult result =
            blockService.block(userId(jwt), profileId);
        return ResponseEntity
            .status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
            .body(result.block());
    }

    @DeleteMapping("/api/v1/blocks/{profileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unblock(@AuthenticationPrincipal Jwt jwt,
                 @PathVariable UUID profileId) {
        blockService.unblock(userId(jwt), profileId);
    }

    @GetMapping("/api/v1/me/blocks")
    List<ProfileSummary> myBlocks(@AuthenticationPrincipal Jwt jwt) {
        return blockService.myBlocks(userId(jwt));
    }

    @PostMapping("/api/v1/reports")
    @ResponseStatus(HttpStatus.CREATED)
    ReportResponse report(@AuthenticationPrincipal Jwt jwt,
                          @Valid @RequestBody CreateReportRequest request) {
        return reportService.create(userId(jwt), request);
    }

    @GetMapping("/api/v1/me/reports")
    PageResponse<ReportResponse> myReports(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return reportService.myReports(userId(jwt), page, size);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
