package tech.arqyon.hireflow.jobs;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

public final class ApplicationDtos {

    private ApplicationDtos() {
    }

    public record AnswerRequest(
            @NotNull UUID questionId,
            @NotNull JsonNode value) {
    }

    public record ApplyRequest(
            @Size(max = 2000) String coverNote,
            UUID resumeId,
            @Size(max = 10) List<@Valid AnswerRequest> answers) {
    }

    public record StatusRequest(
            @NotBlank @Pattern(regexp =
                "viewed|shortlisted|interview|offer|hired|rejected")
            String status,
            @Size(max = 2000) String notePrivate) {
    }

    public record AnswerResponse(UUID questionId, JsonNode value) {

        static AnswerResponse from(ApplicationAnswer a) {
            return new AnswerResponse(a.getId().getQuestionId(),
                JsonValues.toNode(a.getValue()));
        }
    }

    public record EventResponse(
            String fromStatus, String toStatus, UUID actorId,
            Instant createdAt) {

        static EventResponse from(ApplicationEvent e) {
            return new EventResponse(e.getFromStatus(), e.getToStatus(),
                e.getActorId(), e.getCreatedAt());
        }
    }

    public record ApplicationResponse(
            UUID id, UUID jobId, UUID applicantId, UUID resumeId,
            String coverNote, String status, Instant createdAt,
            List<AnswerResponse> answers, List<EventResponse> events) {
    }
}
