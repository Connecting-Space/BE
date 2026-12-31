package CS.back.domain.analytics.entity;

import CS.back.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(
        name = "analytics_log",
        indexes = {
            @Index(name = "idx_analytics_event_action", columnList = "event_id,action_type"),
            @Index(name = "idx_analytics_booth_action", columnList = "booth_id,action_type"),
            @Index(name = "idx_analytics_actor_key", columnList = "actor_key")
        })
public class AnalyticsLog extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id")
    private Long eventId;

    @Column(name = "booth_id")
    private Long boothId;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 40)
    private AnalyticsActionType actionType;

    @Column(name = "member_id")
    private Long memberId;

    @Column(name = "visitor_uuid", length = 100)
    private String visitorUuid;

    @Column(name = "actor_key", nullable = false, length = 130)
    private String actorKey;

    @Column(name = "target_key", length = 255)
    private String targetKey;

    /** 접속 IP (X-Forwarded-For / X-Real-IP / RemoteAddr) */
    @Column(name = "client_ip", length = 45)
    private String clientIp;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_type", length = 20)
    private AnalyticsDeviceType deviceType;

    @Transient
    @Setter(AccessLevel.NONE)
    private LocalDateTime occurredAt;

    public void recordOccurrence(LocalDateTime occurredAt) {
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt is required");
        setCreatedAt(occurredAt);
    }

    /** AuditingEntityListener 호출 뒤 DB 저장 시각 대신 원래 접수 시각을 복원한다. */
    @PrePersist
    private void preserveOccurrenceTime() {
        if (occurredAt != null) {
            setCreatedAt(occurredAt);
        }
    }
}
