package io.github.hyangdo.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:auth;MODE=MySQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.sql.init.mode=never"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class JwtAuthTest {
    @Autowired JwtTokens tokens;
    @Autowired JdbcTemplate db;
    MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        db.execute("CREATE TABLE member(member_id BIGINT PRIMARY KEY, login_id VARCHAR(30), status VARCHAR(20), nickname VARCHAR(30), role VARCHAR(10))");
        db.execute("INSERT INTO member VALUES(1,'tester','ACTIVE','작성자','USER'), (2,'gone','WITHDRAWN','탈퇴','USER')");
        new ResourceDatabasePopulator(new ClassPathResource("course.sql")).execute(db.getDataSource());
    }

    @Test
    void 유효한_토큰으로_회원_API를_호출한다() throws Exception {
        mvc.perform(get("/api/courses?mine=true").header("Authorization", "Bearer " + tokens.issue("tester")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void 토큰이_없거나_유효하지_않으면_401() throws Exception {
        mvc.perform(get("/api/courses?mine=true"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(get("/api/courses?mine=true").header("Authorization", "Bearer invalid.token.value"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 탈퇴한_회원의_토큰은_401() throws Exception {
        mvc.perform(get("/api/courses?mine=true").header("Authorization", "Bearer " + tokens.issue("gone")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 공개_API는_토큰_없이_호출한다() throws Exception {
        mvc.perform(get("/api/courses")).andExpect(status().isOk());
    }
}
