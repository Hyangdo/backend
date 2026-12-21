package io.github.hyangdo.auth;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

// 요청마다 토큰의 회원이 활동 상태인지 확인하고 현재 역할을 권한으로 쓴다.
@Component
public class ActiveMemberJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final AuthMemberMapper mapper;

    ActiveMemberJwtConverter(AuthMemberMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        String role = mapper.activeRole(jwt.getSubject());
        if (role == null) {
            throw new InvalidBearerTokenException("활동 중인 회원이 아닙니다.");
        }
        return new JwtAuthenticationToken(jwt, AuthorityUtils.createAuthorityList("ROLE_" + role), jwt.getSubject());
    }

    @Mapper
    interface AuthMemberMapper {
        @Select("SELECT role FROM member WHERE login_id = #{loginId} AND status = 'ACTIVE'")
        String activeRole(String loginId);
    }
}
