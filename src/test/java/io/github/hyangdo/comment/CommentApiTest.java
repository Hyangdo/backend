package io.github.hyangdo.comment;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:comments;MODE=MySQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.sql.init.mode=never"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CommentApiTest {
    @Autowired JdbcTemplate db;
    MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        db.execute("CREATE TABLE member(member_id BIGINT PRIMARY KEY, login_id VARCHAR(30), status VARCHAR(20), nickname VARCHAR(30), role VARCHAR(10))");
        db.execute("INSERT INTO member VALUES(1,'tester','ACTIVE','작성자','USER'),(2,'reader','ACTIVE','독자','USER'),(3,'admin','ACTIVE','관리자','ADMIN')");
        var populator = new ResourceDatabasePopulator(new ClassPathResource("course.sql"),
                new ClassPathResource("place_post.sql"), new ClassPathResource("board.sql"),
                new ClassPathResource("comment.sql"));
        populator.execute(db.getDataSource());
        db.execute("INSERT INTO course(course_id, member_id, sido_code, title, visibility) VALUES (1, 1, '47', '구미 산책', 'PUBLIC'), (2, 1, '47', '비밀 길', 'PRIVATE')");
        db.execute("INSERT INTO place_post(post_id, member_id, sido_code, category, title, content, place_name, lat, lng) VALUES (1, 1, '47', 'FOOD', '국밥', '든든', '역전 국밥', 36.1, 128.3)");
        db.execute("INSERT INTO free_post(free_post_id, member_id, sido_code, title, content) VALUES (1, 1, '47', '주차 질문', '자리가 있을까요?')");
    }

    private ResultActions write(String login, String path, String content) throws Exception {
        return mvc.perform(post(path).with(user(login)).contentType("application/json")
                .content("{\"content\":\"" + content + "\"}"));
    }

    @Test
    void 길과_장소_글에_후기를_쓰고_누구나_읽는다() throws Exception {
        write("reader", "/api/courses/1/comments", " 걷기 편했어요 ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.commentId").value(1));
        write("tester", "/api/courses/1/comments", "감사합니다").andExpect(status().isCreated());
        write("reader", "/api/place-posts/1/comments", "맛있어요").andExpect(status().isCreated());
        db.update("UPDATE comment SET created_at='2026-12-01 10:00:00' WHERE comment_id=1");

        mvc.perform(get("/api/courses/1/comments")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].content").value("감사합니다"))
                .andExpect(jsonPath("$.items[1].content").value("걷기 편했어요"))
                .andExpect(jsonPath("$.items[1].author.nickname").value("독자"))
                .andExpect(jsonPath("$.items[1].createdAt").isNotEmpty());
        mvc.perform(get("/api/courses/1/comments?size=1&page=2"))
                .andExpect(jsonPath("$.items[0].commentId").value(1));
        mvc.perform(get("/api/place-posts/1/comments")).andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].content").value("맛있어요"));

        db.update("UPDATE member SET status='WITHDRAWN' WHERE member_id=2");
        mvc.perform(get("/api/place-posts/1/comments"))
                .andExpect(jsonPath("$.items[0].author.nickname").value("탈퇴한 회원"));
    }

    @Test
    void 자유게시판_글에_댓글을_쓰고_읽고_글이_지워지면_함께_지워진다() throws Exception {
        mvc.perform(post("/api/free-posts/1/comments").contentType("application/json").content("{\"content\":\"댓글\"}"))
                .andExpect(status().isUnauthorized());
        write("reader", "/api/free-posts/1/comments", " 오전에는 자리 있어요 ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.commentId").value(1));
        write("reader", "/api/courses/1/comments", "길 후기").andExpect(status().isCreated());
        write("reader", "/api/free-posts/9/comments", "댓글").andExpect(status().isNotFound());
        mvc.perform(get("/api/free-posts/9/comments")).andExpect(status().isNotFound());

        // 방문자도 읽는다. 다른 대상의 후기는 섞이지 않는다.
        mvc.perform(get("/api/free-posts/1/comments")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].content").value("오전에는 자리 있어요"))
                .andExpect(jsonPath("$.items[0].author.nickname").value("독자"));
        mvc.perform(get("/api/courses/1/comments")).andExpect(jsonPath("$.totalCount").value(1));

        mvc.perform(delete("/api/comments/1").with(user("tester"))).andExpect(status().isForbidden());
        db.update("DELETE FROM free_post WHERE free_post_id=1");
        assertThat(db.queryForObject("SELECT COUNT(*) FROM comment", Integer.class)).isEqualTo(1);
    }

    @Test
    void 입력과_대상을_확인한다() throws Exception {
        mvc.perform(post("/api/courses/1/comments").contentType("application/json").content("{\"content\":\"후기\"}"))
                .andExpect(status().isUnauthorized());
        write("reader", "/api/courses/1/comments", " ").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("content"));
        write("reader", "/api/courses/1/comments", "가".repeat(501)).andExpect(status().isBadRequest());
        write("reader", "/api/courses/9/comments", "후기").andExpect(status().isNotFound());
        write("reader", "/api/place-posts/9/comments", "후기").andExpect(status().isNotFound());
        mvc.perform(get("/api/place-posts/9/comments")).andExpect(status().isNotFound());

        // 나만 보기인 남의 길은 없는 것으로 본다. 작성자는 쓸 수 있다.
        write("reader", "/api/courses/2/comments", "후기").andExpect(status().isNotFound());
        mvc.perform(get("/api/courses/2/comments")).andExpect(status().isNotFound());
        write("tester", "/api/courses/2/comments", "메모").andExpect(status().isCreated());
        mvc.perform(get("/api/courses/2/comments").with(user("tester"))).andExpect(jsonPath("$.totalCount").value(1));
    }

    @Test
    void 작성자와_운영자만_지우고_대상이_지워지면_함께_지워진다() throws Exception {
        write("reader", "/api/courses/1/comments", "하나").andExpect(status().isCreated());
        write("reader", "/api/courses/1/comments", "둘").andExpect(status().isCreated());
        write("reader", "/api/place-posts/1/comments", "셋").andExpect(status().isCreated());

        mvc.perform(delete("/api/comments/1")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/comments/1").with(user("tester"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/comments/1").with(user("reader"))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/comments/2").with(user("admin"))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/comments/2").with(user("admin"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/courses/1/comments")).andExpect(jsonPath("$.totalCount").value(0));

        db.update("DELETE FROM place_post WHERE post_id=1");
        assertThat(db.queryForObject("SELECT COUNT(*) FROM comment", Integer.class)).isZero();
    }
}
