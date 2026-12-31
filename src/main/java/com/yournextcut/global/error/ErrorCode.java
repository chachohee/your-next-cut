package com.yournextcut.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/** API 에러 코드. 응답의 code 필드로 내려가고, 프론트는 이 값으로 분기함. (docs/02-design/api.md 1장) */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 값이 올바르지 않습니다."),
    CHOICE_NOT_IN_CURRENT_SCENE(HttpStatus.BAD_REQUEST, "이 선택지는 현재 장면에서 고를 수 없습니다."),
    SCENE_NOT_AUTO_ADVANCE(HttpStatus.BAD_REQUEST, "선택지를 골라야 넘어갈 수 있는 장면입니다."),
    SCENE_LOCKED(HttpStatus.BAD_REQUEST, "자물쇠를 풀어야 넘어갈 수 있는 장면입니다."),
    SCENE_NOT_LOCKED(HttpStatus.BAD_REQUEST, "자물쇠가 없는 장면입니다."),
    SCENE_NOT_IN_EPISODE(HttpStatus.BAD_REQUEST, "같은 회차의 장면만 연결할 수 있습니다."),
    ADMIN_PASSWORD_INVALID(HttpStatus.BAD_REQUEST, "비밀번호를 바꿀 수 없습니다."),
    MEDIA_TYPE_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "올릴 수 없는 파일 형식입니다."),
    MEDIA_TOO_LARGE(HttpStatus.BAD_REQUEST, "파일이 너무 큽니다."),
    POINT_INSUFFICIENT(HttpStatus.BAD_REQUEST, "포인트가 부족합니다."),
    PUSH_ENDPOINT_INVALID(HttpStatus.BAD_REQUEST, "알림을 받을 수 없는 구독 정보입니다."),
    PUSH_MARKETING_CONSENT_REQUIRED(HttpStatus.BAD_REQUEST, "새 작품·출석 알림은 광고성 알림 수신에 동의해야 받을 수 있습니다."),
    VISITOR_NOT_FOUND(HttpStatus.UNAUTHORIZED, "방문자 정보가 없습니다."),
    MEMBER_LOGIN_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    MEMBER_REAUTH_REQUIRED(HttpStatus.UNAUTHORIZED, "포인트를 쓰려면 다시 로그인해야 합니다."),
    ADMIN_UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "관리자 로그인이 필요합니다."),
    ADMIN_LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "아이디 또는 비밀번호가 올바르지 않습니다."),
    ADMIN_TWO_FACTOR_CODE_INVALID(HttpStatus.UNAUTHORIZED, "인증 숫자가 맞지 않거나 이미 쓴 숫자입니다."),
    CSRF_TOKEN_INVALID(HttpStatus.FORBIDDEN, "CSRF 토큰이 없거나 올바르지 않습니다."),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "권한이 없습니다."),
    PASSWORD_CHANGE_REQUIRED(HttpStatus.FORBIDDEN, "임시 비밀번호로 로그인했습니다. 비밀번호를 먼저 바꾸세요."),
    SESSION_NOT_OWNED(HttpStatus.FORBIDDEN, "다른 방문자의 플레이 세션입니다."),
    EPISODE_NOT_PURCHASED(HttpStatus.FORBIDDEN, "유료 회차는 포인트로 연 뒤에 볼 수 있습니다."),
    GENRE_NOT_FOUND(HttpStatus.NOT_FOUND, "장르를 찾을 수 없습니다."),
    STORY_NOT_FOUND(HttpStatus.NOT_FOUND, "작품을 찾을 수 없습니다."),
    EPISODE_NOT_FOUND(HttpStatus.NOT_FOUND, "회차를 찾을 수 없습니다."),
    SCENE_NOT_FOUND(HttpStatus.NOT_FOUND, "장면을 찾을 수 없습니다."),
    CHOICE_NOT_FOUND(HttpStatus.NOT_FOUND, "선택지를 찾을 수 없습니다."),
    ADMIN_ACCOUNT_NOT_FOUND(HttpStatus.NOT_FOUND, "관리자 계정을 찾을 수 없습니다."),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "회원을 찾을 수 없습니다."),
    SESSION_NOT_FOUND(HttpStatus.NOT_FOUND, "플레이 세션을 찾을 수 없습니다."),
    PROVIDER_NOT_FOUND(HttpStatus.NOT_FOUND, "지원하지 않는 로그인 방식입니다."),
    PUSH_SUBSCRIPTION_NOT_FOUND(HttpStatus.NOT_FOUND, "이 기기의 알림 설정이 없습니다."),
    PUSH_NOT_CONFIGURED(HttpStatus.NOT_FOUND, "알림 기능이 꺼져 있습니다."),
    SESSION_FINISHED(HttpStatus.CONFLICT, "이미 엔딩에 도달한 세션입니다."),
    PREVIOUS_EPISODE_NOT_FINISHED(HttpStatus.CONFLICT, "앞 화를 끝내야 다음 화를 시작할 수 있습니다."),
    GRAPH_INVALID(HttpStatus.CONFLICT, "그래프 검증을 통과하지 못해 공개할 수 없습니다."),
    EPISODE_PUBLISHED(HttpStatus.CONFLICT, "공개된 회차는 문구와 미디어만 수정할 수 있습니다."),
    STORY_STATUS_CONFLICT(HttpStatus.CONFLICT, "공개된 작품만 비공개로, 비공개 작품만 다시 공개할 수 있습니다."),
    SCENE_CODE_DUPLICATE(HttpStatus.CONFLICT, "이 회차에 이미 있는 장면 번호입니다."),
    GENRE_CODE_DUPLICATE(HttpStatus.CONFLICT, "이미 있는 장르 코드입니다."),
    GENRE_IN_USE(HttpStatus.CONFLICT, "작품에 쓰이고 있는 장르는 삭제할 수 없습니다."),
    ADMIN_USERNAME_DUPLICATE(HttpStatus.CONFLICT, "이미 있는 아이디입니다."),
    ADMIN_TWO_FACTOR_ALREADY_ON(HttpStatus.CONFLICT, "2단계 인증이 이미 켜져 있습니다."),
    ADMIN_TWO_FACTOR_SETUP_REQUIRED(HttpStatus.CONFLICT, "2단계 인증 등록을 처음부터 다시 하세요."),
    CONCURRENT_EDIT(HttpStatus.CONFLICT, "동시에 같은 내용을 저장했습니다. 다시 시도하세요."),
    CONCURRENT_CHOICE(HttpStatus.CONFLICT, "같은 세션에 선택이 동시에 들어왔습니다."),
    POINT_ALREADY_USED(HttpStatus.CONFLICT, "이미 처리된 포인트 사용입니다."),
    EPISODE_ALREADY_PURCHASED(HttpStatus.CONFLICT, "이미 연 회차입니다."),
    ALREADY_ATTENDED(HttpStatus.CONFLICT, "오늘은 이미 출석했습니다."),
    PUSH_QUIET_HOURS(HttpStatus.CONFLICT, "광고성 알림은 밤 9시부터 아침 8시까지 보낼 수 없습니다."),
    LOGIN_NOT_PENDING(HttpStatus.CONFLICT, "로그인 진행 정보가 없거나 만료되었습니다. 다시 로그인하세요."),
    ADMIN_LOGIN_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "로그인 실패가 많아 잠겼습니다. 15분 뒤에 다시 시도하세요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),
    ADMIN_TWO_FACTOR_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "2단계 인증 키(ADMIN_TWO_FACTOR_KEY)가 서버에 설정되지 않았습니다."),
    STORAGE_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "파일 저장소가 설정되지 않아 업로드할 수 없습니다."),
    SOCIAL_UNLINK_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "카카오 계정 연결을 끊지 못해 탈퇴하지 못했습니다. 잠시 뒤 다시 시도하세요.");

    private final HttpStatus status;
    private final String message;
}
