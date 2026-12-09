package com.yournextcut.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;

import com.yournextcut.support.IntegrationTest;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 카카오 연결 해제 웹훅 (api.md 3.18): 카카오 쪽에서 연결을 끊으면 우리 쪽 회원·기록도 지움 */
@IntegrationTest
class KakaoUnlinkWebhookTest {

    static final String KAKAO_AUTH = "KakaoAK " + IntegrationTest.KAKAO_ADMIN_KEY;

    /** 이미 끊긴 회원이라 카카오에 다시 끊기를 부르면 안 됨 */
    @MockitoBean
    KakaoUnlinkClient kakaoUnlink;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    MemberRepository memberRepository;

    UUID visitor;

    @BeforeEach
    void setUp() {
        Visitor v = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(v);
        em.flush();
        visitor = v.getId();
        memberRepository.saveAndFlush(Member.signUp(SocialProvider.KAKAO, "2001", visitor, LocalDateTime.now()));
    }

    @Test
    void 카카오가_POST로_알리면_회원과_방문자를_지우고_200() {
        assertThat(mvc.post().uri(KakaoUnlinkWebhookController.PATH)
                .header("Authorization", KAKAO_AUTH)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("app_id=1234&user_id=2001&referrer_type=UNLINK_FROM_APPS"))
                .hasStatusOk();

        assertThat(memberRepository.count()).isZero();
        assertThat(visitorCount()).isZero();
        verifyNoInteractions(kakaoUnlink);
    }

    @Test
    void GET으로_알려도_같다() {
        assertThat(mvc.get().uri(KakaoUnlinkWebhookController.PATH + "?app_id=1234&user_id=2001&referrer_type=ACCOUNT_DELETE")
                .header("Authorization", KAKAO_AUTH))
                .hasStatusOk();

        assertThat(memberRepository.count()).isZero();
    }

    @Test
    void 어드민_키가_틀리면_401이고_아무것도_지우지_않는다() {
        // 가짜 요청으로 남의 회원을 지우지 못하게
        assertThat(mvc.post().uri(KakaoUnlinkWebhookController.PATH)
                .header("Authorization", "KakaoAK wrong-key")
                .param("user_id", "2001"))
                .hasStatus(HttpStatus.UNAUTHORIZED);

        assertThat(memberRepository.count()).isOne();
        assertThat(visitorCount()).isOne();
    }

    @Test
    void 인증_헤더가_없으면_401() {
        assertThat(mvc.post().uri(KakaoUnlinkWebhookController.PATH).param("user_id", "2001"))
                .hasStatus(HttpStatus.UNAUTHORIZED);

        assertThat(memberRepository.count()).isOne();
    }

    @Test
    void 키만_보내고_KakaoAK_접두어가_없으면_401() {
        assertThat(mvc.post().uri(KakaoUnlinkWebhookController.PATH)
                .header("Authorization", IntegrationTest.KAKAO_ADMIN_KEY)
                .param("user_id", "2001"))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 없는_회원이면_아무것도_안_하고_200() {
        // 이미 우리 사이트에서 탈퇴한 사람 등. 카카오 문서: 사용자가 없어도 200
        assertThat(mvc.post().uri(KakaoUnlinkWebhookController.PATH)
                .header("Authorization", KAKAO_AUTH)
                .param("user_id", "9999"))
                .hasStatusOk();

        assertThat(memberRepository.count()).isOne();
    }

    @Test
    void 구글_회원과_회원번호가_같아도_카카오_회원만_지운다() {
        jdbc.update("DELETE FROM member");
        memberRepository.saveAndFlush(Member.signUp(SocialProvider.GOOGLE, "2001", visitor, LocalDateTime.now()));

        assertThat(mvc.post().uri(KakaoUnlinkWebhookController.PATH)
                .header("Authorization", KAKAO_AUTH)
                .param("user_id", "2001"))
                .hasStatusOk();

        assertThat(memberRepository.count()).isOne();
    }

    private long visitorCount() {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM visitor WHERE id = ?", Long.class, visitor.toString());
        return count == null ? 0 : count;
    }
}
