package com.yournextcut.member.admin;

import com.yournextcut.member.admin.dto.AdminMemberResponse;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 회원 조회 (api.md 4.0-5). 권한 MEMBER_VIEW, 조회도 수정 이력에 남음 (AdminAuditFilter) */
@RestController
@RequestMapping("/api/admin/members")
@RequiredArgsConstructor
public class AdminMemberController {

    private final AdminMemberService adminMemberService;

    /** 회원번호(내 계정 › 로그인·동의 내역에 보이는 번호)로 찾음 */
    @GetMapping("/{id}")
    public AdminMemberResponse find(@PathVariable long id) {
        return adminMemberService.find(id, LocalDateTime.now());
    }
}
