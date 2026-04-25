package CS.back.domain.evaluation.dto;

import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import lombok.Getter;

@Getter
public class EvaluationResponseRequestDto {

    @NotNull
    private Long itemId;

    private BigDecimal scoreValue;
    private Boolean booleanValue;
    private String textValue;
}
