package CS.back.domain.booth.entity;

import CS.back.domain.board.entity.Board;
import CS.back.domain.event.entity.Event;
import CS.back.domain.member.entity.Member;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@NoArgsConstructor
@Entity
@Getter
@Setter
public class Booth extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "team_number")
    private String teamNumber;

    @Lob
    @Column(name = "description", nullable = false, columnDefinition = "LONGTEXT")
    private String description;

    @OneToMany(mappedBy = "booth", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC, id ASC")
    private List<BoothLink> links = new ArrayList<>();

    @Column(name = "titleImage")
    private String titleImage;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "booth_images", joinColumns = @JoinColumn(name = "booth_id"))
    @OrderColumn(name = "image_sort_order")
    @Column(name = "image_url")
    private List<String> imageUrls = new ArrayList<>();

    @Column(name = "category")
    private String category;

    /** 이벤트 수상팀 옵션 라벨(주최자 정의). 없으면 null */
    @Column(name = "award_team", length = 120)
    private String awardTeam;

    @Column(name = "viewCount")
    private Integer viewCount = 0;

    /** analytics BOOTH_VIEW 세션 집계(15초 burst + 30분) — 목록·상세 조회 시 재계산하지 않음 */
    @Column(name = "cooldown_view_count")
    private Long cooldownViewCount = 0L;

    /** true면 관리자 기준값 또는 analytics 백필값을 스케줄러가 덮어쓰지 않음 */
    @Column(name = "cooldown_view_count_backfilled", nullable = false)
    private Boolean cooldownViewCountBackfilled = false;

    @Column(name = "likesCount")
    private Integer likesCount = 0;

    @Column(name = "visitorsCount")
    private Integer visitorsCount = 0;

    @Column(name = "commentsCount")
    private Integer commentsCount = 0;

    // 한 부스는 여러 이벤트에 연결될 수 있음
    @ManyToMany(mappedBy = "booths", fetch = FetchType.LAZY)
    private Set<Event> events = new HashSet<>();

    // 소유자 필드 (nullable)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id", nullable = false)
    private Member owner;

    @Enumerated(EnumType.STRING)
    @Column(name = "claim_status", nullable = false, length = 20)
    private BoothClaimStatus claimStatus = BoothClaimStatus.CLAIMED;

    @OneToMany(mappedBy = "booth", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Board> boards = new ArrayList<>();

    public void addBoard(Board board) {
        boards.add(board);
        board.setBooth(this); // 양방향 동기화
    }

    public void removeBoard(Board board) {
        boards.remove(board);
        board.setBooth(null); // 양방향 동기화
    }

    public void addEvent(Event event) {
        events.add(event);
        if (!event.getBooths().contains(this)) {
            event.getBooths().add(this);
        }
    }

    public void removeEvent(Event event) {
        events.remove(event);
        event.getBooths().remove(this);
    }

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

}
