package io.github.hyangdo.common.api;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    INVALID_REQUEST(400, "요청 형식을 확인해 주세요."),
    VALIDATION_FAILED(400, "입력값을 확인해 주세요."),
    PASSWORD_MISMATCH(400, "현재 비밀번호가 일치하지 않습니다."),
    UNAUTHORIZED(401, "인증이 필요합니다."),
    LOGIN_FAILED(401, "아이디 또는 비밀번호를 확인해 주세요."),
    FORBIDDEN(403, "접근 권한이 없습니다."),
    NOT_FOUND(404, "요청한 대상을 찾을 수 없습니다."),
    REGION_NOT_FOUND(404, "지역을 찾을 수 없습니다."),
    METHOD_NOT_ALLOWED(405, "지원하지 않는 요청 방식입니다."),
    NOT_ACCEPTABLE(406, "요청한 응답 형식을 지원하지 않습니다."),
    LOGIN_ID_TAKEN(409, "이미 사용 중인 아이디입니다."),
    FILE_TOO_LARGE(413, "파일 크기는 1MB 이하여야 합니다."),
    UNSUPPORTED_MEDIA_TYPE(415, "지원하지 않는 콘텐츠 형식입니다."),
    COURSE_FILE_INVALID(422, "길 파일의 내용을 확인해 주세요."),
    AI_NO_CANDIDATES(422, "해당 지역에 추천할 장소가 없습니다."),
    INTERNAL_SERVER_ERROR(500, "요청 처리 중 오류가 발생했습니다."),
    AI_BAD_RESPONSE(502, "AI 추천 결과를 처리할 수 없습니다."),
    AI_UNAVAILABLE(503, "현재 AI 추천 서비스를 이용할 수 없습니다.");

    private final int status;
    private final String message;
}
