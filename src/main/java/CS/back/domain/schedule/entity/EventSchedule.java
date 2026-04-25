package CS.back.domain.schedule.entity;

import CS.back.domain.event.entity.Event;
import CS.back.domain.schedule.dto.EventScheduleRequestDto;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@NoArgsConstructor
@Getter
@Table(
        name = "event_schedule",
        indexes = {
                @Index(name = "idx_event_schedule_event", columnList = "event_id"),
                @Index(name = "idx_event_schedule_start_time", columnList = "start_time"),
        }
)
public class EventSchedule extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    private String category;

    private String title;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private String location;

    /** 카드 배경색(예: #RRGGBB). null이면 클라이언트에서 기본 팔레트로 표시 */
    @Column(length = 32)
    private String cardBackgroundColor;

    @Column(nullable = false)
    private Integer displayOrder;

    @Column(nullable = false)
    private boolean notificationEnabled;

    private Integer notificationMinutesBefore;

    public EventSchedule(Event event, String category, String title, LocalDateTime startTime, LocalDateTime endTime, String location, String cardBackgroundColor, int displayOrder, boolean notificationEnabled, Integer notificationMinutesBefore) {
        this.event = event;
        this.category = category;
        this.title = title;
        this.startTime = startTime;
        this.endTime = endTime;
        this.location = location;
        this.cardBackgroundColor = cardBackgroundColor;
        this.displayOrder = displayOrder;
        this.notificationEnabled = notificationEnabled;
        this.notificationMinutesBefore = notificationMinutesBefore;
    }

    public void updateEventSchedule(EventScheduleRequestDto requestDto) {
        this.category = requestDto.getCategory();
        this.title = requestDto.getTitle();
        this.startTime = requestDto.getStartTime();
        this.endTime = requestDto.getEndTime();
        this.location = requestDto.getLocation();
        this.cardBackgroundColor = requestDto.getCardBackgroundColor();
        this.notificationEnabled = requestDto.getNotificationEnabled();
        this.notificationMinutesBefore = requestDto.getNotificationMinutesBefore();
    }

    public void updateDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }
}
