package com.yournextcut.purchase;

import com.yournextcut.genre.Genre;
import com.yournextcut.member.Member;
import com.yournextcut.member.SocialProvider;
import com.yournextcut.play.PlaySession;
import com.yournextcut.story.DialogueLine;
import com.yournextcut.story.Episode;
import com.yournextcut.story.EpisodeEntry;
import com.yournextcut.story.Scene;
import com.yournextcut.story.Story;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;

/** 2화 결말(E2)이 3화(유료), 3화 결말(E3)이 4화(유료)로 이어지는 작품 + 2·3화를 끝낸 회원 */
class PurchaseFixture {

    Story story;
    Episode ep2;
    Episode ep3;
    Episode ep4;
    Visitor visitor;
    long memberId;

    static PurchaseFixture create(EntityManager em) {
        PurchaseFixture f = new PurchaseFixture();
        Genre genre = em.createQuery("SELECT g FROM Genre g WHERE g.code = 'ROMANCE'", Genre.class).getSingleResult();
        f.story = new Story("이어지는 작품", "3화부터 유료", genre);
        f.story.publish();
        em.persist(f.story);
        f.ep2 = episode(em, f.story, 2);
        f.ep3 = episode(em, f.story, 3);
        f.ep4 = episode(em, f.story, 4);
        Scene end2 = end(em, f.ep2);
        Scene end3 = end(em, f.ep3);
        em.persist(new EpisodeEntry(f.ep3, end2, f.ep3.getStartScene()));
        em.persist(new EpisodeEntry(f.ep4, end3, f.ep4.getStartScene()));

        f.visitor = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(f.visitor);
        Member member = Member.signUp(SocialProvider.KAKAO, "purchase", f.visitor.getId(), LocalDateTime.now());
        em.persist(member);
        finish(em, f.visitor, f.ep2, end2);
        finish(em, f.visitor, f.ep3, end3);
        em.flush();
        f.memberId = member.getId();
        return f;
    }

    private static Episode episode(EntityManager em, Story story, int no) {
        Episode episode = new Episode(story, no, no + "화");
        em.persist(episode);
        Scene start = new Scene(episode, "S1", List.of(new DialogueLine(null, "대사")));
        em.persist(start);
        episode.changeStartScene(start);
        episode.publish(0, 1, LocalDateTime.now());
        return episode;
    }

    private static Scene end(EntityManager em, Episode episode) {
        Scene end = new Scene(episode, "E1", List.of(new DialogueLine(null, "결말")));
        end.markAsEnding("결말", null, null, false, true);
        em.persist(end);
        return end;
    }

    private static void finish(EntityManager em, Visitor visitor, Episode episode, Scene end) {
        PlaySession session = new PlaySession(visitor, episode, episode.getStartScene(), LocalDateTime.now());
        session.moveTo(end, LocalDateTime.now());
        em.persist(session);
    }
}
