package com.yournextcut.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

import com.yournextcut.play.PlayService;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.support.PlayFixture;
import com.yournextcut.visitor.Visitor;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * 회원 로그인·가입 (api.md 3.12~3.15). 카카오·구글 서버와 실제로 주고받는 부분은 테스트하지 않고,
 * 돌아온 뒤의 처리(MemberLoginSuccessHandler)를 로그인 결과 객체를 직접 만들어 부름
 */
@IntegrationTest
class MemberLoginApiTest {

    /** 탈퇴 때 카카오 연결 끊기: 실제 호출 대신 가짜 (요청 모양은 KakaoUnlinkClientTest) */
    @MockitoBean
    KakaoUnlinkClient kakaoUnlink;

    static final String ALL_AGREED = """
            {"agreeTerms": true, "agreePrivacy": true, "over14": true}
            """;

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PlayService playService;

    @Autowired
    MemberLoginSuccessHandler successHandler;

    @Autowired
    MemberRepository memberRepository;

    PlayFixture f;
    UUID device;
    MockHttpSession session;

    @BeforeEach
    void setUp() {
        f = PlayFixture.create(em, true);
        device = newVisitor();
        session = new MockHttpSession();
    }

    // 3.12 로그인 시작

    @Test
    void 로그인_시작은_이_기기_방문자를_세션에_적고_이동할_주소를_준다() {
        assertThat(mvc.post().uri("/api/auth/login/kakao").header("X-Visitor-Id", device.toString()).session(session))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.authorizationUrl",
                        v -> assertThat(v).isEqualTo("/api/auth/oauth2/authorization/kakao"));
        assertThat(session.getAttribute(MemberSession.DEVICE_VISITOR)).isEqualTo(device);
    }

    @Test
    void 방문자_헤더_없이_로그인을_시작하면_401() {
        // 다른 사이트가 몰래 로그인을 시작시키지 못하게 하는 장치이기도 함 (커스텀 헤더는 다른 사이트가 못 붙임)
        assertThat(mvc.post().uri("/api/auth/login/kakao").session(session)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 없는_로그인_수단은_404_PROVIDER_NOT_FOUND() {
        assertThat(mvc.post().uri("/api/auth/login/naver").header("X-Visitor-Id", device.toString()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("PROVIDER_NOT_FOUND"));
    }

    @Test
    void 카카오_로그인_주소는_카카오로_보내고_돌아올_주소와_state를_붙인다() {
        var result = mvc.get().uri("/api/auth/oauth2/authorization/kakao").session(session).exchange();

        assertThat(result).hasStatus(HttpStatus.FOUND);
        String location = result.getResponse().getRedirectedUrl();
        assertThat(location)
                .startsWith("https://kauth.kakao.com/oauth/authorize?")
                .contains("redirect_uri=http://localhost/api/auth/oauth2/callback/kakao")
                .contains("state=")
                .doesNotContain("scope="); // 동의 항목 없이 회원번호만
    }

    @Test
    void 구글은_openid_범위만_요청한다() {
        var result = mvc.get().uri("/api/auth/oauth2/authorization/google").session(session).exchange();

        assertThat(result.getResponse().getRedirectedUrl())
                .startsWith("https://accounts.google.com/")
                .contains("scope=openid&")
                .contains("redirect_uri=http://localhost/api/auth/oauth2/callback/google");
    }

    // 카카오·구글에서 돌아온 뒤

    @Test
    void 처음_로그인한_사람은_회원을_만들지_않고_가입_동의로_보낸다() throws Exception {
        startLogin();

        assertThat(returnFrom("kakao", "1001")).isEqualTo("/signup");

        assertThat(memberRepository.count()).isZero();
        assertThat(mvc.get().uri("/api/auth/signup").session(session))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.provider", v -> assertThat(v).isEqualTo("KAKAO"));
    }

    @Test
    void 가입한_회원은_이_기기_기록을_대표_방문자로_합치고_결과를_한_번만_준다() throws Exception {
        UUID home = newVisitor();
        memberRepository.saveAndFlush(Member.signUp(SocialProvider.KAKAO, "1001", home, LocalDateTime.now()));
        finishPlay(home, f.s3A.getId()); // 집 기기에서 엔딩 E1
        finishPlay(device, f.s3B.getId()); // 이 기기에서 엔딩 E2 (로그인 전)
        startLogin();

        assertThat(returnFrom("kakao", "1001")).isEqualTo("/login/complete");

        assertThat(mvc.get().uri("/api/auth/result").session(session))
                .hasStatusOk()
                .bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.visitorId").isEqualTo(home.toString());
                    assertThat(json).extractingPath("$.newMember").isEqualTo(false);
                    assertThat(json).extractingPath("$.mergedSessions").isEqualTo(1);
                });
        // 포인트를 쓸 때 확인할 로그인 회원 (api.md 3.22)
        assertThat(session.getAttribute(MemberSession.MEMBER_ID))
                .isEqualTo(memberRepository.findByVisitorId(home).orElseThrow().getId());
        // 한 번 읽으면 지움: 같은 결과를 다시 받을 수 없음
        assertThat(mvc.get().uri("/api/auth/result").session(session))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("LOGIN_NOT_PENDING"));

        // 이 기기 방문자는 없어지고, 대표 방문자의 도감에 두 기기에서 본 엔딩이 다 있음
        assertThat(count("SELECT COUNT(*) FROM visitor WHERE id = ?", device)).isZero();
        assertThat(count("SELECT COUNT(*) FROM play_session WHERE visitor_id = ?", home)).isEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM event_log WHERE visitor_id = ?", home)).isEqualTo(8);
        assertThat(mvc.get().uri("/api/me/endings?storyId=" + f.story.getId()).header("X-Visitor-Id", home.toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.found", v -> assertThat(v).isEqualTo(2));
    }

    @Test
    void 두_기기에서_하던_회차가_있으면_나중에_시작한_쪽이_이어보기가_된다() throws Exception {
        UUID home = newVisitor();
        memberRepository.saveAndFlush(Member.signUp(SocialProvider.KAKAO, "1001", home, LocalDateTime.now()));
        playService.start(f.episode.getId(), home);
        Long later = playService.start(f.episode.getId(), device).sessionId();
        startLogin();

        returnFrom("kakao", "1001");

        assertThat(mvc.get().uri("/api/episodes/" + f.episode.getId() + "/sessions/current")
                .header("X-Visitor-Id", home.toString()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.sessionId", v -> assertThat(v).isEqualTo(later.intValue()));
    }

    @Test
    void 이_기기가_다른_회원의_대표_방문자면_기록을_옮기지_않는다() throws Exception {
        UUID mine = newVisitor();
        memberRepository.saveAndFlush(Member.signUp(SocialProvider.KAKAO, "1001", mine, LocalDateTime.now()));
        memberRepository.saveAndFlush(Member.signUp(SocialProvider.GOOGLE, "g-2002", device, LocalDateTime.now()));
        finishPlay(device, f.s3A.getId());
        startLogin();

        returnFrom("kakao", "1001");

        assertThat(count("SELECT COUNT(*) FROM play_session WHERE visitor_id = ?", device)).isEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM play_session WHERE visitor_id = ?", mine)).isZero();
    }

    // 3.14 가입

    @Test
    void 가입하면_이_기기_방문자가_그대로_대표_방문자가_되어_기록이_이어진다() throws Exception {
        finishPlay(device, f.s3A.getId());
        startLogin();
        returnFrom("google", "g-1");

        assertThat(signUp(ALL_AGREED))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.visitorId").isEqualTo(device.toString());
                    assertThat(json).extractingPath("$.newMember").isEqualTo(true);
                });

        Member member = memberRepository.findByProviderAndProviderUserId(SocialProvider.GOOGLE, "g-1").orElseThrow();
        assertThat(member.getVisitorId()).isEqualTo(device);
        assertThat(session.getAttribute(MemberSession.MEMBER_ID)).isEqualTo(member.getId());
        assertThat(member.getTermsAgreedAt()).isNotNull();
        assertThat(member.getPrivacyAgreedAt()).isNotNull();
        assertThat(member.getAgeConfirmedAt()).isNotNull();
        assertThat(count("SELECT COUNT(*) FROM play_session WHERE visitor_id = ?", device)).isEqualTo(1);
        // 가입 대기 정보는 지워짐
        assertThat(signUp(ALL_AGREED)).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void 필수_동의가_하나라도_빠지면_400이고_회원을_만들지_않는다() throws Exception {
        startLogin();
        returnFrom("kakao", "1001");

        assertThat(signUp("""
                {"agreeTerms": true, "agreePrivacy": true, "over14": false}
                """)).hasStatus(HttpStatus.BAD_REQUEST);

        assertThat(memberRepository.count()).isZero();
    }

    @Test
    void 가입_요청에_권한을_끼워_넣어도_일반_회원이고_관리자_API는_막힌다() throws Exception {
        startLogin();
        returnFrom("kakao", "1001");

        assertThat(signUp("""
                {"agreeTerms": true, "agreePrivacy": true, "over14": true, "role": "ADMIN", "admin": true}
                """)).hasStatus(HttpStatus.CREATED);

        // 같은 브라우저 세션으로도 관리자 API는 401 (회원 로그인은 세션에 인증 정보를 남기지 않음, security.md 8번)
        assertThat(mvc.get().uri("/api/admin/me").session(session)).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void 카카오_구글을_거치지_않고_가입하면_409_LOGIN_NOT_PENDING() {
        assertThat(signUp(ALL_AGREED))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .hasPathSatisfying("$.code", v -> assertThat(v).isEqualTo("LOGIN_NOT_PENDING"));
    }

    @Test
    void 다른_회원으로_로그인된_기기에서_가입하면_새_대표_방문자를_만든다() throws Exception {
        memberRepository.saveAndFlush(Member.signUp(SocialProvider.KAKAO, "1001", device, LocalDateTime.now()));
        startLogin();
        returnFrom("google", "g-1");

        var result = signUp(ALL_AGREED).exchange();

        assertThat(result).hasStatus(HttpStatus.CREATED);
        UUID newVisitor = memberRepository.findByProviderAndProviderUserId(SocialProvider.GOOGLE, "g-1")
                .orElseThrow().getVisitorId();
        assertThat(newVisitor).isNotEqualTo(device);
        assertThat(count("SELECT COUNT(*) FROM visitor WHERE id = ?", newVisitor)).isEqualTo(1);
    }

    // 3.15 내 계정

    @Test
    void 대표_방문자로_물으면_연결된_로그인_수단을_준다() {
        memberRepository.saveAndFlush(Member.signUp(SocialProvider.KAKAO, "1001", device, LocalDateTime.now()));

        assertThat(mvc.get().uri("/api/me/account").header("X-Visitor-Id", device.toString()))
                .hasStatusOk()
                .bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.linked").isEqualTo(true);
                    assertThat(json).extractingPath("$.memberId").isNotNull(); // 문의용 회원번호 (4.0-5)
                    assertThat(json).extractingPath("$.provider").isEqualTo("KAKAO");
                    assertThat(json).extractingPath("$.joinedAt").isNotNull();
                    assertThat(json).extractingPath("$.lastLoginAt").isNotNull();
                    assertThat(json).extractingPath("$.agreements.terms").isNotNull();
                    assertThat(json).extractingPath("$.agreements.privacy").isNotNull();
                    assertThat(json).extractingPath("$.agreements.age").isNotNull();
                    // 로그인 식별자 원문·대표 방문자 UUID는 내보내지 않음
                    assertThat(json).doesNotHavePath("$.providerUserId");
                    assertThat(json).doesNotHavePath("$.visitorId");
                });
    }

    @Test
    void 익명_방문자면_linked_false() {
        assertThat(mvc.get().uri("/api/me/account").header("X-Visitor-Id", device.toString()))
                .hasStatusOk()
                .bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.linked").isEqualTo(false);
                    assertThat(json).extractingPath("$.joinedAt").isNull();
                    assertThat(json).extractingPath("$.agreements").isNull();
                });
    }

    @Test
    void 회원이_내_기록_지우기를_하면_회원도_지워진다() {
        memberRepository.saveAndFlush(Member.signUp(SocialProvider.KAKAO, "1001", device, LocalDateTime.now()));

        assertThat(mvc.delete().uri("/api/me").header("X-Visitor-Id", device.toString()))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(memberRepository.count()).isZero();
        verify(kakaoUnlink).unlink("1001");
    }

    private UUID newVisitor() {
        Visitor visitor = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(visitor);
        em.flush();
        return visitor.getId();
    }

    /** 처음부터 엔딩까지 (S1 → S2-A → 자동 진행 S3 → 엔딩). 이벤트 START·CHOICE 2·ENDING = 4개 */
    private void finishPlay(UUID visitor, Long lastChoiceId) {
        Long sessionId = playService.start(f.episode.getId(), visitor).sessionId();
        playService.choose(sessionId, visitor, f.s1A.getId());
        playService.advance(sessionId, visitor);
        playService.choose(sessionId, visitor, lastChoiceId);
        em.flush();
    }

    private void startLogin() {
        mvc.post().uri("/api/auth/login/kakao").header("X-Visitor-Id", device.toString()).session(session).exchange();
    }

    /** 카카오·구글에서 돌아왔을 때 Spring Security가 만드는 로그인 결과로 성공 처리를 부름. 이동할 주소를 돌려줌 */
    private String returnFrom(String registrationId, String providerUserId) throws Exception {
        String nameAttribute = registrationId.equals("kakao") ? "id" : "sub";
        var user = new DefaultOAuth2User(List.of(), Map.of(nameAttribute, providerUserId), nameAttribute);
        var request = new MockHttpServletRequest();
        request.setSession(session);
        var response = new MockHttpServletResponse();
        successHandler.onAuthenticationSuccess(request, response,
                new OAuth2AuthenticationToken(user, List.of(), registrationId));
        em.flush();
        em.clear();
        return response.getRedirectedUrl();
    }

    private MockMvcTester.MockMvcRequestBuilder signUp(String body) {
        return mvc.post().uri("/api/auth/signup")
                .header("X-Visitor-Id", device.toString())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .session(session);
    }

    private long count(String sql, UUID visitor) {
        return jdbc.queryForObject(sql, Long.class, visitor.toString());
    }
}
