package com.yournextcut.story.admin;

import com.yournextcut.story.admin.dto.AdminStoryDetailResponse;
import com.yournextcut.story.admin.dto.AdminStorySummaryResponse;
import com.yournextcut.story.admin.dto.EpisodeRequest;
import com.yournextcut.story.admin.dto.StoryRequest;
import jakarta.validation.Valid;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminStoryController {

    private final AdminStoryService adminStoryService;

    @GetMapping("/stories")
    public List<AdminStorySummaryResponse> list() {
        return adminStoryService.list();
    }

    @PostMapping("/stories")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminStoryDetailResponse create(@Valid @RequestBody StoryRequest request) {
        return adminStoryService.create(request);
    }

    @GetMapping("/stories/{id}")
    public AdminStoryDetailResponse get(@PathVariable Long id) {
        return adminStoryService.get(id);
    }

    @PatchMapping("/stories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable Long id, @Valid @RequestBody StoryRequest request) {
        adminStoryService.update(id, request);
    }

    @PostMapping("/stories/{id}/hide")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hide(@PathVariable Long id) {
        adminStoryService.hide(id);
    }

    @PostMapping("/stories/{id}/show")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void show(@PathVariable Long id) {
        adminStoryService.show(id);
    }

    @PostMapping("/stories/{id}/feature")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void feature(@PathVariable Long id) {
        adminStoryService.feature(id, LocalDateTime.now());
    }

    @PostMapping("/stories/{id}/unfeature")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unfeature(@PathVariable Long id) {
        adminStoryService.unfeature(id);
    }

    @PostMapping("/stories/{id}/episodes")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminStoryDetailResponse.EpisodeItem createEpisode(
            @PathVariable Long id, @Valid @RequestBody EpisodeRequest request) {
        return adminStoryService.createEpisode(id, request);
    }

    @PatchMapping("/episodes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateEpisode(@PathVariable Long id, @Valid @RequestBody EpisodeRequest request) {
        adminStoryService.updateEpisode(id, request);
    }
}
