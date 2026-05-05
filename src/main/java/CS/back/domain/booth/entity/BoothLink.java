package CS.back.domain.booth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class BoothLink {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booth_id", nullable = false)
    private Booth booth;

    // 사용자가 입력한 타입(라벨) 그대로: "유튜브", "웹사이트", "인스타" 등
    @Column(nullable = false, length = 30)
    private String label;

    @Column(nullable = false, length = 2048)
    private String url;

    // 정렬을 위해(선택)
    private Integer sortOrder;
}
