package com.yournextcut.admin.account;

import com.yournextcut.admin.AdminPermission;
import com.yournextcut.global.entity.BaseTimeEntity;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.jspecify.annotations.Nullable;

/**
 * 루트 아래의 관리자 (Notion T-14). 루트는 환경 변수라 여기 없음.
 * 지우지 않고 비활성화만 함: 수정 이력의 "누가"가 남도록
 */
@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminAccount extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String username;

    private String passwordHash;

    private boolean enabled = true;

    /** 임시 비밀번호로 만들거나 초기화하면 true. 바꾸기 전에는 비밀번호 변경 말고는 못 함 */
    private boolean passwordChangeRequired = true;

    /** 비활성화·비밀번호 초기화·변경 때 +1. 세션의 값과 다르면 그 세션은 끊김 */
    private int sessionVersion;

    @Nullable
    private LocalDateTime lastLoginAt;

    @ElementCollection
    @CollectionTable(name = "admin_permission", joinColumns = @JoinColumn(name = "admin_id"))
    @Column(name = "permission")
    @Enumerated(EnumType.STRING)
    private Set<AdminPermission> permissions = new HashSet<>();

    public AdminAccount(String username, String temporaryPasswordHash, Collection<AdminPermission> permissions) {
        this.username = username;
        this.passwordHash = temporaryPasswordHash;
        this.permissions = new HashSet<>(permissions);
    }

    public Set<AdminPermission> permissionSet() {
        return permissions.isEmpty() ? EnumSet.noneOf(AdminPermission.class) : EnumSet.copyOf(permissions);
    }

    public void changePermissions(Collection<AdminPermission> permissions) {
        this.permissions.clear();
        this.permissions.addAll(permissions);
    }

    public void changeEnabled(boolean enabled) {
        if (this.enabled && !enabled) {
            sessionVersion++; // 비활성화하면 바로 로그아웃
        }
        this.enabled = enabled;
    }

    /** 루트가 임시 비밀번호를 다시 발급 */
    public void resetPassword(String temporaryPasswordHash) {
        this.passwordHash = temporaryPasswordHash;
        this.passwordChangeRequired = true;
        sessionVersion++;
    }

    /** 본인이 비밀번호를 바꿈. 다른 세션은 끊김 (지금 세션은 컨트롤러가 새 값으로 다시 저장) */
    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.passwordChangeRequired = false;
        sessionVersion++;
    }

    public void recordLogin(LocalDateTime now) {
        this.lastLoginAt = now;
    }
}
