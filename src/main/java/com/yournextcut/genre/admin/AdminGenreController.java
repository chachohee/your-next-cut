package com.yournextcut.genre.admin;

import com.yournextcut.genre.admin.dto.AdminGenreResponse;
import com.yournextcut.genre.admin.dto.CreateGenreRequest;
import com.yournextcut.genre.admin.dto.UpdateGenreRequest;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/genres")
@RequiredArgsConstructor
public class AdminGenreController {

    private final AdminGenreService adminGenreService;

    @GetMapping
    public List<AdminGenreResponse> list() {
        return adminGenreService.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminGenreResponse create(@Valid @RequestBody CreateGenreRequest request) {
        return adminGenreService.create(request);
    }

    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable Long id, @Valid @RequestBody UpdateGenreRequest request) {
        adminGenreService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        adminGenreService.delete(id);
    }
}
