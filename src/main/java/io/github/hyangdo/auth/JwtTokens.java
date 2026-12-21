package io.github.hyangdo.auth;

import java.time.Instant;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

@Component
public class JwtTokens {
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    JwtTokens(JwtEncoder encoder, JwtProperties properties) {
        this.encoder = encoder;
        this.properties = properties;
    }

    // subject는 Principal.getName()으로 쓰이는 login_id다.
    public String issue(String loginId) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .subject(loginId)
                .issuedAt(now)
                .expiresAt(now.plus(properties.expiry()))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
