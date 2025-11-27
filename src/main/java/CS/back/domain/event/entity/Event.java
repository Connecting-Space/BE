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
import jakarta.persistence.OneToMany;
import java.util.ArrayList;
import java.util.List;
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

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Board> boards = new ArrayList<>();

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Booth> booths = new ArrayList<>();

    // EventRole 연관관계
    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<EventRole> eventRoles = new ArrayList<>();

    @Column(name = "titleImage")
    private String titleImage;

    @Column(name = "startDate", nullable = false)
    private String startDate;

    @Column(name = "endDate", nullable = false)
    private String endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private Status status;

    @Column(name = "location", nullable = false)
    private String location;

    @Column(name = "mapLayout", columnDefinition = "TEXT")
    private String mapLayout;

    @Column(name = "viewCount")
    private Integer viewCount = 0;

    @Column(name = "likesCount")
    private Integer likesCount = 0;

    @Column(name = "sharesCount")
    private Integer sharesCount = 0;

    @Column(name = "visitorsCount")
    private Integer visitorsCount = 0;

    @Column(name = "commentsCount")
    private Integer commentsCount = 0;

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
        booth.setEvent(this); // 양방향 동기화
    }

    public void removeBooth(Booth booth) {
        booths.remove(booth);
        booth.setEvent(null); // 소유쪽도 해제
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
