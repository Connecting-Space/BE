package CS.back.domain.evaluation.dto;

import CS.back.domain.evaluation.entity.EvaluationItemType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class EvaluationItemCreateRequestDto {

    @NotBlank
    @Size(max = 100)
    private String name;

    @Size(max = 500)
    private String description;

    @NotNull
    private EvaluationItemType type;

    private boolean required;

    private BigDecimal minScore;
    private BigDecimal maxScore;
    private boolean allowDecimal;
    private Integer decimalPlaces;

    @Size(max = 50)
    private String booleanTrueLabel;
    @Size(max = 50)
    private String booleanFalseLabel;

    private BigDecimal weight;
    private boolean active;

}
