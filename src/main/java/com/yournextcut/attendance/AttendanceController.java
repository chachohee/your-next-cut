package com.yournextcut.attendance;

import com.yournextcut.attendance.dto.AttendanceResponse;
import com.yournextcut.visitor.CurrentVisitor;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 3.20 출석 체크 (F-17). 회원만 (아니면 401 MEMBER_LOGIN_REQUIRED) */
@RestController
@RequiredArgsConstructor
public class AttendanceController {

    /** 날짜 경계는 한국 시간 0시 (서버 시간대와 관계없이) */
    static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final AttendanceService attendanceService;

    @GetMapping("/api/me/attendance")
    public AttendanceResponse find(@CurrentVisitor UUID visitorId) {
        return attendanceService.find(visitorId, LocalDate.now(KOREA));
    }

    @PostMapping("/api/me/attendance")
    public AttendanceResponse attend(@CurrentVisitor UUID visitorId) {
        return attendanceService.attend(visitorId, LocalDate.now(KOREA), LocalDateTime.now());
    }
}
