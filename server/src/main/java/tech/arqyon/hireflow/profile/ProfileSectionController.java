package tech.arqyon.hireflow.profile;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.EducationRequest;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.EducationResponse;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.ExperienceRequest;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.ExperienceResponse;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.SkillResponse;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.SkillsRequest;

@RestController
@RequestMapping("/api/v1/me")
public class ProfileSectionController {

    private final ProfileSectionService service;

    public ProfileSectionController(ProfileSectionService service) {
        this.service = service;
    }

    @GetMapping("/experiences")
    List<ExperienceResponse> experiences(@AuthenticationPrincipal Jwt jwt) {
        return service.listExperiences(userId(jwt));
    }

    @PostMapping("/experiences")
    @ResponseStatus(HttpStatus.CREATED)
    ExperienceResponse addExperience(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ExperienceRequest request) {
        return service.addExperience(userId(jwt), request);
    }

    @PutMapping("/experiences/{id}")
    ExperienceResponse updateExperience(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody ExperienceRequest request) {
        return service.updateExperience(userId(jwt), id, request);
    }

    @DeleteMapping("/experiences/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteExperience(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.deleteExperience(userId(jwt), id);
    }

    @GetMapping("/educations")
    List<EducationResponse> educations(@AuthenticationPrincipal Jwt jwt) {
        return service.listEducations(userId(jwt));
    }

    @PostMapping("/educations")
    @ResponseStatus(HttpStatus.CREATED)
    EducationResponse addEducation(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody EducationRequest request) {
        return service.addEducation(userId(jwt), request);
    }

    @PutMapping("/educations/{id}")
    EducationResponse updateEducation(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody EducationRequest request) {
        return service.updateEducation(userId(jwt), id, request);
    }

    @DeleteMapping("/educations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteEducation(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.deleteEducation(userId(jwt), id);
    }

    @GetMapping("/skills")
    List<SkillResponse> skills(@AuthenticationPrincipal Jwt jwt) {
        return service.listSkills(userId(jwt));
    }

    @PutMapping("/skills")
    List<SkillResponse> replaceSkills(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SkillsRequest request) {
        return service.replaceSkills(userId(jwt), request);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
