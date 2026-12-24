package com.yournextcut.visitor;

import com.yournextcut.member.SocialUnlinkService;
import com.yournextcut.visitor.dto.CreateVisitorRequest;
import com.yournextcut.visitor.dto.CreateVisitorResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class VisitorController {

    private final VisitorService visitorService;
    private final VisitorErasureService visitorErasureService;
    private final SocialUnlinkService socialUnlinkService;

    /**
     * 처음 접속할 때 한 번 호출. 프론트는 받은 id를 localStorage에 저장해 X-Visitor-Id 헤더로 보냄.
     * 로봇도 화면을 실행하면 방문자를 만듦 → User-Agent로 로봇 여부만 표시 (User-Agent는 저장하지 않음)
     */
    @PostMapping("/api/visitors")
    @ResponseStatus(HttpStatus.CREATED)
    public CreateVisitorResponse create(@Valid @RequestBody CreateVisitorRequest request,
                                        @RequestHeader(value = HttpHeaders.USER_AGENT, required = false)
                                        @Nullable String userAgent) {
        return new CreateVisitorResponse(visitorService.create(request, userAgent));
    }

    /**
     * 내 기록 지우기 = 회원이면 탈퇴 (api.md 3.11). 카카오 회원이면 연결을 먼저 끊고(실패하면 503, 아무것도 지우지 않음) 지움.
     * 프론트는 성공하면 localStorage의 방문자 ID도 지움
     */
    @DeleteMapping("/api/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void erase(@CurrentVisitor UUID visitorId) {
        socialUnlinkService.unlinkIfMember(visitorId);
        visitorErasureService.erase(visitorId);
    }
}
