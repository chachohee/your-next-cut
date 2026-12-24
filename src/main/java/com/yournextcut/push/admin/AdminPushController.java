package com.yournextcut.push.admin;

import com.yournextcut.admin.AdminPrincipal;
import com.yournextcut.push.PushBroadcastService;
import com.yournextcut.push.PushBroadcastService.Preview;
import com.yournextcut.push.PushMessage;
import com.yournextcut.push.PushSender.Result;
import com.yournextcut.push.admin.dto.PushBroadcastRequest;
import com.yournextcut.push.admin.dto.PushBroadcastResponse;
import com.yournextcut.push.admin.dto.PushPreviewResponse;
import jakarta.validation.Valid;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 알림 보내기 (api.md 4.0-6). 권한 PUSH_SEND, 보낸 요청은 수정 이력에도 남음 */
@RestController
@RequestMapping("/api/admin/push")
@RequiredArgsConstructor
public class AdminPushController {

    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    static final int RECENT = 20;

    private final PushBroadcastService broadcastService;
    private final JdbcTemplate jdbc;

    /** 보내지 않고 문구·대상 수만. 본문을 받아야 해서 POST (바꾸는 것은 없음) */
    @PostMapping("/preview")
    public PushPreviewResponse preview(@Valid @RequestBody PushBroadcastRequest request) {
        Preview preview = broadcastService.preview(request.kind(), request.text(), request.url());
        return new PushPreviewResponse(preview.message().title(), preview.message().body(), preview.targets(),
                request.kind().marketing() && PushMessage.isQuietHours(ZonedDateTime.now(SEOUL)));
    }

    @PostMapping("/broadcasts")
    @ResponseStatus(HttpStatus.CREATED)
    public Result broadcast(@Valid @RequestBody PushBroadcastRequest request,
                            @AuthenticationPrincipal AdminPrincipal admin) {
        return broadcastService.broadcast(request.kind(), request.text(), request.url(), admin.username(),
                ZonedDateTime.now(SEOUL));
    }

    @GetMapping("/broadcasts")
    public List<PushBroadcastResponse> recent() {
        return jdbc.query("""
                SELECT id, kind, title, body, url, sent_by, targets, sent, gone, failed, created_at
                FROM push_broadcast ORDER BY id DESC LIMIT ?
                """, (rs, i) -> new PushBroadcastResponse(rs.getLong("id"), rs.getString("kind"),
                rs.getString("title"), rs.getString("body"), rs.getString("url"), rs.getString("sent_by"),
                rs.getInt("targets"), rs.getInt("sent"), rs.getInt("gone"), rs.getInt("failed"),
                rs.getTimestamp("created_at").toLocalDateTime()), RECENT);
    }
}
