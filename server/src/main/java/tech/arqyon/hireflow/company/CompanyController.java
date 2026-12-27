package tech.arqyon.hireflow.company;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.company.CompanyDtos.AddMemberRequest;
import tech.arqyon.hireflow.company.CompanyDtos.CompanyResponse;
import tech.arqyon.hireflow.company.CompanyDtos.CreateCompanyRequest;
import tech.arqyon.hireflow.company.CompanyDtos.MemberResponse;
import tech.arqyon.hireflow.company.CompanyDtos.MyCompanyResponse;
import tech.arqyon.hireflow.company.CompanyDtos.UpdateCompanyRequest;
import tech.arqyon.hireflow.company.CompanyDtos.UpdateMemberRequest;

/** Company pages and membership. Ownership comes from the JWT subject. */
@RestController
public class CompanyController {

    private final CompanyService service;

    public CompanyController(CompanyService service) {
        this.service = service;
    }

    @PostMapping("/api/v1/companies")
    @ResponseStatus(HttpStatus.CREATED)
    CompanyResponse create(@AuthenticationPrincipal Jwt jwt,
                           @Valid @RequestBody CreateCompanyRequest request) {
        return service.create(userId(jwt), request);
    }

    @GetMapping("/api/v1/public/companies/{slug}")
    CompanyResponse publicCompany(@PathVariable String slug) {
        return service.publicCompany(slug);
    }

    @PatchMapping("/api/v1/companies/{id}")
    CompanyResponse update(@AuthenticationPrincipal Jwt jwt,
                           @PathVariable UUID id,
                           @Valid @RequestBody UpdateCompanyRequest request) {
        return service.update(userId(jwt), id, request);
    }

    @GetMapping("/api/v1/me/companies")
    List<MyCompanyResponse> myCompanies(@AuthenticationPrincipal Jwt jwt) {
        return service.myCompanies(userId(jwt));
    }

    @PostMapping("/api/v1/companies/{id}/members")
    @ResponseStatus(HttpStatus.CREATED)
    MemberResponse addMember(@AuthenticationPrincipal Jwt jwt,
                             @PathVariable UUID id,
                             @Valid @RequestBody AddMemberRequest request) {
        return service.addMember(userId(jwt), id, request);
    }

    @PatchMapping("/api/v1/companies/{id}/members/{profileId}")
    MemberResponse updateMember(@AuthenticationPrincipal Jwt jwt,
                                @PathVariable UUID id,
                                @PathVariable UUID profileId,
                                @Valid @RequestBody
                                UpdateMemberRequest request) {
        return service.updateMember(userId(jwt), id, profileId, request);
    }

    @DeleteMapping("/api/v1/companies/{id}/members/{profileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeMember(@AuthenticationPrincipal Jwt jwt,
                      @PathVariable UUID id,
                      @PathVariable UUID profileId) {
        service.removeMember(userId(jwt), id, profileId);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
