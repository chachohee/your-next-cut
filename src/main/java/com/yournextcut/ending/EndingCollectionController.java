package com.yournextcut.ending;

import com.yournextcut.ending.dto.EndingCollectionResponse;
import com.yournextcut.visitor.CurrentVisitor;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class EndingCollectionController {

    private final EndingCollectionService endingCollectionService;

    @GetMapping("/api/me/endings")
    public EndingCollectionResponse find(@RequestParam Long storyId, @CurrentVisitor UUID visitorId) {
        return endingCollectionService.find(storyId, visitorId);
    }
}
