package io.github.hyangdo.ai;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:ai;MODE=MySQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.sql.init.mode=never"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class AiApiTest {
    private static final String BODY = """
            {"sidoCode":"47","days":2,"prompt":"부모님과 많이 걷지 않는 길"}
            """;

    /** 테스트마다 AI가 할 일을 바꿔 끼운다. 받은 후보와 일차 수도 기록한다. */
    static final AtomicReference<CourseAi> FAKE = new AtomicReference<>();
    static final AtomicReference<List<CourseAi.Candidate>> SEEN = new AtomicReference<>();

    @TestConfiguration
    static class FakeAi {
        @Bean
        @Primary
        CourseAi fakeCourseAi() {
            return (candidates, days, prompt) -> {
                SEEN.set(candidates);
                return FAKE.get().recommend(candidates, days, prompt);
            };
        }
    }

    @Autowired JdbcTemplate db;
    MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        db.execute("CREATE TABLE member(member_id BIGINT PRIMARY KEY, login_id VARCHAR(30), status VARCHAR(20), nickname VARCHAR(30), role VARCHAR(10))");
        db.execute("INSERT INTO member VALUES(1,'tester','ACTIVE','작성자','USER')");
        new ResourceDatabasePopulator(new ClassPathResource("place_post.sql")).execute(db.getDataSource());
        db.execute("""
                INSERT INTO place_post(post_id, member_id, sido_code, category, title, content, place_name, lat, lng, view_count)
                VALUES (1, 1, '47', 'ATTRACTION', '금오산 올레길', '저수지를 도는 평탄한 길', '금오산', 36.093700, 128.306600, 10),
                       (2, 1, '47', 'FOOD', '구미 국밥', '든든한 국밥집', '역전 국밥', 36.128400, 128.330800, 5),
                       (3, 1, '47', 'SPECIALTY', '구미 사과', '아삭한 사과', '구미 농협', 36.110000, 128.340000, 1),
                       (4, 1, '11', 'ATTRACTION', '남산', '서울의 산', '남산타워', 37.551200, 126.988200, 99)
                """);
    }

    private ResultActions recommend(String body) throws Exception {
        return mvc.perform(post("/api/ai/course-recommendations").with(user("tester"))
                .contentType("application/json").content(body));
    }

    @Test
    void 후보에_없는_장소와_중복은_버리고_DB_값으로_채운다() throws Exception {
        FAKE.set((candidates, days, prompt) -> new CourseAi.Plan(" 이동이 짧도록 골랐습니다. ", List.of(
                new CourseAi.Pick(3, 2, 5, "선물 사기 좋아요"),
                new CourseAi.Pick(1, 1, 2, "걷기 편한 길"),
                new CourseAi.Pick(99, 1, 1, "지어낸 장소"),
                new CourseAi.Pick(4, 1, 3, "다른 시·도"),
                new CourseAi.Pick(2, 1, 7, " "),
                new CourseAi.Pick(1, 2, 1, "중복"),
                new CourseAi.Pick(2, 3, 1, "범위 밖 일차"))));

        recommend(BODY).andExpect(status().isOk())
                .andExpect(jsonPath("$.comment").value("이동이 짧도록 골랐습니다."))
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].dayNo").value(1))
                .andExpect(jsonPath("$.items[0].visitOrder").value(1))
                .andExpect(jsonPath("$.items[0].placeName").value("금오산"))
                .andExpect(jsonPath("$.items[0].lat").value(36.0937))
                .andExpect(jsonPath("$.items[0].memo").value("걷기 편한 길"))
                .andExpect(jsonPath("$.items[1].visitOrder").value(2))
                .andExpect(jsonPath("$.items[1].placeName").value("역전 국밥"))
                .andExpect(jsonPath("$.items[1].memo").doesNotExist())
                .andExpect(jsonPath("$.items[2].dayNo").value(2))
                .andExpect(jsonPath("$.items[2].visitOrder").value(1))
                .andExpect(jsonPath("$.items[2].placeName").value("구미 농협"));

        // 다른 시·도의 글은 후보에 넣지 않고 점수순으로 보낸다.
        assertThat(SEEN.get()).extracting(CourseAi.Candidate::id).containsExactly(1L, 2L, 3L);
    }

    @Test
    void 오류_코드() throws Exception {
        recommend(BODY.replace("47", "50")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("AI_NO_CANDIDATES"));

        FAKE.set((candidates, days, prompt) -> new CourseAi.Plan("이유", List.of(new CourseAi.Pick(99, 1, 1, ""))));
        recommend(BODY).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AI_BAD_RESPONSE"));

        FAKE.set((candidates, days, prompt) -> {
            throw new ApiException(ErrorCode.AI_UNAVAILABLE);
        });
        recommend(BODY).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"));
    }

    @Test
    void 입력을_검증하고_회원만_쓴다() throws Exception {
        recommend(BODY.replace("부모님과 많이 걷지 않는 길", " ")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("prompt"));
        recommend(BODY.replace("부모님과 많이 걷지 않는 길", "가".repeat(501))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("prompt"));
        recommend(BODY.replace("\"days\":2", "\"days\":8")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("days"));
        mvc.perform(post("/api/ai/course-recommendations").contentType("application/json").content(BODY))
                .andExpect(status().isUnauthorized());
    }
}
