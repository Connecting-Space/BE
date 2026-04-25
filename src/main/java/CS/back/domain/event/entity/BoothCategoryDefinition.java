package CS.back.domain.event.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serial;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BoothCategoryDefinition implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Column(name = "category_label", nullable = false, length = 120)
    private String label;

    /** #rgb / #rrggbb / #rrggbbaa (소문자 정규화). 없으면 null */
    @Column(name = "category_color", length = 32)
    private String colorHex;
}
