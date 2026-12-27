package tech.arqyon.hireflow.jobs;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "job_questions")
public class JobQuestion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(nullable = false, length = 300)
    private String prompt;

    @Column(nullable = false)
    private String kind;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String options;

    @Column(name = "must_have", nullable = false)
    private boolean mustHave = false;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String expected;

    @Column(nullable = false)
    private short position = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected JobQuestion() {
    }

    public JobQuestion(UUID jobId, String prompt, String kind,
                       String options, boolean mustHave, String expected,
                       short position) {
        this.jobId = jobId;
        this.prompt = prompt;
        this.kind = kind;
        this.options = options;
        this.mustHave = mustHave;
        this.expected = expected;
        this.position = position;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getJobId() { return jobId; }
    public String getPrompt() { return prompt; }
    public String getKind() { return kind; }
    public String getOptions() { return options; }
    public boolean isMustHave() { return mustHave; }
    public String getExpected() { return expected; }
    public short getPosition() { return position; }
}
