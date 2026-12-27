package tech.arqyon.hireflow.profile;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class ProfileSectionDtos {

    private ProfileSectionDtos() {
    }

    public record ExperienceRequest(
            @NotBlank @Size(max = 160) String companyName,
            @NotBlank @Size(max = 160) String title,
            @Pattern(regexp = "full_time|part_time|contract|internship|freelance|volunteer")
            String employmentType,
            @Size(max = 120) String location,
            @NotNull LocalDate startDate,
            LocalDate endDate,
            @Size(max = 2000) String description) {
    }

    public record ExperienceResponse(
            UUID id, UUID companyId, String companyName, String title,
            String employmentType, String location, LocalDate startDate,
            LocalDate endDate, String description, short position) {

        static ExperienceResponse from(Experience e) {
            return new ExperienceResponse(e.getId(), e.getCompanyId(),
                e.getCompanyName(), e.getTitle(), e.getEmploymentType(),
                e.getLocation(), e.getStartDate(), e.getEndDate(),
                e.getDescription(), e.getPosition());
        }
    }

    public record EducationRequest(
            @NotBlank @Size(max = 200) String schoolName,
            @Size(max = 160) String degree,
            @Size(max = 160) String fieldOfStudy,
            @Min(1950) @Max(2100) Short startYear,
            @Min(1950) @Max(2100) Short endYear,
            @Size(max = 1000) String description) {
    }

    public record EducationResponse(
            UUID id, String schoolName, String degree, String fieldOfStudy,
            Short startYear, Short endYear, String description,
            short position) {

        static EducationResponse from(Education e) {
            return new EducationResponse(e.getId(), e.getSchoolName(),
                e.getDegree(), e.getFieldOfStudy(), e.getStartYear(),
                e.getEndYear(), e.getDescription(), e.getPosition());
        }
    }

    public record SkillsRequest(
            @NotNull @Size(max = 50) List<@NotBlank @Size(max = 80) String> skills) {
    }

    public record SkillResponse(UUID id, String name, short position) {
    }
}
