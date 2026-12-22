package io.github.hyangdo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:boards;MODE=MySQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.sql.init.mode=never"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class BoardApiTest {
    private static final String FREE = """
            {"sidoCode":"47","title":"주말에 금오산 주차 어떤가요","content":"주차장이 넓은지 궁금합니다."}
            """;
    private static final String NOTICE = """
            {"title":"서비스 점검 안내","content":"12월 25일 새벽에 점검합니다."}
            """;
    @Autowired JdbcTemplate db;
    MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        db.execute("CREATE TABLE member(member_id BIGINT PRIMARY KEY, login_id VARCHAR(30), status VARCHAR(20), nickname VARCHAR(30), role VARCHAR(10))");
        db.execute("INSERT INTO member VALUES(1,'tester','ACTIVE','작성자','USER'),(2,'reader','ACTIVE','독자','USER'),(3,'admin','ACTIVE','관리자','ADMIN')");
        new ResourceDatabasePopulator(new ClassPathResource("board.sql")).execute(db.getDataSource());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body) throws Exception {
        return mvc.perform(request.contentType("application/json").content(body));
    }

    @Test
    void 자유게시판_작성과_비회원_열람() throws Exception {
        send(post("/api/free-posts"), FREE).andExpect(status().isUnauthorized());
        send(post("/api/free-posts").with(user("tester")), FREE.replace("\"47\"", "\"99\""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("sidoCode"));
        send(post("/api/free-posts").with(user("tester")), FREE)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.freePostId").value(1));

        mvc.perform(get("/api/free-posts")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].freePostId").value(1))
                .andExpect(jsonPath("$.items[0].author.nickname").value("작성자"))
                .andExpect(jsonPath("$.items[0].content").doesNotExist())
                .andExpect(jsonPath("$.items[0].updatedAt").doesNotExist());
        mvc.perform(get("/api/free-posts/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("주차장이 넓은지 궁금합니다."))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
        mvc.perform(get("/api/free-posts/9")).andExpect(status().isNotFound());

        db.update("UPDATE member SET status='WITHDRAWN' WHERE member_id=1");
        mvc.perform(get("/api/free-posts/1")).andExpect(jsonPath("$.author.nickname").value("탈퇴한 회원"));
    }

    @Test
    void 자유게시판_목록_필터와_최신순() throws Exception {
        send(post("/api/free-posts").with(user("tester")), FREE).andExpect(status().isCreated());
        send(post("/api/free-posts").with(user("reader")), FREE.replace("\"47\"", "\"11\"").replace("금오산", "남산"))
                .andExpect(status().isCreated());
        db.update("UPDATE free_post SET created_at='2026-12-01 10:00:00' WHERE free_post_id=2");

        mvc.perform(get("/api/free-posts")).andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].freePostId").value(1));
        mvc.perform(get("/api/free-posts?sidoCode=11")).andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].freePostId").value(2));
        mvc.perform(get("/api/free-posts?sidoCode=11,47")).andExpect(jsonPath("$.totalCount").value(2));
        mvc.perform(get("/api/free-posts?sidoCode=1x")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/free-posts?keyword=금오산")).andExpect(jsonPath("$.totalCount").value(1));
        mvc.perform(get("/api/free-posts?mine=true")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/free-posts?mine=true").with(user("reader")))
                .andExpect(jsonPath("$.totalCount").value(1)).andExpect(jsonPath("$.items[0].freePostId").value(2));
        mvc.perform(get("/api/free-posts?page=2&size=2")).andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void 자유게시판은_작성자만_수정하고_작성자와_운영자만_삭제한다() throws Exception {
        send(post("/api/free-posts").with(user("tester")), FREE).andExpect(status().isCreated());
        send(post("/api/free-posts").with(user("tester")), FREE).andExpect(status().isCreated());
        String edited = FREE.replace("주말에", "평일에");

        send(put("/api/free-posts/1").with(user("admin")), edited).andExpect(status().isForbidden());
        send(put("/api/free-posts/1").with(user("tester")), edited).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("평일에 금오산 주차 어떤가요"))
                .andExpect(jsonPath("$.content").isNotEmpty());
        send(put("/api/free-posts/9").with(user("tester")), edited).andExpect(status().isNotFound());

        mvc.perform(delete("/api/free-posts/1").with(user("reader"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/free-posts/1").with(user("tester"))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/free-posts/2").with(user("admin"))).andExpect(status().isNoContent());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM free_post", Integer.class)).isZero();
    }

    @Test
    void 공지사항은_누구나_읽고_운영자만_쓴다() throws Exception {
        send(post("/api/notices"), NOTICE).andExpect(status().isUnauthorized());
        send(post("/api/notices").with(user("tester").roles("USER")), NOTICE)
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        send(post("/api/notices").with(user("admin").roles("ADMIN")), NOTICE.replace("서비스 점검 안내", ""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("title"));
        send(post("/api/notices").with(user("admin").roles("ADMIN")), NOTICE)
                .andExpect(status().isCreated()).andExpect(jsonPath("$.noticeId").value(1));
        send(post("/api/notices").with(user("admin").roles("ADMIN")), NOTICE.replace("서비스", "새"))
                .andExpect(status().isCreated());
        db.update("UPDATE notice SET created_at='2026-12-01 10:00:00' WHERE notice_id=1");

        mvc.perform(get("/api/notices")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].noticeId").value(2))
                .andExpect(jsonPath("$.items[0].content").doesNotExist());
        mvc.perform(get("/api/notices/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.content").value("12월 25일 새벽에 점검합니다."))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
        mvc.perform(get("/api/notices/9")).andExpect(status().isNotFound());

        send(put("/api/notices/1").with(user("tester").roles("USER")), NOTICE).andExpect(status().isForbidden());
        send(put("/api/notices/1").with(user("admin").roles("ADMIN")), NOTICE.replace("서비스", "정기"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("정기 점검 안내"));
        send(put("/api/notices/9").with(user("admin").roles("ADMIN")), NOTICE).andExpect(status().isNotFound());

        mvc.perform(delete("/api/notices/1").with(user("tester").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/notices/1").with(user("admin").roles("ADMIN"))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/notices/1").with(user("admin").roles("ADMIN"))).andExpect(status().isNotFound());
    }
}
