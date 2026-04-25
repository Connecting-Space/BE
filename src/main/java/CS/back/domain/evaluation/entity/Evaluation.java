package CS.back.domain.evaluation.entity;

import CS.back.domain.event.entity.Event;
import CS.back.domain.member.entity.Member;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
public class Evaluation extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluation_template_id", nullable = false)
    private EvaluationTemplate evaluationTemplate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judge_member_id", nullable = false)
    private Member judgeMember;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EvaluationTargetType targetType;

    @Column(nullable = false)
    private Long targetId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EvaluationStatus evaluationStatus;

    @Column(precision = 12, scale = 2)
    private BigDecimal totalScore;

    @Column(length = 2000)
    private String overallComment;

    @OneToMany(mappedBy = "evaluation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EvaluationResponse> responses = new ArrayList<>();

    public Evaluation(Event event, EvaluationTemplate evaluationTemplate, Member judgeMember, EvaluationTargetType targetType, Long targetId, EvaluationStatus evaluationStatus) {
        this.event = event;
        this.evaluationTemplate = evaluationTemplate;
        this.judgeMember = judgeMember;
        this.targetType = targetType;
        this.targetId = targetId;
        this.evaluationStatus = evaluationStatus;
    }

    public void updateStatus(EvaluationStatus evaluationStatus) {
        this.evaluationStatus = evaluationStatus;
    }

    public void updateTotalScore(BigDecimal totalScore) {
        this.totalScore = totalScore;
    }

    public void updateOverallComment(String overallComment) {
        this.overallComment = overallComment;
    }

    public void addResponse(EvaluationResponse response) {
        responses.add(response);
    }
}
