package io.github.hyangdo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:courses;MODE=MySQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.sql.init.mode=never"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CourseCreationTest {
    private static final String BODY = """
            {"title":"구미 여행","sidoCode":"47","visibility":"PRIVATE","hashtags":["가족","단풍"],
             "items":[{"dayNo":1,"visitOrder":1,"lat":36.12,"lng":128.33,"placeName":"구미역","visitTime":"09:30"},
                      {"dayNo":2,"visitOrder":1,"lat":36.1,"lng":128.3,"placeName":"금오산","stayMinutes":90}]}
            """;
    @Autowired JdbcTemplate db;
    MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        db.execute("CREATE TABLE member(member_id BIGINT PRIMARY KEY, login_id VARCHAR(30), status VARCHAR(20), nickname VARCHAR(30), role VARCHAR(10))");
        db.execute("INSERT INTO member VALUES(9,'tester','ACTIVE','작성자','USER')");
        // 길의 장소는 좌표가 같은 장소 추천 글의 사진을 함께 읽는다.
        new ResourceDatabasePopulator(new ClassPathResource("course.sql"),
                new ClassPathResource("place_post.sql")).execute(db.getDataSource());
    }

    private ResultActions save(String body) throws Exception {
        return mvc.perform(post("/api/courses").with(user("tester")).with(csrf())
                .contentType("application/json").content(body));
    }

    @Test
    void savesDaysAndAuthor() throws Exception {
        save(BODY).andExpect(status().isCreated()).andExpect(jsonPath("$.courseId").value(1));
        assertThat(db.queryForObject("SELECT hashtags FROM course WHERE member_id=9 AND visibility='PRIVATE'", String.class))
                .isEqualTo("가족 단풍");
        assertThat(db.queryForList("SELECT place_name FROM course_item WHERE course_id=1 ORDER BY day_no", String.class))
                .containsExactly("구미역", "금오산");
    }

    @Test
    void rejectsInvalidItems() throws Exception {
        save(BODY.replace("36.12","40")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("items[0].lat"));
        save(BODY.replace("dayNo\":2","dayNo\":1")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("items[1].visitOrder"));
        save(BODY.replace("09:30","24:00")).andExpect(status().isBadRequest());
        save(BODY.replace("가족","가 족")).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInactiveOrAnonymousMember() throws Exception {
        mvc.perform(post("/api/courses").with(csrf()).contentType("application/json").content(BODY))
                .andExpect(status().isUnauthorized());
        db.update("UPDATE member SET status='WITHDRAWN'");
        save(BODY).andExpect(status().isUnauthorized());
    }

    @Test
    void rollsBackCourseWhenItemFails() throws Exception {
        db.execute("ALTER TABLE course_item ADD CONSTRAINT limited_day CHECK(day_no=1)");
        save(BODY).andExpect(status().isInternalServerError());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM course", Integer.class)).isZero();
    }

    private void seed() throws Exception {
        db.execute("INSERT INTO member VALUES(10,'reader','ACTIVE','독자','USER'),(11,'admin','ACTIVE','관리자','ADMIN')");
        save(BODY.replace("PRIVATE","PUBLIC")).andExpect(status().isCreated());
        save(BODY).andExpect(status().isCreated());
    }

    @Test
    void filtersPagesAndCountsPublicViews() throws Exception {
        seed();
        mvc.perform(get("/api/courses/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.viewCount").value(1)).andExpect(jsonPath("$.liked").value(false))
                .andExpect(jsonPath("$.items[0].visitTime").value("09:30"))
                .andExpect(jsonPath("$.items[1].dayNo").value(2));
        mvc.perform(get("/api/courses?keyword=단풍&sidoCode=47&sort=score&size=1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.items[0].items[1].placeName").value("금오산"));
        mvc.perform(get("/api/courses?page=2&size=1")).andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(get("/api/courses?mine=true")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/courses?mine=true").with(user("tester"))).andExpect(jsonPath("$.totalCount").value(2));
        mvc.perform(get("/api/courses?sort=invalid")).andExpect(status().isBadRequest());
        db.update("UPDATE member SET status='WITHDRAWN' WHERE member_id=9");
        mvc.perform(get("/api/courses/1")).andExpect(jsonPath("$.author.nickname").value("탈퇴한 회원"));
    }

    @Test
    void ranksByScoreThenRecencyAndFiltersBeforePaging() throws Exception {
        seed();
        save(BODY.replace("PRIVATE", "PUBLIC").replace("구미 여행", "서울 산책")
                .replace("47", "11").replace("단풍", "서울")).andExpect(status().isCreated());
        db.update("UPDATE course SET created_at='2026-12-01 10:00:00' WHERE course_id=1");
        db.update("UPDATE course SET created_at='2026-12-02 10:00:00', view_count=5 WHERE course_id=3");
        mvc.perform(put("/api/courses/1/like").with(user("reader")).with(csrf())).andExpect(status().isOk());
        mvc.perform(get("/api/courses?sort=score&size=1"))
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].courseId").value(3));
        mvc.perform(get("/api/courses/1")).andExpect(jsonPath("$.score").value(6));
        mvc.perform(get("/api/courses?sort=score&size=1&page=2"))
                .andExpect(jsonPath("$.items[0].courseId").value(3));
        mvc.perform(get("/api/courses?keyword=산책&sidoCode=47")).andExpect(jsonPath("$.totalCount").value(0));
        mvc.perform(get("/api/courses?keyword=산책&sidoCode=47,11")).andExpect(jsonPath("$.totalCount").value(1));
        mvc.perform(get("/api/courses?sidoCode=4")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/courses?mine=true").with(user("reader"))).andExpect(jsonPath("$.totalCount").value(0));

        // 내가 좋아요한 길만. 좋아요한 뒤 나만 보기로 바뀐 남의 길은 나오지 않는다.
        mvc.perform(get("/api/courses?liked=true")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/courses?liked=true").with(user("reader")))
                .andExpect(jsonPath("$.totalCount").value(1)).andExpect(jsonPath("$.items[0].courseId").value(1));
        mvc.perform(get("/api/courses?liked=true").with(user("tester"))).andExpect(jsonPath("$.totalCount").value(0));
        db.update("UPDATE course SET visibility='PRIVATE' WHERE course_id=1");
        mvc.perform(get("/api/courses?liked=true").with(user("reader"))).andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void enforcesVisibilityAndOwnership() throws Exception {
        seed();
        mvc.perform(get("/api/courses/2")).andExpect(status().isNotFound());
        mvc.perform(get("/api/courses/2").with(user("admin"))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/courses/2").with(user("admin")).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(put("/api/courses/2/like").with(user("reader")).with(csrf())).andExpect(status().isNotFound());
        mvc.perform(put("/api/courses/1").with(user("admin")).with(csrf())
                .contentType("application/json").content(BODY)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/courses/1").with(user("reader")).with(csrf())).andExpect(status().isForbidden());
        mvc.perform(delete("/api/courses/2").with(user("tester")).with(csrf())).andExpect(status().isNoContent());
        mvc.perform(get("/api/courses/2").with(user("tester"))).andExpect(status().isNotFound());
    }

    @Test
    void replacesItemsAndRollsBackFailedUpdate() throws Exception {
        seed();
        mvc.perform(put("/api/courses/1").with(user("tester")).with(csrf()).contentType("application/json")
                .content(BODY.replace("구미역","새 장소"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].placeName").value("새 장소"))
                .andExpect(jsonPath("$.visibility").value("PRIVATE")).andExpect(jsonPath("$.viewCount").value(0));
        mvc.perform(get("/api/courses/1")).andExpect(status().isNotFound());
        db.execute("ALTER TABLE course_item ADD CONSTRAINT no_bad CHECK(place_name <> 'bad')");
        mvc.perform(put("/api/courses/1").with(user("tester")).with(csrf()).contentType("application/json")
                .content(BODY.replace("구미역","bad").replace("PRIVATE","PUBLIC"))).andExpect(status().isInternalServerError());
        mvc.perform(get("/api/courses/1").with(user("tester")))
                .andExpect(jsonPath("$.items[0].placeName").value("새 장소"))
                .andExpect(jsonPath("$.visibility").value("PRIVATE"));
    }

    @Test
    void idempotentLikesScoreAndCascade() throws Exception {
        seed();
        String like = "/api/courses/1/like";
        mvc.perform(put(like).with(csrf())).andExpect(status().isUnauthorized());
        for (int i=0;i<2;i++) {
            mvc.perform(put(like).with(user("reader")).with(csrf())).andExpect(status().isOk())
                    .andExpect(jsonPath("$.likeCount").value(1)).andExpect(jsonPath("$.liked").value(true));
        }
        mvc.perform(get("/api/courses/1").with(user("reader")))
                .andExpect(jsonPath("$.score").value(6)).andExpect(jsonPath("$.liked").value(true));
        mvc.perform(put(like).with(user("admin")).with(csrf())).andExpect(jsonPath("$.likeCount").value(2));
        for (int i=0;i<2;i++) {
            mvc.perform(delete(like).with(user("reader")).with(csrf())).andExpect(jsonPath("$.likeCount").value(1))
                    .andExpect(jsonPath("$.liked").value(false));
        }
        mvc.perform(delete("/api/courses/1").with(user("admin")).with(csrf())).andExpect(status().isNoContent());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM course_like", Integer.class)).isZero();
        assertThat(db.queryForObject("SELECT COUNT(*) FROM course_item WHERE course_id=1", Integer.class)).isZero();
    }
}
