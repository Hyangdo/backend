package io.github.hyangdo.member;

import java.time.LocalDateTime;

record MemberResponse(long memberId, String loginId, String nickname, String role, LocalDateTime createdAt) {
    record Summary(long memberId, String loginId, String nickname, String role) {}

    record Login(String accessToken, Summary member) {}

    record Created(long memberId) {}

    record Availability(boolean available) {}
}
