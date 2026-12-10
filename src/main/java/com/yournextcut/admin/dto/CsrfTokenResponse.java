package com.yournextcut.admin.dto;

/** 프론트는 이 값을 메모리에 두고, 관리자 API의 POST·PATCH·DELETE마다 headerName 헤더로 보냄 */
public record CsrfTokenResponse(String headerName, String token) {
}
