package CS.back.domain.evaluation.entity;

import CS.back.global.entity.BaseEntity;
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
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor
public class EvaluationItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    //어떤 심사표 소속인지
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "evaluation_template_id", nullable = false)
    private EvaluationTemplate evaluationTemplate;

    // 항목 이름 (창의성, 완성도 등)
    @Column(nullable = false, length = 100)
    private String name;

    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EvaluationItemType type;

    @Column(nullable = false)
    private boolean required;

    @Column(precision = 10, scale = 2)
    private BigDecimal minScore;

    @Column(precision = 10, scale = 2)
    private BigDecimal maxScore;

    @Column(nullable = false)
    private boolean allowDecimal;

    private Integer decimalPlaces;

    // == Boolean 타입용 == //
    private String booleanTrueLabel;
    private String booleanFalseLabel;

    // == 확장 == //

    @Column(precision = 10, scale = 2)
    private BigDecimal weight;

    @Column(nullable = false)
    private boolean active;

    public void updateItem(
            String name,
            String description,
            EvaluationItemType type,
            boolean required,
            BigDecimal minScore,
            BigDecimal maxScore,
            boolean allowDecimal,
            Integer decimalPlaces,
            String booleanTrueLabel,
            String booleanFalseLabel,
            BigDecimal weight,
            boolean active
    ) {
        this.name = name;
        this.description = description;
        this.type = type;
        this.required = required;
        this.minScore = minScore;
        this.maxScore = maxScore;
        this.allowDecimal = allowDecimal;
        this.decimalPlaces = decimalPlaces;
        this.booleanTrueLabel = booleanTrueLabel;
        this.booleanFalseLabel = booleanFalseLabel;
        this.weight = weight;
        this.active = active;
    }

    public EvaluationItem(
            EvaluationTemplate evaluationTemplate,
            String name,
            String description,
            EvaluationItemType type,
            boolean required,
            BigDecimal minScore,
            BigDecimal maxScore,
            boolean allowDecimal,
            Integer decimalPlaces,
            String booleanTrueLabel,
            String booleanFalseLabel,
            BigDecimal weight,
            boolean active
    ) {
        this.evaluationTemplate = evaluationTemplate;
        this.name = name;
        this.description = description;
        this.type = type;
        this.required = required;
        this.minScore = minScore;
        this.maxScore = maxScore;
        this.allowDecimal = allowDecimal;
        this.decimalPlaces = decimalPlaces;
        this.booleanTrueLabel = booleanTrueLabel;
        this.booleanFalseLabel = booleanFalseLabel;
        this.weight = weight;
        this.active = active;
    }
}
