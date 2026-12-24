package com.yournextcut.push;

import static com.yournextcut.support.AdminRequests.admin;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jayway.jsonpath.JsonPath;
import com.yournextcut.global.error.BusinessException;
import com.yournextcut.global.error.ErrorCode;
import com.yournextcut.member.Member;
import com.yournextcut.member.SocialProvider;
import com.yournextcut.support.AdminRequests;
import com.yournextcut.support.IntegrationTest;
import com.yournextcut.visitor.Visitor;
import com.yournextcut.visitor.VisitorErasureService;
import jakarta.persistence.EntityManager;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.interfaces.ECPublicKey;
import java.sql.Date;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** 웹 푸시 (api.md 3.21·4.0-6, web-push.md): 구독 저장·광고 동의·SSRF·보내기·만료 정리·출석 리마인더 */
@IntegrationTest
class PushApiTest {

    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    static final ZonedDateTime NOON = ZonedDateTime.of(2026, 12, 24, 12, 0, 0, 0, SEOUL);

    @Autowired
    MockMvcTester mvc;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PushBroadcastService broadcastService;

    @Autowired
    VisitorErasureService erasureService;

    @Autowired
    com.yournextcut.visitor.VisitorMerger merger;

    /** 실제 푸시 서비스 대신: 보낸 요청을 모으고, 주소별로 정한 상태 코드를 돌려줌 */
    @MockitoBean
    PushGateway gateway;

    record Sent(URI endpoint, String authorization, Duration ttl, byte[] body) {
    }

    final List<Sent> sent = new ArrayList<>();
    final Map<String, Integer> statusByEndpoint = new HashMap<>();
    /** 기기(브라우저)별 키: 보낸 본문을 그 기기처럼 풀어 봄 */
    final Map<String, Device> devices = new HashMap<>();

    record Device(String endpoint, KeyPair keys, String p256dh, String auth) {
    }

    UUID visitor;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM push_subscription");
        visitor = newVisitor();
        when(gateway.send(any(), any(), any(), any())).thenAnswer(invocation -> {
            URI endpoint = invocation.getArgument(0);
            sent.add(new Sent(endpoint, invocation.getArgument(1), invocation.getArgument(2), invocation.getArgument(3)));
            return CompletableFuture.completedFuture(statusByEndpoint.getOrDefault(endpoint.toString(), 201));
        });
    }

    // --- 구독 (3.21) ---

    @Test
    void 공개_키를_준다() {
        assertThat(mvc.get().uri("/api/push/public-key")).hasStatusOk()
                .bodyJson().extractingPath("$.publicKey").isEqualTo(IntegrationTest.VAPID_PUBLIC_KEY);
    }

    @Test
    void 켠_종류와_광고_동의_시각을_저장하고_이_기기_주소로_찾는다() throws Exception {
        Device phone = device("a");
        assertThat(save(visitor, phone, true, true, false, true)).hasStatus(HttpStatus.NO_CONTENT);

        assertThat(lookup(visitor, phone)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.notice").isEqualTo(true);
            assertThat(json).extractingPath("$.newStory").isEqualTo(true);
            assertThat(json).extractingPath("$.attendance").isEqualTo(false);
            assertThat(json).extractingPath("$.marketingAgreedAt").isNotNull();
        });
    }

    @Test
    void 광고성을_켜려면_동의가_필요하다_공지만은_동의_없이() {
        Device phone = device("a");
        assertThat(save(visitor, phone, false, true, false, false)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.code").isEqualTo("PUSH_MARKETING_CONSENT_REQUIRED");
        assertThat(save(visitor, phone, true, false, false, false)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(jdbc.queryForObject("SELECT marketing_agreed_at IS NULL FROM push_subscription", Boolean.class))
                .isTrue();
    }

    @Test
    void 푸시_서비스가_아닌_주소나_깨진_키는_저장하지_않는다() {
        Device phone = device("a");
        for (String endpoint : List.of("https://169.254.169.254/latest/meta-data/", "http://fcm.googleapis.com/x",
                "https://fcm.googleapis.com.evil.com/x")) {
            assertThat(put(visitor, body(endpoint, phone.p256dh(), phone.auth(), true, false, false, false)))
                    .as(endpoint).hasStatus(HttpStatus.BAD_REQUEST)
                    .bodyJson().extractingPath("$.code").isEqualTo("PUSH_ENDPOINT_INVALID");
        }
        assertThat(put(visitor, body(phone.endpoint(), "BAAA", phone.auth(), true, false, false, false)))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(put(visitor, body(phone.endpoint(), phone.p256dh(), "c2hvcnQ", true, false, false, false)))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(count()).isZero();
    }

    @Test
    void 다른_방문자는_이_기기의_설정을_볼_수_없다() {
        Device phone = device("a");
        save(visitor, phone, true, false, false, false);

        assertThat(lookup(newVisitor(), phone)).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.code").isEqualTo("PUSH_SUBSCRIPTION_NOT_FOUND");
    }

    @Test
    void 셋_다_끄면_지운다() {
        Device phone = device("a");
        save(visitor, phone, true, true, false, true);
        save(visitor, phone, false, false, false, false);
        assertThat(count()).isZero();
    }

    @Test
    void 같은_방문자가_다시_저장하면_동의_시각을_유지하고_다른_방문자로_옮기면_새로_정한다() {
        Device phone = device("a");
        LocalDateTime first = LocalDateTime.of(2026, 12, 1, 10, 0);
        jdbc.update("INSERT INTO push_subscription (visitor_id, endpoint, endpoint_hash, p256dh, auth, notice_enabled,"
                        + " new_story_enabled, attendance_enabled, marketing_agreed_at, created_at, updated_at)"
                        + " VALUES (?, ?, ?, ?, ?, TRUE, TRUE, FALSE, ?, ?, ?)", visitor.toString(), phone.endpoint(),
                PushSubscriptionService.hash(phone.endpoint()), phone.p256dh(), phone.auth(), first, first, first);

        save(visitor, phone, false, true, true, true);
        assertThat(agreedAt()).isEqualTo(first);

        UUID other = newVisitor(); // 로그아웃 뒤 같은 브라우저에서 다른 방문자가 켬
        save(other, phone, false, true, false, true);
        assertThat(agreedAt()).isAfter(first);
        assertThat(jdbc.queryForObject("SELECT visitor_id FROM push_subscription", String.class))
                .isEqualTo(other.toString());
    }

    @Test
    void 내_기록을_지우면_구독도_지운다() {
        save(visitor, device("a"), true, false, false, false);
        erasureService.erase(visitor);
        assertThat(count()).isZero();
    }

    @Test
    void 로그인해서_기기_기록을_합치면_구독도_대표_방문자로_옮긴다() {
        UUID representative = newVisitor();
        save(visitor, device("a"), true, false, false, false);

        merger.merge(visitor, representative);

        assertThat(jdbc.queryForObject("SELECT visitor_id FROM push_subscription", String.class))
                .isEqualTo(representative.toString());
    }

    // --- 보내기 (4.0-6) ---

    @Test
    void 새_작품_알림은_광고_동의한_구독에만_광고_표시와_수신거부_안내를_붙여_암호화해서_보낸다() throws Exception {
        Device agreed = device("agreed");
        Device noticeOnly = device("notice-only");
        save(visitor, agreed, false, true, false, true);
        save(newVisitor(), noticeOnly, true, false, false, false);

        PushSender.Result result = broadcastService.broadcast(PushKind.NEW_STORY, "새 작품 「클로버 찾아요」가 나왔어요",
                "/stories/6", "kim", NOON);

        assertThat(result).isEqualTo(new PushSender.Result(1, 1, 0, 0));
        assertThat(sent).singleElement().satisfies(request -> {
            assertThat(request.endpoint().toString()).isEqualTo(agreed.endpoint());
            assertThat(request.authorization()).startsWith("vapid t=").contains("k=" + IntegrationTest.VAPID_PUBLIC_KEY);
            assertThat(request.ttl()).isEqualTo(Duration.ofHours(24));
            String json = decrypt(request, agreed);
            assertThat(JsonPath.<String>read(json, "$.title")).isEqualTo("(광고) 다음 컷은 네가");
            assertThat(JsonPath.<String>read(json, "$.body"))
                    .isEqualTo("새 작품 「클로버 찾아요」가 나왔어요\n수신거부: 내 계정 › 설정 › 알림");
            assertThat(JsonPath.<String>read(json, "$.url")).isEqualTo("/stories/6");
        });
        assertThat(jdbc.queryForMap("SELECT title, sent_by, targets, sent FROM push_broadcast ORDER BY id DESC LIMIT 1"))
                .containsEntry("sent_by", "kim").containsEntry("targets", 1).containsEntry("sent", 1)
                .containsEntry("title", "(광고) 다음 컷은 네가");
    }

    @Test
    void 광고성_알림은_밤_9시부터_아침_8시까지_보내지_않는다_공지는_보낸다() {
        save(visitor, device("a"), true, true, false, true);

        for (int hour : new int[] {21, 23, 0, 7}) {
            assertThatThrownBy(() -> broadcastService.broadcast(PushKind.NEW_STORY, "새 작품", "/", "kim",
                    NOON.withHour(hour).withMinute(30)))
                    .as(hour + "시").isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(ErrorCode.PUSH_QUIET_HOURS);
        }
        assertThat(broadcastService.broadcast(PushKind.NEW_STORY, "새 작품", "/", "kim", NOON.withHour(8)).sent())
                .isEqualTo(1);
        assertThat(broadcastService.broadcast(PushKind.NOTICE, "점검 안내", "/", "kim", NOON.withHour(23)).sent())
                .isEqualTo(1);
    }

    @Test
    void 푸시_서비스가_만료를_알리면_그_구독을_지우고_다른_실패는_세기만_한다() {
        Device expired = device("expired");
        Device busy = device("busy");
        Device fine = device("fine");
        for (Device d : List.of(expired, busy, fine)) {
            save(newVisitor(), d, true, false, false, false);
        }
        statusByEndpoint.put(expired.endpoint(), 410);
        statusByEndpoint.put(busy.endpoint(), 429);

        PushSender.Result result = broadcastService.broadcast(PushKind.NOTICE, "점검", "/", "kim", NOON);

        assertThat(result).isEqualTo(new PushSender.Result(3, 1, 1, 1));
        assertThat(jdbc.queryForList("SELECT endpoint FROM push_subscription", String.class))
                .containsExactlyInAnyOrder(busy.endpoint(), fine.endpoint());
    }

    @Test
    void 출석_리마인더는_어제_출석하고_오늘_안_한_회원에게만_연속_일수를_넣어_자정까지() throws Exception {
        LocalDate today = NOON.toLocalDate();
        Device streakMember = memberDevice("m1", today.minusDays(1), 6, false);
        memberDevice("m2", today.minusDays(1), 3, true);  // 오늘 이미 출석
        memberDevice("m3", today.minusDays(2), 9, false); // 어제 안 함 (이미 끊김)
        save(visitor, device("anonymous"), false, false, true, true); // 회원 아님

        PushSender.Result result = broadcastService.remindAttendance(NOON.withHour(20));

        assertThat(result.targets()).isEqualTo(1);
        Sent request = sent.getFirst();
        assertThat(request.endpoint().toString()).isEqualTo(streakMember.endpoint());
        assertThat(request.ttl()).isEqualTo(Duration.ofHours(4));
        assertThat(JsonPath.<String>read(decrypt(request, streakMember), "$.body"))
                .startsWith("연속 6일째 출석 중이에요. 오늘 출석하면 7일째!");
    }

    @Test
    void 관리자_보내기는_PUSH_SEND_권한과_사이트_안_주소만() throws Exception {
        save(visitor, device("a"), true, false, false, false);
        String notice = "{\"kind\": \"NOTICE\", \"text\": \"점검 안내\", \"url\": \"%s\"}";

        assertThat(mvc.post().uri("/api/admin/push/broadcasts").with(admin()).contentType(MediaType.APPLICATION_JSON)
                .content(notice.formatted("/notice"))).hasStatus(HttpStatus.CREATED)
                .bodyJson().extractingPath("$.sent").isEqualTo(1);
        for (String url : List.of("//evil.com", "https://evil.com", "/\\\\evil.com", "javascript:alert(1)")) {
            assertThat(mvc.post().uri("/api/admin/push/broadcasts").with(admin())
                    .contentType(MediaType.APPLICATION_JSON).content(notice.formatted(url)))
                    .as(url).hasStatus(HttpStatus.BAD_REQUEST);
        }
        assertThat(mvc.post().uri("/api/admin/push/broadcasts").with(admin()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\": \"ATTENDANCE\", \"text\": \"x\", \"url\": \"/\"}")).hasStatus(HttpStatus.BAD_REQUEST);

        long kim = createAccount("kim", "[\"EPISODE_PUBLISH\"]");
        assertThat(mvc.post().uri("/api/admin/push/broadcasts").with(AdminRequests.account(kim, "kim", 0))
                .contentType(MediaType.APPLICATION_JSON).content(notice.formatted("/")))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(mvc.get().uri("/api/admin/push/broadcasts").with(admin())).hasStatusOk()
                .bodyJson().extractingPath("$[0].body").isEqualTo("점검 안내");
    }

    @Test
    void 미리보기는_보내지_않고_실제_문구와_대상_수만() {
        save(visitor, device("a"), false, true, false, true);

        assertThat(mvc.post().uri("/api/admin/push/preview").with(admin()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"kind\": \"NEW_STORY\", \"text\": \"새 회차\", \"url\": \"/\"}"))
                .hasStatusOk().bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.title").isEqualTo("(광고) 다음 컷은 네가");
                    assertThat(json).extractingPath("$.targets").isEqualTo(1);
                });
        verify(gateway, never()).send(any(), any(), any(), any());
    }

    // --- 도우미 ---

    private Device memberDevice(String name, LocalDate attended, int streak, boolean attendedToday) {
        UUID v = newVisitor();
        Member member = Member.signUp(SocialProvider.KAKAO, "push-" + name, v, LocalDateTime.now());
        em.persist(member);
        em.flush();
        jdbc.update("INSERT INTO attendance (member_id, attend_date, streak, reward, created_at) VALUES (?, ?, ?, 0, NOW(6))",
                member.getId(), Date.valueOf(attended), streak);
        if (attendedToday) {
            jdbc.update("INSERT INTO attendance (member_id, attend_date, streak, reward, created_at) VALUES (?, ?, ?, 0, NOW(6))",
                    member.getId(), Date.valueOf(NOON.toLocalDate()), streak + 1);
        }
        Device d = device(name);
        save(v, d, false, false, true, true);
        return d;
    }

    private UUID newVisitor() {
        Visitor v = Visitor.create(null, null, null, LocalDateTime.now());
        em.persist(v);
        em.flush();
        return v.getId();
    }

    private Device device(String name) {
        KeyPair keys = WebPushCrypto.generateKeyPair();
        byte[] auth = new byte[16];
        new java.security.SecureRandom().nextBytes(auth);
        Device d = new Device("https://fcm.googleapis.com/fcm/send/" + name,
                keys, WebPushCrypto.base64Url(WebPushCrypto.encodePoint((ECPublicKey) keys.getPublic())),
                WebPushCrypto.base64Url(auth));
        devices.put(d.endpoint(), d);
        return d;
    }

    private MvcTestResult save(UUID v, Device d, boolean notice, boolean newStory, boolean attendance, boolean agree) {
        return put(v, body(d.endpoint(), d.p256dh(), d.auth(), notice, newStory, attendance, agree));
    }

    private static String body(String endpoint, String p256dh, String auth, boolean notice, boolean newStory,
                               boolean attendance, boolean agree) {
        return """
                {"endpoint": "%s", "p256dh": "%s", "auth": "%s", "notice": %s, "newStory": %s, "attendance": %s,
                 "agreeMarketing": %s}""".formatted(endpoint, p256dh, auth, notice, newStory, attendance, agree);
    }

    private MvcTestResult put(UUID v, String json) {
        return mvc.put().uri("/api/me/push-subscription").header("X-Visitor-Id", v.toString())
                .contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private MvcTestResult lookup(UUID v, Device d) {
        return mvc.post().uri("/api/me/push-subscription/lookup").header("X-Visitor-Id", v.toString())
                .contentType(MediaType.APPLICATION_JSON).content("{\"endpoint\": \"%s\"}".formatted(d.endpoint()))
                .exchange();
    }

    private String decrypt(Sent request, Device d) throws Exception {
        byte[] uaPublic = WebPushCrypto.base64Url(d.p256dh());
        return new String(WebPushCryptoTest.decrypt(request.body(), d.keys(), uaPublic,
                WebPushCrypto.base64Url(d.auth())), StandardCharsets.UTF_8);
    }

    private int count() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM push_subscription", Integer.class);
    }

    private LocalDateTime agreedAt() {
        return jdbc.queryForObject("SELECT marketing_agreed_at FROM push_subscription", LocalDateTime.class);
    }

    private long createAccount(String username, String permissions) throws Exception {
        MvcTestResult created = mvc.post().uri("/api/admin/accounts").with(admin())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"%s\", \"permissions\": %s}".formatted(username, permissions)).exchange();
        long id = ((Number) JsonPath.read(created.getResponse().getContentAsString(StandardCharsets.UTF_8),
                "$.account.id")).longValue();
        jdbc.update("UPDATE admin_account SET password_change_required = FALSE WHERE id = ?", id);
        em.clear();
        return id;
    }
}
