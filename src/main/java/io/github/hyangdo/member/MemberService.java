package io.github.hyangdo.member;

import java.util.List;

import io.github.hyangdo.auth.JwtTokens;
import io.github.hyangdo.common.api.ApiError;
import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class MemberService {
    private final MemberMapper mapper;
    private final PasswordEncoder encoder;
    private final JwtTokens tokens;

    MemberService(MemberMapper mapper, PasswordEncoder encoder, JwtTokens tokens) {
        this.mapper = mapper;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    @Transactional(readOnly = true)
    public boolean available(String loginId) {
        return mapper.countLoginId(loginId) == 0;
    }

    @Transactional
    public long signup(MemberRequest.Signup request) {
        if (!available(request.loginId())) throw new ApiException(ErrorCode.LOGIN_ID_TAKEN);
        var key = new MemberMapper.GeneratedKey();
        try {
            mapper.insert(request, encoder.encode(request.password()), key);
        } catch (DuplicateKeyException e) {
            // 중복 확인 뒤 같은 아이디로 동시에 가입한 경우
            throw new ApiException(ErrorCode.LOGIN_ID_TAKEN);
        }
        return key.memberId;
    }

    @Transactional(readOnly = true)
    public MemberResponse.Login login(MemberRequest.Login request) {
        var account = mapper.find(request.loginId());
        if (account == null || !"ACTIVE".equals(account.status())
                || !encoder.matches(request.password(), account.passwordHash())) {
            throw new ApiException(ErrorCode.LOGIN_FAILED);
        }
        var member = new MemberResponse.Summary(account.memberId(), account.loginId(),
                account.nickname(), account.role());
        return new MemberResponse.Login(tokens.issue(account.loginId()), member);
    }

    @Transactional(readOnly = true)
    public MemberResponse me(String loginId) {
        var me = mapper.me(loginId);
        if (me == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        return me;
    }

    @Transactional
    public MemberResponse update(String loginId, MemberRequest.Update request) {
        var account = active(loginId);
        String passwordHash = null;
        if (request.newPassword() != null) {
            if (request.currentPassword() == null || request.currentPassword().isEmpty()) {
                throw new ApiException(ErrorCode.VALIDATION_FAILED,
                        List.of(new ApiError.FieldError("currentPassword", "현재 비밀번호를 입력해 주세요.")));
            }
            checkPassword(account, request.currentPassword());
            passwordHash = encoder.encode(request.newPassword());
        }
        mapper.update(account.memberId(), request.nickname(), passwordHash);
        return me(loginId);
    }

    @Transactional
    public void withdraw(String loginId, MemberRequest.Withdraw request) {
        var account = active(loginId);
        checkPassword(account, request.password());
        mapper.withdraw(account.memberId());
    }

    private MemberMapper.Account active(String loginId) {
        var account = mapper.lockActive(loginId);
        if (account == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        return account;
    }

    private void checkPassword(MemberMapper.Account account, String password) {
        if (!encoder.matches(password, account.passwordHash())) throw new ApiException(ErrorCode.PASSWORD_MISMATCH);
    }
}
