package CS.back.domain.booth.entity;

import CS.back.domain.board.entity.Board;
import CS.back.domain.event.entity.Event;
import CS.back.global.entity.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import java.util.ArrayList;
import java.util.List;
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

    @Column(name = "description", nullable = false, length = 2000)
    private String description;

    @Column(name = "titleImage")
    private String titleImage;

    @Column(name = "category")
    private String category;

    @Column(name = "viewCount")
    private Integer viewCount = 0;

    @Column(name = "likesCount")
    private Integer likesCount = 0;

    @Column(name = "visitorsCount")
    private Integer visitorsCount = 0;

    @Column(name = "commentsCount")
    private Integer commentsCount = 0;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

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
