package com.yournextcut.story.admin;

import com.yournextcut.story.admin.dto.PublishResponse;
import com.yournextcut.story.admin.dto.ValidationResponse;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/episodes/{id}")
@RequiredArgsConstructor
public class AdminPublishController {

    private final AdminPublishService adminPublishService;

    @GetMapping("/validation")
    public ValidationResponse validate(@PathVariable Long id) {
        return adminPublishService.validate(id);
    }

    @PostMapping("/publish")
    public PublishResponse publish(@PathVariable Long id) {
        return adminPublishService.publish(id, LocalDateTime.now());
    }
}
