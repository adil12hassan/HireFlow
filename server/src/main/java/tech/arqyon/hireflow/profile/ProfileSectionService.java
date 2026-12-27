package tech.arqyon.hireflow.profile;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tech.arqyon.hireflow.common.ApiException;
import tech.arqyon.hireflow.identity.ProfileRepository;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.EducationRequest;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.EducationResponse;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.ExperienceRequest;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.ExperienceResponse;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.SkillResponse;
import tech.arqyon.hireflow.profile.ProfileSectionDtos.SkillsRequest;

/**
 * Profile sections. Every write is scoped to the caller's own profile;
 * another person's section id answers 404, never 403, so existence of
 * private rows is not revealed.
 */
@Service
public class ProfileSectionService {

    private final ProfileRepository profiles;
    private final ExperienceRepository experiences;
    private final EducationRepository educations;
    private final SkillRepository skills;
    private final ProfileSkillRepository profileSkills;

    public ProfileSectionService(
            ProfileRepository profiles,
            ExperienceRepository experiences,
            EducationRepository educations,
            SkillRepository skills,
            ProfileSkillRepository profileSkills) {
        this.profiles = profiles;
        this.experiences = experiences;
        this.educations = educations;
        this.skills = skills;
        this.profileSkills = profileSkills;
    }

    @Transactional(readOnly = true)
    public List<ExperienceResponse> listExperiences(UUID userId) {
        requireProfile(userId);
        return experiences
            .findByProfileIdOrderByPositionAscStartDateDesc(userId)
            .stream().map(ExperienceResponse::from).toList();
    }

    @Transactional
    public ExperienceResponse addExperience(
            UUID userId, ExperienceRequest request) {
        requireProfile(userId);
        checkDates(request);
        Experience experience = new Experience(userId,
            request.companyName().trim(), request.title().trim(),
            request.startDate());
        apply(experience, request);
        return ExperienceResponse.from(experiences.save(experience));
    }

    @Transactional
    public ExperienceResponse updateExperience(
            UUID userId, UUID id, ExperienceRequest request) {
        checkDates(request);
        Experience experience = experiences.findByIdAndProfileId(id, userId)
            .orElseThrow(() -> ApiException.notFound("Experience"));
        experience.setCompanyName(request.companyName().trim());
        experience.setTitle(request.title().trim());
        experience.setStartDate(request.startDate());
        apply(experience, request);
        return ExperienceResponse.from(experiences.save(experience));
    }

    @Transactional
    public void deleteExperience(UUID userId, UUID id) {
        Experience experience = experiences.findByIdAndProfileId(id, userId)
            .orElseThrow(() -> ApiException.notFound("Experience"));
        experiences.delete(experience);
    }

    @Transactional(readOnly = true)
    public List<EducationResponse> listEducations(UUID userId) {
        requireProfile(userId);
        return educations.findByProfileIdOrderByPositionAsc(userId)
            .stream().map(EducationResponse::from).toList();
    }

    @Transactional
    public EducationResponse addEducation(
            UUID userId, EducationRequest request) {
        requireProfile(userId);
        checkYears(request);
        Education education =
            new Education(userId, request.schoolName().trim());
        apply(education, request);
        return EducationResponse.from(educations.save(education));
    }

    @Transactional
    public EducationResponse updateEducation(
            UUID userId, UUID id, EducationRequest request) {
        checkYears(request);
        Education education = educations.findByIdAndProfileId(id, userId)
            .orElseThrow(() -> ApiException.notFound("Education"));
        education.setSchoolName(request.schoolName().trim());
        apply(education, request);
        return EducationResponse.from(educations.save(education));
    }

    @Transactional
    public void deleteEducation(UUID userId, UUID id) {
        Education education = educations.findByIdAndProfileId(id, userId)
            .orElseThrow(() -> ApiException.notFound("Education"));
        educations.delete(education);
    }

    @Transactional(readOnly = true)
    public List<SkillResponse> listSkills(UUID userId) {
        requireProfile(userId);
        List<SkillResponse> result = new ArrayList<>();
        for (ProfileSkill link :
                profileSkills.findByIdProfileIdOrderByPositionAsc(userId)) {
            skills.findById(link.getId().getSkillId()).ifPresent(skill ->
                result.add(new SkillResponse(
                    skill.getId(), skill.getName(), link.getPosition())));
        }
        return result;
    }

    /** Replaces the whole skill list in one transaction. */
    @Transactional
    public List<SkillResponse> replaceSkills(
            UUID userId, SkillsRequest request) {
        requireProfile(userId);
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (String raw : request.skills()) {
            String name = raw.trim();
            if (!name.isEmpty()) {
                names.add(name);
            }
        }
        profileSkills.deleteByIdProfileId(userId);
        profileSkills.flush();
        List<SkillResponse> result = new ArrayList<>();
        short position = 0;
        for (String name : names) {
            Skill skill = skills.findByNameIgnoreCase(name)
                .orElseGet(() -> skills.save(new Skill(name)));
            profileSkills.save(new ProfileSkill(userId, skill.getId(), position));
            result.add(new SkillResponse(skill.getId(), skill.getName(), position));
            position++;
        }
        return result;
    }

    private void apply(Experience experience, ExperienceRequest request) {
        experience.setEmploymentType(request.employmentType());
        experience.setLocation(blankToNull(request.location()));
        experience.setEndDate(request.endDate());
        experience.setDescription(blankToNull(request.description()));
    }

    private void apply(Education education, EducationRequest request) {
        education.setDegree(blankToNull(request.degree()));
        education.setFieldOfStudy(blankToNull(request.fieldOfStudy()));
        education.setStartYear(request.startYear());
        education.setEndYear(request.endYear());
        education.setDescription(blankToNull(request.description()));
    }

    private void checkDates(ExperienceRequest request) {
        if (request.endDate() != null
                && request.endDate().isBefore(request.startDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "invalid_dates", "End date cannot be before start date.");
        }
    }

    private void checkYears(EducationRequest request) {
        if (request.startYear() != null && request.endYear() != null
                && request.endYear() < request.startYear()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                "invalid_dates", "End year cannot be before start year.");
        }
    }

    private void requireProfile(UUID userId) {
        if (!profiles.existsById(userId)) {
            throw ApiException.notFound("Profile");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
