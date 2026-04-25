package CS.back.domain.evaluation.entity;

import CS.back.domain.event.entity.Event;
import CS.back.domain.member.entity.Member;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
@Table(
        name = "evaluation_assignment",
        indexes = {
                @Index(name = "idx_eval_assignment_event", columnList = "event_id"),
                @Index(name = "idx_eval_assignment_judge", columnList = "judge_member_id"),
                @Index(name = "idx_eval_assignment_target", columnList = "target_type,target_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_eval_assignment_event_judge_template_target",
                        columnNames = {
                                "event_id",
                                "judge_member_id",
                                "evaluation_template_id",
                                "target_type",
                                "target_id"
                        }
                )
        }
)
public class EvaluationAssignment extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 어떤 이벤트에서의 할당인지
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    // 어떤 심사표 기준으로 평가할지
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluation_template_id", nullable = false)
    private EvaluationTemplate evaluationTemplate;

    // 어떤 심사위원에게 할당되었는지
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judge_member_id", nullable = false)
    private Member judgeMember;

    // 평가 대상 종류 (부스, 팀, 참가자 등)
    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 30)
    private EvaluationTargetType targetType;

    // 평가 대상 ID
    @Column(name = "target_id", nullable = false)
    private Long targetId;

    // 현재 활성화된 할당인지
    @Column(nullable = false)
    private boolean active;

    public EvaluationAssignment(
            Event event,
            EvaluationTemplate evaluationTemplate,
            Member judgeMember,
            EvaluationTargetType targetType,
            Long targetId,
            boolean active
    ) {
        this.event = event;
        this.evaluationTemplate = evaluationTemplate;
        this.judgeMember = judgeMember;
        this.targetType = targetType;
        this.targetId = targetId;
        this.active = active;
    }

    public void updateActive(boolean active) {
        this.active = active;
    }
}
