package io.github.hyangdo.place;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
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
        "spring.datasource.url=jdbc:h2:mem:places;MODE=MySQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.sql.init.mode=never"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class PlacePostApiTest {
    private static final String BODY = """
            {"sidoCode":"47","category":"ATTRACTION","title":"금오산 올레길",
             "content":"저수지를 한 바퀴 도는 평탄한 길입니다.","placeName":"금오산","lat":36.0937,"lng":128.3066}
            """;
    @Autowired JdbcTemplate db;
    MockMvc mvc;

    // TourAPI를 부르지 않는다. '사진없음'이 든 장소는 사진을 못 찾은 것으로 한다.
    @TestConfiguration
    static class Photos {
        @Bean
        @Primary
        PlacePhotoFinder photoFinder() {
            return (name, lat, lng) -> name.contains("사진없음") ? null : "https://img.test/" + name + ".jpg";
        }
    }

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        db.execute("CREATE TABLE member(member_id BIGINT PRIMARY KEY, login_id VARCHAR(30), status VARCHAR(20), nickname VARCHAR(30), role VARCHAR(10))");
        db.execute("INSERT INTO member VALUES(1,'tester','ACTIVE','작성자','USER'),(2,'reader','ACTIVE','독자','USER'),(3,'admin','ACTIVE','관리자','ADMIN')");
        new ResourceDatabasePopulator(new ClassPathResource("place_post.sql")).execute(db.getDataSource());
    }

    private ResultActions save(String login, String body) throws Exception {
        return mvc.perform(post("/api/place-posts").with(user(login)).contentType("application/json").content(body));
    }

    @Test
    void 등록하고_비회원도_상세를_보며_조회수가_오른다() throws Exception {
        save("tester", BODY).andExpect(status().isCreated()).andExpect(jsonPath("$.postId").value(1));
        mvc.perform(post("/api/place-posts").contentType("application/json").content(BODY))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/place-posts/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.viewCount").value(1))
                .andExpect(jsonPath("$.content").value("저수지를 한 바퀴 도는 평탄한 길입니다."))
                .andExpect(jsonPath("$.summary").doesNotExist())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andExpect(jsonPath("$.liked").value(false))
                .andExpect(jsonPath("$.author.nickname").value("작성자"));
        mvc.perform(get("/api/place-posts/1")).andExpect(jsonPath("$.viewCount").value(2));
        mvc.perform(get("/api/place-posts/9")).andExpect(status().isNotFound());
    }

    @Test
    void 입력을_검증한다() throws Exception {
        save("tester", BODY.replace("36.0937", "40")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("lat"));
        save("tester", BODY.replace("ATTRACTION", "HOTEL")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("category"));
        save("tester", BODY.replace("\"금오산\"", "\" \"")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("placeName"));
        mvc.perform(get("/api/place-posts?category=HOTEL")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/place-posts?sort=invalid")).andExpect(status().isBadRequest());
    }

    @Test
    void 목록_필터_요약과_랭킹() throws Exception {
        String longContent = "가".repeat(70);
        save("tester", BODY.replace("저수지를 한 바퀴 도는 평탄한 길입니다.", longContent)).andExpect(status().isCreated());
        save("tester", BODY.replace("ATTRACTION", "FOOD").replace("금오산 올레길", "구미 맛집")).andExpect(status().isCreated());
        save("reader", BODY.replace("\"47\"", "\"11\"").replace("금오산 올레길", "서울 시장")
                .replace("ATTRACTION", "SPECIALTY")).andExpect(status().isCreated());
        db.update("UPDATE place_post SET created_at='2026-12-01 10:00:00' WHERE post_id=1");
        db.update("UPDATE place_post SET created_at='2026-12-02 10:00:00', view_count=5 WHERE post_id=3");

        mvc.perform(get("/api/place-posts")).andExpect(jsonPath("$.totalCount").value(3))
                .andExpect(jsonPath("$.items[0].postId").value(2))
                .andExpect(jsonPath("$.items[2].summary").value("가".repeat(60)))
                .andExpect(jsonPath("$.items[2].content").doesNotExist())
                .andExpect(jsonPath("$.items[2].liked").doesNotExist());
        mvc.perform(get("/api/place-posts?sidoCode=47&category=FOOD"))
                .andExpect(jsonPath("$.totalCount").value(1)).andExpect(jsonPath("$.items[0].postId").value(2));
        mvc.perform(get("/api/place-posts?keyword=올레")).andExpect(jsonPath("$.totalCount").value(1));
        mvc.perform(get("/api/place-posts?mine=true")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/place-posts?mine=true").with(user("reader")))
                .andExpect(jsonPath("$.totalCount").value(1)).andExpect(jsonPath("$.items[0].postId").value(3));

        mvc.perform(put("/api/place-posts/1/like").with(user("reader"))).andExpect(status().isOk());
        mvc.perform(put("/api/place-posts/1/like").with(user("admin"))).andExpect(status().isOk());
        // 1번: 좋아요 2개 → 10점, 3번: 조회 5 → 5점, 2번: 0점
        mvc.perform(get("/api/place-posts?sort=score&size=2"))
                .andExpect(jsonPath("$.items[0].postId").value(1)).andExpect(jsonPath("$.items[0].score").value(10))
                .andExpect(jsonPath("$.items[1].postId").value(3));
        mvc.perform(get("/api/place-posts?sort=score&size=3&sidoCode=11"))
                .andExpect(jsonPath("$.totalCount").value(1));
        // 시·도 여러 개(권역). 표에 없는 코드가 섞이면 400이다.
        mvc.perform(get("/api/place-posts?sidoCode=11,47")).andExpect(jsonPath("$.totalCount").value(3));
        mvc.perform(get("/api/place-posts?sidoCode=11, 26")).andExpect(jsonPath("$.totalCount").value(1));
        mvc.perform(get("/api/place-posts?sidoCode=11,99")).andExpect(status().isBadRequest());

        // 내가 좋아요한 글만. 다른 조건과 함께 쓸 수 있다.
        mvc.perform(get("/api/place-posts?liked=true")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/place-posts?liked=true").with(user("reader")))
                .andExpect(jsonPath("$.totalCount").value(1)).andExpect(jsonPath("$.items[0].postId").value(1));
        mvc.perform(get("/api/place-posts?liked=true&category=FOOD").with(user("reader")))
                .andExpect(jsonPath("$.totalCount").value(0));
        mvc.perform(get("/api/place-posts?liked=true").with(user("tester")))
                .andExpect(jsonPath("$.totalCount").value(0));
    }

    @Test
    void 대표_사진은_저장할_때_찾고_장소가_바뀔_때만_다시_찾는다() throws Exception {
        save("tester", BODY).andExpect(status().isCreated());
        save("tester", BODY.replace("\"금오산\"", "\"사진없음 국밥\"")).andExpect(status().isCreated());

        mvc.perform(get("/api/place-posts/1")).andExpect(jsonPath("$.imageUrl").value("https://img.test/금오산.jpg"));
        mvc.perform(get("/api/place-posts/2")).andExpect(jsonPath("$.imageUrl").doesNotExist());
        mvc.perform(get("/api/place-posts"))
                .andExpect(jsonPath("$.items[0].imageUrl").doesNotExist())
                .andExpect(jsonPath("$.items[1].imageUrl").value("https://img.test/금오산.jpg"));

        // 제목만 고치면 저장해 둔 사진을 그대로 둔다.
        db.update("UPDATE place_post SET image_url='https://img.test/kept.jpg' WHERE post_id=1");
        mvc.perform(put("/api/place-posts/1").with(user("tester")).contentType("application/json")
                        .content(BODY.replace("금오산 올레길", "새 제목")))
                .andExpect(jsonPath("$.imageUrl").value("https://img.test/kept.jpg"));
        // 장소가 바뀌면 다시 찾는다. 못 찾으면 사진을 비운다.
        mvc.perform(put("/api/place-posts/1").with(user("tester")).contentType("application/json")
                        .content(BODY.replace("\"금오산\"", "\"금오지\"")))
                .andExpect(jsonPath("$.imageUrl").value("https://img.test/금오지.jpg"));
        mvc.perform(put("/api/place-posts/1").with(user("tester")).contentType("application/json")
                        .content(BODY.replace("\"금오산\"", "\"사진없음 국밥\"")))
                .andExpect(jsonPath("$.imageUrl").doesNotExist());
    }

    @Test
    void 작성자만_수정하고_작성자와_운영자만_삭제한다() throws Exception {
        save("tester", BODY).andExpect(status().isCreated());
        save("tester", BODY).andExpect(status().isCreated());
        String edited = BODY.replace("금오산 올레길", "새 제목");

        mvc.perform(put("/api/place-posts/1").with(user("admin")).contentType("application/json").content(edited))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/place-posts/1").with(user("tester")).contentType("application/json").content(edited))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("새 제목"))
                .andExpect(jsonPath("$.content").isNotEmpty()).andExpect(jsonPath("$.viewCount").value(0));
        mvc.perform(put("/api/place-posts/9").with(user("tester")).contentType("application/json").content(edited))
                .andExpect(status().isNotFound());

        mvc.perform(delete("/api/place-posts/1").with(user("reader"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/place-posts/1")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/place-posts/1").with(user("tester"))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/place-posts/2").with(user("admin"))).andExpect(status().isNoContent());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM place_post", Integer.class)).isZero();
    }

    @Test
    void 좋아요는_중복되지_않고_글과_함께_지워진다() throws Exception {
        save("tester", BODY).andExpect(status().isCreated());
        String like = "/api/place-posts/1/like";
        mvc.perform(put(like)).andExpect(status().isUnauthorized());
        for (int i = 0; i < 2; i++) {
            mvc.perform(put(like).with(user("reader"))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.liked").value(true)).andExpect(jsonPath("$.likeCount").value(1));
        }
        mvc.perform(get("/api/place-posts/1").with(user("reader")))
                .andExpect(jsonPath("$.liked").value(true)).andExpect(jsonPath("$.score").value(6));
        for (int i = 0; i < 2; i++) {
            mvc.perform(delete(like).with(user("reader")))
                    .andExpect(jsonPath("$.liked").value(false)).andExpect(jsonPath("$.likeCount").value(0));
        }
        mvc.perform(put(like).with(user("reader"))).andExpect(status().isOk());
        mvc.perform(put("/api/place-posts/9/like").with(user("reader"))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/place-posts/1").with(user("tester"))).andExpect(status().isNoContent());
        assertThat(db.queryForObject("SELECT COUNT(*) FROM place_post_like", Integer.class)).isZero();
    }
}
