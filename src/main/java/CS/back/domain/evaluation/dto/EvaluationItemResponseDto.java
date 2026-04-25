package CS.back.domain.evaluation.dto;

import CS.back.domain.evaluation.entity.EvaluationItemType;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EvaluationItemResponseDto {

    private Long itemId;
    private Long templateId;
    private String name;
    private String description;
    private EvaluationItemType type;
    private boolean required;
    private BigDecimal minScore;
    private BigDecimal maxScore;
    private boolean allowDecimal;
    private Integer decimalPlaces;
    private String booleanTrueLabel;
    private String booleanFalseLabel;
    private BigDecimal weight;
    private boolean active;
}
