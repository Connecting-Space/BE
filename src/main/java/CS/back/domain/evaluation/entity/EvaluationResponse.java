package CS.back.domain.evaluation.entity;

import CS.back.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
public class EvaluationResponse extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluation_id", nullable = false)
    private Evaluation evaluation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluation_item_id", nullable = false)
    private EvaluationItem evaluationItem;

    // 값 영역

    //SCORE 타입
    @Column(precision = 10, scale = 2)
    private BigDecimal scoreValue;

    private Boolean booleanValue;

    @Column(length = 2000)
    private String textValue;

    public EvaluationResponse(Evaluation evaluation, EvaluationItem evaluationItem, BigDecimal scoreValue, Boolean booleanValue, String textValue) {
        this.evaluation = evaluation;
        this.evaluationItem = evaluationItem;
        this.scoreValue = scoreValue;
        this.booleanValue = booleanValue;
        this.textValue = textValue;
    }

    public void updateResponse(Evaluation evaluation, EvaluationItem evaluationItem, BigDecimal scoreValue) {
        this.evaluation = evaluation;
        this.evaluationItem = evaluationItem;
        this.scoreValue = scoreValue;
    }
}
