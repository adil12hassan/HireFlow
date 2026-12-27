package tech.arqyon.hireflow.jobs;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "application_answers")
public class ApplicationAnswer {

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "application_id")
        private UUID applicationId;

        @Column(name = "question_id")
        private UUID questionId;

        protected Id() {
        }

        public Id(UUID applicationId, UUID questionId) {
            this.applicationId = applicationId;
            this.questionId = questionId;
        }

        public UUID getApplicationId() { return applicationId; }
        public UUID getQuestionId() { return questionId; }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Id id)) {
                return false;
            }
            return Objects.equals(applicationId, id.applicationId)
                && Objects.equals(questionId, id.questionId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(applicationId, questionId);
        }
    }

    @EmbeddedId
    private Id id;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private String value;

    protected ApplicationAnswer() {
    }

    public ApplicationAnswer(UUID applicationId, UUID questionId,
                             String value) {
        this.id = new Id(applicationId, questionId);
        this.value = value;
    }

    public Id getId() { return id; }
    public String getValue() { return value; }
}
