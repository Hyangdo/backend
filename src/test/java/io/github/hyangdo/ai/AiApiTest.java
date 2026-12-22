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
    static final AtomicReference<List<CourseAi.Previous>> PREVIOUS = new AtomicReference<>();
    static final AtomicReference<PlaceDraftAi> DRAFT = new AtomicReference<>();

    @TestConfiguration
    static class FakeAi {
        @Bean
        @Primary
        CourseAi fakeCourseAi() {
            return (candidates, days, prompt, previous) -> {
                SEEN.set(candidates);
                PREVIOUS.set(previous);
                return FAKE.get().recommend(candidates, days, prompt, previous);
            };
        }

        @Bean
        @Primary
        PlaceDraftAi fakePlaceDraftAi() {
            return (category, placeName, hint) -> DRAFT.get().draft(category, placeName, hint);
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
        FAKE.set((candidates, days, prompt, previous) -> new CourseAi.Plan(" 이동이 짧도록 골랐습니다. ", " 부모님과 구미 이틀 ",
                List.of("#부모님", "걷기 편한", "산책", "산책", "가".repeat(21), "맛집", "시장", "하나더", "여섯째"), List.of(
                new CourseAi.Pick(3, 2, 5, "선물 사기 좋아요", "25:00", 0),
                new CourseAi.Pick(1, 1, 2, "걷기 편한 길", "09:30", 90),
                new CourseAi.Pick(99, 1, 1, "지어낸 장소"),
                new CourseAi.Pick(4, 1, 3, "다른 시·도"),
                new CourseAi.Pick(2, 1, 7, " "),
                new CourseAi.Pick(1, 2, 1, "중복"),
                new CourseAi.Pick(2, 3, 1, "범위 밖 일차"))));

        recommend(BODY).andExpect(status().isOk())
                .andExpect(jsonPath("$.comment").value("이동이 짧도록 골랐습니다."))
                .andExpect(jsonPath("$.title").value("부모님과 구미 이틀"))
                .andExpect(jsonPath("$.hashtags.length()").value(5))
                .andExpect(jsonPath("$.hashtags[0]").value("부모님"))
                .andExpect(jsonPath("$.hashtags[1]").value("산책"))
                .andExpect(jsonPath("$.hashtags[4]").value("하나더"))
                .andExpect(jsonPath("$.items.length()").value(3))
                .andExpect(jsonPath("$.items[0].dayNo").value(1))
                .andExpect(jsonPath("$.items[0].visitOrder").value(1))
                .andExpect(jsonPath("$.items[0].placeName").value("금오산"))
                .andExpect(jsonPath("$.items[0].lat").value(36.0937))
                .andExpect(jsonPath("$.items[0].memo").value("걷기 편한 길"))
                .andExpect(jsonPath("$.items[0].visitTime").value("09:30"))
                .andExpect(jsonPath("$.items[0].stayMinutes").value(90))
                .andExpect(jsonPath("$.items[2].visitTime").doesNotExist())
                .andExpect(jsonPath("$.items[2].stayMinutes").doesNotExist())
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
    void 이전_추천을_AI에_넘기고_제안이_없으면_비운다() throws Exception {
        FAKE.set((candidates, days, prompt, previous) -> new CourseAi.Plan("고쳤습니다.", " ", null,
                List.of(new CourseAi.Pick(2, 1, 1, "맛집 위주"))));
        recommend("""
                {"sidoCode":"47","prompt":"맛집 위주로 바꿔 줘",
                 "previousItems":[{"dayNo":1,"placeName":" 금오산 "},{"dayNo":1,"placeName":"구미 농협"}]}
                """).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").doesNotExist())
                .andExpect(jsonPath("$.hashtags.length()").value(0))
                .andExpect(jsonPath("$.items[0].placeName").value("역전 국밥"));
        assertThat(PREVIOUS.get()).containsExactly(new CourseAi.Previous(1, "금오산"),
                new CourseAi.Previous(1, "구미 농협"));

        recommend(BODY).andExpect(status().isOk());
        assertThat(PREVIOUS.get()).isEmpty();
        recommend("""
                {"sidoCode":"47","prompt":"조건","previousItems":[{"dayNo":9,"placeName":"금오산"}]}
                """).andExpect(status().isBadRequest());
    }

    @Test
    void 오류_코드() throws Exception {
        recommend(BODY.replace("47", "50")).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("AI_NO_CANDIDATES"));

        FAKE.set((candidates, days, prompt, previous) -> new CourseAi.Plan("이유", null, null, List.of(new CourseAi.Pick(99, 1, 1, ""))));
        recommend(BODY).andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AI_BAD_RESPONSE"));

        FAKE.set((candidates, days, prompt, previous) -> {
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

    @Test
    void 장소_추천_글_초안() throws Exception {
        String body = "{\"category\":\"FOOD\",\"placeName\":\" 역전 국밥 \",\"hint\":\"아침 일찍 열고 양이 많다\"}";
        DRAFT.set((category, placeName, hint) -> {
            assertThat(category).isEqualTo("FOOD");
            assertThat(placeName).isEqualTo("역전 국밥");
            return new PlaceDraftAi.Draft(" 든든한 아침 국밥 ", "가".repeat(1200));
        });
        mvc.perform(post("/api/ai/place-post-drafts").with(user("tester")).contentType("application/json").content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("든든한 아침 국밥"))
                .andExpect(jsonPath("$.content").value("가".repeat(1000)));

        DRAFT.set((category, placeName, hint) -> new PlaceDraftAi.Draft("제목", " "));
        mvc.perform(post("/api/ai/place-post-drafts").with(user("tester")).contentType("application/json").content(body))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.code").value("AI_BAD_RESPONSE"));

        mvc.perform(post("/api/ai/place-post-drafts").with(user("tester")).contentType("application/json")
                        .content(body.replace("FOOD", "HOTEL")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("category"));
        mvc.perform(post("/api/ai/place-post-drafts").with(user("tester")).contentType("application/json")
                        .content(body.replace("아침 일찍 열고 양이 많다", "가".repeat(201))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/ai/place-post-drafts").contentType("application/json").content(body))
                .andExpect(status().isUnauthorized());
    }
}
