package CS.back.domain.evaluation.dto;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EvaluationResponseDetailDto {

    private Long responseId;
    private Long itemId;
    private String itemName;
    private BigDecimal scoreValue;
    private Boolean booleanValue;
    private String textValue;
}
