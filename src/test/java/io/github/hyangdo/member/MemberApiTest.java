package io.github.hyangdo.member;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:members;MODE=MySQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.sql.init.mode=never"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class MemberApiTest {
    private static final String SIGNUP = """
            {"loginId":"gumi01","password":"password1!","nickname":"금오산지기"}
            """;
    @Autowired JdbcTemplate db;
    MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        db.execute("""
                CREATE TABLE member(
                    member_id BIGINT AUTO_INCREMENT PRIMARY KEY,
                    login_id VARCHAR(30) NOT NULL UNIQUE,
                    password_hash VARCHAR(100) NOT NULL,
                    nickname VARCHAR(30) NOT NULL,
                    role VARCHAR(10) NOT NULL DEFAULT 'USER',
                    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
                    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    withdrawn_at DATETIME NULL)
                """);
    }

    private ResultActions json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               String body) throws Exception {
        return mvc.perform(request.contentType("application/json").content(body));
    }

    private String login(String password) throws Exception {
        String body = json(post("/api/auth/login"), "{\"loginId\":\"gumi01\",\"password\":\"" + password + "\"}")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    @Test
    void 가입한_계정으로_로그인해_내_정보를_조회한다() throws Exception {
        mvc.perform(get("/api/members/check-id?loginId=gumi01")).andExpect(jsonPath("$.available").value(true));
        json(post("/api/members"), SIGNUP).andExpect(status().isCreated()).andExpect(jsonPath("$.memberId").value(1));
        assertThat(db.queryForObject("SELECT password_hash FROM member", String.class)).startsWith("$2");
        mvc.perform(get("/api/members/check-id?loginId=gumi01")).andExpect(jsonPath("$.available").value(false));

        json(post("/api/auth/login"), "{\"loginId\":\"gumi01\",\"password\":\"password1!\"}")
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.member.loginId").value("gumi01"))
                .andExpect(jsonPath("$.member.role").value("USER"))
                .andExpect(jsonPath("$.member.createdAt").doesNotExist());
        String token = login("password1!");
        mvc.perform(get("/api/members/me").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nickname").value("금오산지기"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        mvc.perform(post("/api/auth/logout").header("Authorization", token)).andExpect(status().isNoContent());
    }

    @Test
    void 가입_입력을_검증하고_중복_아이디는_409() throws Exception {
        json(post("/api/members"), SIGNUP.replace("gumi01", "Gu")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("loginId"));
        json(post("/api/members"), SIGNUP.replace("password1!", "short")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("password"));
        json(post("/api/members"), SIGNUP.replace("금오산지기", " ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("nickname"));
        mvc.perform(get("/api/members/check-id?loginId=a b")).andExpect(status().isBadRequest());

        json(post("/api/members"), SIGNUP).andExpect(status().isCreated());
        json(post("/api/members"), SIGNUP).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOGIN_ID_TAKEN"));
    }

    @Test
    void 로그인_실패는_401() throws Exception {
        json(post("/api/members"), SIGNUP).andExpect(status().isCreated());
        json(post("/api/auth/login"), "{\"loginId\":\"gumi01\",\"password\":\"wrong-pass\"}")
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
        json(post("/api/auth/login"), "{\"loginId\":\"nobody\",\"password\":\"password1!\"}")
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
    }

    @Test
    void 닉네임과_비밀번호를_수정한다() throws Exception {
        json(post("/api/members"), SIGNUP).andExpect(status().isCreated());
        String token = login("password1!");

        json(patch("/api/members/me").header("Authorization", token), "{\"nickname\":\"새 닉네임\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.nickname").value("새 닉네임"))
                .andExpect(jsonPath("$.loginId").value("gumi01"));
        json(patch("/api/members/me").header("Authorization", token), "{\"newPassword\":\"newpass12\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("currentPassword"));
        json(patch("/api/members/me").header("Authorization", token),
                "{\"currentPassword\":\"wrong-pass\",\"newPassword\":\"newpass12\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));
        json(patch("/api/members/me").header("Authorization", token),
                "{\"currentPassword\":\"password1!\",\"newPassword\":\"newpass12\",\"loginId\":\"other\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.loginId").value("gumi01"));
        login("newpass12");
    }

    @Test
    void 탈퇴하면_로그인과_기존_토큰과_재가입이_막힌다() throws Exception {
        json(post("/api/members"), SIGNUP).andExpect(status().isCreated());
        String token = login("password1!");

        json(delete("/api/members/me").header("Authorization", token), "{\"password\":\"wrong-pass\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));
        json(delete("/api/members/me").header("Authorization", token), "{\"password\":\"password1!\"}")
                .andExpect(status().isNoContent());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM member WHERE status='WITHDRAWN' AND withdrawn_at IS NOT NULL",
                Integer.class)).isEqualTo(1);

        mvc.perform(get("/api/members/me").header("Authorization", token)).andExpect(status().isUnauthorized());
        json(post("/api/auth/login"), "{\"loginId\":\"gumi01\",\"password\":\"password1!\"}")
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
        json(post("/api/members"), SIGNUP).andExpect(status().isConflict());
    }
}
