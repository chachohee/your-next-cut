package com.yournextcut;

import static org.assertj.core.api.Assertions.assertThat;

import com.yournextcut.event.EventLog;
import com.yournextcut.event.EventType;
import com.yournextcut.genre.Genre;
import com.yournextcut.global.config.JpaAuditingConfig;
import com.yournextcut.play.ChoiceLog;
import com.yournextcut.play.PlaySession;
import com.yournextcut.story.Choice;
import com.yournextcut.story.DialogueLine;
import com.yournextcut.story.EndingResult;
import com.yournextcut.story.Episode;
import com.yournextcut.story.Scene;
import com.yournextcut.story.Story;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 엔티티가 Flyway 스키마와 맞는지 확인.
 * 컨텍스트가 뜨면 ddl-auto: validate를 통과한 것이고, 여기서는 실제로 저장·조회가 되는지 본다.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfiguration.class, JpaAuditingConfig.class})
class EntityMappingTest {

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void 스토리_그래프와_플레이_기록을_저장하고_조회한다() {
        Genre mystery = findGenre("MYSTERY");
        Genre thriller = findGenre("THRILLER");

        Story story = new Story("정전 3분", "불이 들어오자 회장의 노트북이 사라졌다.", mystery);
        story.addGenre(thriller);
        em.persist(story);

        Episode episode = new Episode(story, 1, "1화");
        em.persist(episode);

        Scene start = new Scene(episode, "S1", List.of(
                new DialogueLine("회장", "내 노트북 어디 갔어?"),
                new DialogueLine(null, "불이 들어온다.")));
        Scene ending = new Scene(episode, "E1", List.of());
        ending.markAsEnding("진상 해결", "막내를 더 캐물어 본다면?", EndingResult.CORRECT, false);
        em.persist(start);
        em.persist(ending);
        episode.changeStartScene(start);

        Choice choice = new Choice(start, ending, "A", "거실을 살핀다", 1);
        em.persist(choice);

        UUID visitorId = UUID.randomUUID();
        Visitor visitor = new Visitor(visitorId, "instagram", "reels", "mystery01_teaser", LocalDateTime.now());
        em.persist(visitor);

        PlaySession session = new PlaySession(visitor, episode, start, LocalDateTime.now());
        em.persist(session);
        em.persist(new ChoiceLog(session, choice, LocalDateTime.now()));
        em.persist(new EventLog(visitorId, EventType.START, "instagram", Map.of("episodeId", episode.getId()),
                LocalDateTime.now()));

        em.flush();
        em.clear();

        // Auditing, 다대다 장르
        Story foundStory = em.find(Story.class, story.getId());
        assertThat(foundStory.getCreatedAt()).isNotNull();
        assertThat(foundStory.getUpdatedAt()).isNotNull();
        assertThat(foundStory.getPrimaryGenre().getCode()).isEqualTo("MYSTERY");
        assertThat(foundStory.getGenres()).extracting(Genre::getCode)
                .containsExactlyInAnyOrder("MYSTERY", "THRILLER");

        // 서로 참조하는 episode.start_scene_id
        Episode foundEpisode = em.find(Episode.class, episode.getId());
        assertThat(foundEpisode.getStartScene().getCode()).isEqualTo("S1");

        // JSON 대사, boolean, enum
        Scene foundStart = em.find(Scene.class, start.getId());
        assertThat(foundStart.getDialogue()).containsExactly(
                new DialogueLine("회장", "내 노트북 어디 갔어?"),
                new DialogueLine(null, "불이 들어온다."));
        Scene foundEnding = em.find(Scene.class, ending.getId());
        assertThat(foundEnding.isEnding()).isTrue();
        assertThat(foundEnding.getEndingResult()).isEqualTo(EndingResult.CORRECT);

        // CHAR(1), CHAR(36) UUID
        assertThat(em.find(Choice.class, choice.getId()).getChoiceKey()).isEqualTo("A");
        assertThat(jdbc.queryForObject("SELECT id FROM visitor", String.class)).isEqualTo(visitorId.toString());
        assertThat(em.find(Visitor.class, visitorId).getFirstUtmCampaign()).isEqualTo("mystery01_teaser");

        // 낙관적 락 버전 시작값
        assertThat(em.find(PlaySession.class, session.getId()).getVersion()).isZero();

        // JSON payload
        EventLog event = em.createQuery("SELECT e FROM EventLog e", EventLog.class).getSingleResult();
        assertThat(event.getVisitorId()).isEqualTo(visitorId);
        assertThat(event.getPayload()).containsKey("episodeId");
    }

    private Genre findGenre(String code) {
        return em.createQuery("SELECT g FROM Genre g WHERE g.code = :code", Genre.class)
                .setParameter("code", code)
                .getSingleResult();
    }
}
