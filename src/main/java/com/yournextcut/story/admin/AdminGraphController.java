package com.yournextcut.story.admin;

import com.yournextcut.story.admin.dto.ChoiceOrderRequest;
import com.yournextcut.story.admin.dto.ChoiceRequest;
import com.yournextcut.story.admin.dto.EpisodeEntriesRequest;
import com.yournextcut.story.admin.dto.EpisodeEntriesResponse;
import com.yournextcut.story.admin.dto.GraphResponse;
import com.yournextcut.story.admin.dto.InvestigationRequest;
import com.yournextcut.story.admin.dto.SceneRequest;
import com.yournextcut.story.admin.dto.StartSceneRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminGraphController {

    private final AdminGraphService adminGraphService;

    @GetMapping("/episodes/{id}/graph")
    public GraphResponse graph(@PathVariable Long id) {
        return adminGraphService.graph(id);
    }

    @PutMapping("/episodes/{id}/start-scene")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changeStartScene(@PathVariable Long id, @Valid @RequestBody StartSceneRequest request) {
        adminGraphService.changeStartScene(id, request.sceneId());
    }

    @GetMapping("/episodes/{id}/entries")
    public EpisodeEntriesResponse entries(@PathVariable Long id) {
        return adminGraphService.entries(id);
    }

    @PutMapping("/episodes/{id}/entries")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replaceEntries(@PathVariable Long id, @Valid @RequestBody EpisodeEntriesRequest request) {
        adminGraphService.replaceEntries(id, request);
    }

    @PostMapping("/episodes/{id}/scenes")
    @ResponseStatus(HttpStatus.CREATED)
    public GraphResponse.SceneItem createScene(@PathVariable Long id, @Valid @RequestBody SceneRequest request) {
        return adminGraphService.createScene(id, request);
    }

    @PatchMapping("/scenes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateScene(@PathVariable Long id, @Valid @RequestBody SceneRequest request) {
        adminGraphService.updateScene(id, request);
    }

    @PutMapping("/scenes/{id}/investigation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateInvestigation(@PathVariable Long id, @Valid @RequestBody InvestigationRequest request) {
        adminGraphService.updateInvestigation(id, request);
    }

    @DeleteMapping("/scenes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteScene(@PathVariable Long id) {
        adminGraphService.deleteScene(id);
    }

    @PostMapping("/scenes/{id}/choices")
    @ResponseStatus(HttpStatus.CREATED)
    public GraphResponse.ChoiceItem createChoice(@PathVariable Long id, @Valid @RequestBody ChoiceRequest request) {
        return adminGraphService.createChoice(id, request);
    }

    @PutMapping("/scenes/{id}/choice-order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reorderChoices(@PathVariable Long id, @Valid @RequestBody ChoiceOrderRequest request) {
        adminGraphService.reorderChoices(id, request);
    }

    @PatchMapping("/choices/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateChoice(@PathVariable Long id, @Valid @RequestBody ChoiceRequest request) {
        adminGraphService.updateChoice(id, request);
    }

    @DeleteMapping("/choices/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteChoice(@PathVariable Long id) {
        adminGraphService.deleteChoice(id);
    }
}
