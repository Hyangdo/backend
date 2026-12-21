package io.github.hyangdo.member;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// BCrypt는 72바이트까지만 쓰므로 비밀번호를 ASCII 64자 이하로 제한한다.
final class MemberRequest {
    static final String LOGIN_ID = "[a-z0-9_]{4,30}";
    static final String LOGIN_ID_MESSAGE = "아이디는 영문 소문자, 숫자, 밑줄로 4~30자여야 합니다.";
    static final String PASSWORD = "\\p{Graph}{8,64}";
    static final String PASSWORD_MESSAGE = "비밀번호는 공백 없는 영문, 숫자, 특수문자로 8~64자여야 합니다.";
    static final String NICKNAME = "(?s).*\\S.*";
    static final String NICKNAME_MESSAGE = "닉네임은 공백이 아닌 1~30자여야 합니다.";

    private MemberRequest() {}

    record Signup(
            @NotBlank @Pattern(regexp = LOGIN_ID, message = LOGIN_ID_MESSAGE) String loginId,
            @NotBlank @Pattern(regexp = PASSWORD, message = PASSWORD_MESSAGE) String password,
            @NotBlank(message = NICKNAME_MESSAGE) @Size(max = 30, message = NICKNAME_MESSAGE) String nickname) {}

    record Login(@NotBlank String loginId, @NotBlank String password) {}

    // 바꿀 항목만 보낸다. loginId는 받지 않는다.
    record Update(
            @Size(max = 30, message = NICKNAME_MESSAGE) @Pattern(regexp = NICKNAME, message = NICKNAME_MESSAGE)
            String nickname,
            String currentPassword,
            @Pattern(regexp = PASSWORD, message = PASSWORD_MESSAGE) String newPassword) {}

    record Withdraw(@NotBlank String password) {}
}
