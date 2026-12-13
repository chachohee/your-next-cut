package com.yournextcut.story;

import com.yournextcut.genre.Genre;
import com.yournextcut.global.entity.BaseTimeEntity;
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
import jakarta.persistence.ManyToOne;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Story extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;

    private String logline;

    private String coverKey;

    /** 카드·화면 테마 색을 정하는 대표 장르. genres에도 같이 들어 있음 */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "primary_genre_id")
    private Genre primaryGenre;

    /**
     * 장르 태그. story_genre에 추가 컬럼이 없어서 별도 엔티티 없이 @ManyToMany로 매핑.
     * 대표 장르는 primaryGenre FK로 따로 둬서 중간 테이블에 is_primary 같은 컬럼이 필요 없음
     */
    @ManyToMany
    @JoinTable(
            name = "story_genre",
            joinColumns = @JoinColumn(name = "story_id"),
            inverseJoinColumns = @JoinColumn(name = "genre_id"))
    private Set<Genre> genres = new HashSet<>();

    @Enumerated(EnumType.STRING)
    private PublishStatus status;

    /** 홈 대표로 지정한 때. null이면 대표 아님 (한 번에 한 작품만 값이 있음) */
    private @Nullable LocalDateTime featuredAt;

    public Story(String title, String logline, Genre primaryGenre) {
        this.title = title;
        this.logline = logline;
        this.primaryGenre = primaryGenre;
        this.genres.add(primaryGenre);
        this.status = PublishStatus.DRAFT;
    }

    public void addGenre(Genre genre) {
        genres.add(genre);
    }

    /** 문구는 공개 뒤에도 고칠 수 있음 */
    public void changeInfo(String title, String logline) {
        this.title = title;
        this.logline = logline;
    }

    /** 장르 태그를 통째로 바꿈. 대표 장르는 항상 태그에도 들어 있게 */
    public void changeGenres(Genre primaryGenre, Set<Genre> genres) {
        this.primaryGenre = primaryGenre;
        this.genres.clear();
        this.genres.addAll(genres);
        this.genres.add(primaryGenre);
    }

    public void changeCoverKey(String coverKey) {
        this.coverKey = coverKey;
    }

    public void publish() {
        this.status = PublishStatus.PUBLISHED;
    }

    /** 공개한 작품을 사용자 화면에서 내림 (회차 상태는 그대로) */
    public void hide() {
        this.status = PublishStatus.HIDDEN;
        this.featuredAt = null;
    }

    /** 홈 맨 위 큰 카드로. 다른 작품의 지정은 서비스가 먼저 지움 */
    public void feature(LocalDateTime now) {
        this.featuredAt = now;
    }

    public void unfeature() {
        this.featuredAt = null;
    }

    public boolean isFeatured() {
        return featuredAt != null;
    }
}
