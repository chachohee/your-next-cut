package com.yournextcut.purchase;

import com.yournextcut.member.MemberSession;
import com.yournextcut.purchase.dto.PurchaseResponse;
import com.yournextcut.visitor.CurrentVisitor;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class EpisodePurchaseController {

    private final EpisodePurchaseService episodePurchaseService;

    /** 3.22 포인트로 유료 회차 열기. 본문 없음: 가격은 서버가 정함 */
    @PostMapping("/api/episodes/{episodeId}/purchase")
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseResponse purchase(@PathVariable Long episodeId, @CurrentVisitor UUID visitorId,
            HttpServletRequest request) {
        return episodePurchaseService.purchase(episodeId, visitorId, MemberSession.memberId(request),
                LocalDateTime.now());
    }
}
