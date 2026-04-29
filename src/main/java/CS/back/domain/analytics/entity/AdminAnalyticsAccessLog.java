package CS.back.domain.analytics.entity;

import CS.back.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "admin_analytics_access_log",
        indexes = {
            @Index(name = "idx_admin_access_member_created", columnList = "admin_member_id,created_at")
        })
public class AdminAnalyticsAccessLog extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "admin_member_id", nullable = false)
    private Long adminMemberId;

    @Column(name = "query_summary", length = 1000)
    private String querySummary;
}
