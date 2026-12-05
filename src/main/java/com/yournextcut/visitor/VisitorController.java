package com.yournextcut.visitor;

import com.yournextcut.visitor.dto.CreateVisitorRequest;
import com.yournextcut.visitor.dto.CreateVisitorResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class VisitorController {

    private final VisitorService visitorService;

    /** 처음 접속할 때 한 번 호출. 프론트는 받은 id를 localStorage에 저장해 X-Visitor-Id 헤더로 보냄 */
    @PostMapping("/api/visitors")
    @ResponseStatus(HttpStatus.CREATED)
    public CreateVisitorResponse create(@Valid @RequestBody CreateVisitorRequest request) {
        return new CreateVisitorResponse(visitorService.create(request));
    }
}
