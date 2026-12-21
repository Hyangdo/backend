package io.github.hyangdo.member;

import java.security.Principal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class MemberController {
    private final MemberService service;

    MemberController(MemberService service) {
        this.service = service;
    }

    @PostMapping("/auth/login")
    MemberResponse.Login login(@Valid @RequestBody MemberRequest.Login request) {
        return service.login(request);
    }

    // 토큰은 클라이언트가 지운다.
    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout() {}

    @GetMapping("/members/check-id")
    MemberResponse.Availability checkId(
            @RequestParam @Pattern(regexp = MemberRequest.LOGIN_ID, message = MemberRequest.LOGIN_ID_MESSAGE)
            String loginId) {
        return new MemberResponse.Availability(service.available(loginId));
    }

    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    MemberResponse.Created signup(@Valid @RequestBody MemberRequest.Signup request) {
        return new MemberResponse.Created(service.signup(request));
    }

    @GetMapping("/members/me")
    MemberResponse me(Principal principal) {
        return service.me(principal.getName());
    }

    @PatchMapping("/members/me")
    MemberResponse update(Principal principal, @Valid @RequestBody MemberRequest.Update request) {
        return service.update(principal.getName(), request);
    }

    @DeleteMapping("/members/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void withdraw(Principal principal, @Valid @RequestBody MemberRequest.Withdraw request) {
        service.withdraw(principal.getName(), request);
    }
}
