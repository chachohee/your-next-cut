package com.yournextcut.support;

import com.yournextcut.genre.Genre;
import com.yournextcut.story.Choice;
import com.yournextcut.story.DialogueLine;
import com.yournextcut.story.Episode;
import com.yournextcut.story.Scene;
import com.yournextcut.story.Story;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 테스트용 회차 그래프 (선택 2회, 엔딩 2개, 합류 1번)
 * <pre>
 * S1 ─A→ S2-A ─(자동)→ S3 ─A→ E1
 *    └B→ S2-B ─(자동)┘    └B→ E2
 * </pre>
 */
public class PlayFixture {

    public Story story;
    public Episode episode;
    public Scene s1;
    public Scene s2a;
    public Scene s2b;
    public Scene s3;
    public Scene e1;
    public Scene e2;
    public Choice s1A;
    public Choice s1B;
    public Choice s3A;
    public Choice s3B;

    public static PlayFixture create(EntityManager em, boolean publish) {
        PlayFixture f = new PlayFixture();
        Genre romance = em.createQuery("SELECT g FROM Genre g WHERE g.code = 'ROMANCE'", Genre.class)
                .getSingleResult();
        f.story = new Story("우산 하나 거리", "비가 온다", romance);
        if (publish) {
            f.story.publish();
        }
        em.persist(f.story);
        f.episode = new Episode(f.story, 1, "1화");
        em.persist(f.episode);

        f.s1 = scene(em, f.episode, "S1");
        f.s2a = scene(em, f.episode, "S2-A");
        f.s2b = scene(em, f.episode, "S2-B");
        f.s3 = scene(em, f.episode, "S3");
        f.e1 = scene(em, f.episode, "E1");
        f.e2 = scene(em, f.episode, "E2");
        f.s2a.changeNextScene(f.s3);
        f.s2b.changeNextScene(f.s3);
        f.e1.markAsEnding("우산 하나 거리", "용기를 낸다면?", null, false);
        f.e2.markAsEnding("놓쳐버린 타이밍", "미룬다면?", null, false);

        f.s1A = choice(em, f.s1, f.s2a, "A", "우산을 같이 쓰자고 한다", 1);
        f.s1B = choice(em, f.s1, f.s2b, "B", "모른 척 먼저 간다", 2);
        f.s3A = choice(em, f.s3, f.e1, "A", "지금 고백한다", 1);
        f.s3B = choice(em, f.s3, f.e2, "B", "축제 날로 미룬다", 2);

        f.episode.changeStartScene(f.s1);
        if (publish) {
            f.episode.publish(2, 2, LocalDateTime.now());
        }
        em.flush();
        return f;
    }

    private static Scene scene(EntityManager em, Episode episode, String code) {
        List<DialogueLine> dialogue = List.of(new DialogueLine(null, code + " 대사"));
        Scene scene = new Scene(episode, code, dialogue);
        scene.changeText(code + " 요약", dialogue, null, null);
        em.persist(scene);
        return scene;
    }

    private static Choice choice(EntityManager em, Scene from, Scene to, String key, String label, int order) {
        Choice choice = new Choice(from, to, key, label, order);
        em.persist(choice);
        return choice;
    }
}
