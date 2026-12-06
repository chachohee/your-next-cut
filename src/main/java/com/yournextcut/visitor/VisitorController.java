package com.yournextcut.visitor;

import com.yournextcut.visitor.dto.CreateVisitorRequest;
import com.yournextcut.visitor.dto.CreateVisitorResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class VisitorController {

    private final VisitorService visitorService;
    private final VisitorErasureService visitorErasureService;

    /** 처음 접속할 때 한 번 호출. 프론트는 받은 id를 localStorage에 저장해 X-Visitor-Id 헤더로 보냄 */
    @PostMapping("/api/visitors")
    @ResponseStatus(HttpStatus.CREATED)
    public CreateVisitorResponse create(@Valid @RequestBody CreateVisitorRequest request) {
        return new CreateVisitorResponse(visitorService.create(request));
    }

    /** 내 기록 지우기 (api.md 3.11). 프론트는 성공하면 localStorage의 방문자 ID도 지움 */
    @DeleteMapping("/api/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void erase(@CurrentVisitor UUID visitorId) {
        visitorErasureService.erase(visitorId);
    }
}
