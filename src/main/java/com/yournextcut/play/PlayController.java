package com.yournextcut.play;

import com.yournextcut.play.dto.ChooseRequest;
import com.yournextcut.play.dto.ChooseResponse;
import com.yournextcut.play.dto.CurrentSessionResponse;
import com.yournextcut.play.dto.PlayResponse;
import com.yournextcut.play.dto.UnlockRequest;
import com.yournextcut.play.dto.UnlockResponse;
import com.yournextcut.visitor.CurrentVisitor;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class PlayController {

    private final PlayService playService;

    @PostMapping("/api/episodes/{episodeId}/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public PlayResponse start(@PathVariable Long episodeId, @CurrentVisitor UUID visitorId) {
        return playService.start(episodeId, visitorId);
    }

    /** 끝나지 않은 세션이 없으면 204 → 프론트가 "이어보기" 버튼을 숨김 */
    @GetMapping("/api/episodes/{episodeId}/sessions/current")
    public ResponseEntity<CurrentSessionResponse> current(@PathVariable Long episodeId,
            @CurrentVisitor UUID visitorId) {
        return playService.findCurrent(episodeId, visitorId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/api/sessions/{sessionId}")
    public PlayResponse get(@PathVariable Long sessionId, @CurrentVisitor UUID visitorId) {
        return playService.get(sessionId, visitorId);
    }

    @PostMapping("/api/sessions/{sessionId}/choices")
    public ChooseResponse choose(@PathVariable Long sessionId, @CurrentVisitor UUID visitorId,
            @Valid @RequestBody ChooseRequest request) {
        return playService.choose(sessionId, visitorId, request.choiceId());
    }

    @PostMapping("/api/sessions/{sessionId}/advance")
    public PlayResponse advance(@PathVariable Long sessionId, @CurrentVisitor UUID visitorId) {
        return playService.advance(sessionId, visitorId);
    }

    @PostMapping("/api/sessions/{sessionId}/unlock")
    public UnlockResponse unlock(@PathVariable Long sessionId, @CurrentVisitor UUID visitorId,
                                 @Valid @RequestBody UnlockRequest request) {
        return playService.unlock(sessionId, visitorId, request.answer());
    }
}
