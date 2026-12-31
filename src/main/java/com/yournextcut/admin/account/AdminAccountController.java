package com.yournextcut.admin.account;

import com.yournextcut.admin.account.dto.AdminAccountRequests.ChangeEnabledRequest;
import com.yournextcut.admin.account.dto.AdminAccountRequests.ChangePermissionsRequest;
import com.yournextcut.admin.account.dto.AdminAccountRequests.TemporaryPasswordResponse;
import com.yournextcut.admin.account.dto.AdminAccountResponse;
import com.yournextcut.admin.account.dto.CreateAdminAccountRequest;
import com.yournextcut.admin.account.dto.CreatedAdminAccountResponse;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 관리자 계정 관리, 루트 전용 (SecurityConfig, api.md 4.0-3) */
@RestController
@RequestMapping("/api/admin/accounts")
@RequiredArgsConstructor
public class AdminAccountController {

    private final AdminAccountService accountService;

    @GetMapping
    public List<AdminAccountResponse> list() {
        return accountService.findAll();
    }

    @PostMapping
    public ResponseEntity<CreatedAdminAccountResponse> create(@Valid @RequestBody CreateAdminAccountRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.create(body.username(), body.permissions()));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<Void> changeEnabled(@PathVariable long id, @Valid @RequestBody ChangeEnabledRequest body) {
        accountService.changeEnabled(id, body.enabled());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/permissions")
    public ResponseEntity<Void> changePermissions(@PathVariable long id,
                                                  @Valid @RequestBody ChangePermissionsRequest body) {
        accountService.changePermissions(id, body.permissions());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/password-reset")
    public TemporaryPasswordResponse resetPassword(@PathVariable long id) {
        return new TemporaryPasswordResponse(accountService.resetPassword(id));
    }

    @PostMapping("/{id}/2fa-reset")
    public ResponseEntity<Void> resetTwoFactor(@PathVariable long id) {
        accountService.resetTwoFactor(id);
        return ResponseEntity.noContent().build();
    }
}
