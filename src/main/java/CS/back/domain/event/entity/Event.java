package CS.back.domain.event.entity;

import CS.back.domain.board.entity.Board;
import CS.back.domain.booth.entity.Booth;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.OrderColumn;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Getter
@Setter
@SuperBuilder
@NoArgsConstructor
public class Event extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", nullable = false, length = 2000)
    private String description;

    @Builder.Default
    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Board> boards = new ArrayList<>();

    @Builder.Default
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
            name = "event_booth",
            joinColumns = @JoinColumn(name = "event_id"),
            inverseJoinColumns = @JoinColumn(name = "booth_id")
    )
    private Set<Booth> booths = new HashSet<>();

    // EventRole 연관관계
    @Builder.Default
    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<EventRole> eventRoles = new ArrayList<>();

    @Column(name = "titleImage")
    private String titleImage;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "event_images", joinColumns = @JoinColumn(name = "event_id"))
    @Column(name = "image_url")
    private List<String> imageUrls = new ArrayList<>();

    /**
     * 주최자가 정의한 부스 카테고리(라벨·표시 색). 승인·초대·배치도 빈 칸 분류에 사용.
     */
    @Builder.Default
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "event_booth_categories", joinColumns = @JoinColumn(name = "event_id"))
    @OrderColumn(name = "sort_order")
    private List<BoothCategoryDefinition> boothCategories = new ArrayList<>();

    /**
     * 주최자가 정의한 수상팀 옵션(라벨·표시 색). 부스 수상 지정·목록 필터에 사용.
     */
    @Builder.Default
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "event_award_teams", joinColumns = @JoinColumn(name = "event_id"))
    @OrderColumn(name = "sort_order")
    private List<BoothCategoryDefinition> awardTeams = new ArrayList<>();

    @Column(name = "startDate", nullable = false)
    private LocalDateTime startDate;

    @Column(name = "endDate", nullable = false)
    private LocalDateTime endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "location", nullable = false)
    private String location;

    @Column(name = "mapLayout", columnDefinition = "TEXT")
    private String mapLayout;

    @Builder.Default
    @Column(name = "viewCount")
    private Integer viewCount = 0;

    @Builder.Default
    @Column(name = "likesCount")
    private Integer likesCount = 0;

    @Builder.Default
    @Column(name = "sharesCount")
    private Integer sharesCount = 0;

    @Builder.Default
    @Column(name = "visitorsCount")
    private Integer visitorsCount = 0;

    /** analytics 세션 집계 기준 조회수 — GET은 읽기 전용, {@link CS.back.domain.event.service.EventCooldownViewSyncScheduler}가 동기화 */
    @Builder.Default
    @Column(name = "cooldown_view_count")
    private Long cooldownViewCount = 0L;

    /** true면 cooldown_view_count가 analytics 전체 집계로 한 번 이상 동기화됨 */
    @Builder.Default
    @Column(name = "cooldown_view_count_backfilled", nullable = false)
    private Boolean cooldownViewCountBackfilled = false;

    @Builder.Default
    @Column(name = "commentsCount")
    private Integer commentsCount = 0;

    /**
     * true면 공개 「승인 요청」 참가 경로를 막고, 빈 칸 초대 링크 등으로만 부스 운영자를 받습니다.
     */
    @Builder.Default
    @Column(name = "invite_only", nullable = false)
    private Boolean inviteOnly = false;

    /**
     * 관리자 비공개 처리 플래그. false면 일반 사용자 목록/상세에서 노출되지 않습니다.
     */
    @Builder.Default
    @Column(name = "is_public", nullable = false)
    private Boolean isPublic = true;

    public void increaseVisitorsCount() {
        if (this.visitorsCount == null) {
            this.visitorsCount = 0;
        }
        this.visitorsCount++;
    }

    public void increaseCommentsCount() {
        if (this.commentsCount == null) {
            this.commentsCount = 0;
        }
        this.commentsCount++;
    }

    public void decreaseCommentsCount() {
        if (this.commentsCount != null && this.commentsCount > 0) {
            this.commentsCount--;
        }
    }

    public void increaseLikesCount() {
        if (this.likesCount == null) {
            this.likesCount = 0;
        }
        this.likesCount++;
    }

    public void decreaseLikesCount() {
        if (this.likesCount != null && this.likesCount > 0) {
            this.likesCount--;
        }
    }

    public void increaseSharesCount() {
        if (this.sharesCount == null) {
            this.sharesCount = 0;
        }
        this.sharesCount++;
    }

    public void addBoard(Board board) {
        boards.add(board);
        board.setEvent(this); // 양방향 동기화
    }

    public void removeBoard(Board board) {
        boards.remove(board);
        board.setEvent(null); // 소유쪽도 해제
    }

    public void addBooth(Booth booth) {
        booths.add(booth);
        if (!booth.getEvents().contains(this)) {
            booth.getEvents().add(this);
        }
    }

    public void removeBooth(Booth booth) {
        booths.remove(booth);
        booth.getEvents().remove(this); // 소유쪽도 해제
    }

    // EventRole 헬퍼
    public void addEventRole(EventRole eventRole) {
        eventRoles.add(eventRole);
        eventRole.setEvent(this);
    }

    public void removeEventRole(EventRole eventRole) {
        eventRoles.remove(eventRole);
        eventRole.setEvent(null);
    }
}
