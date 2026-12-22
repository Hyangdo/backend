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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:coursebyplace;MODE=MySQL",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.sql.init.mode=never"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class CourseByPlaceTest {
    @Autowired JdbcTemplate db;
    MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        db.execute("CREATE TABLE member(member_id BIGINT PRIMARY KEY, login_id VARCHAR(30), status VARCHAR(20), nickname VARCHAR(30), role VARCHAR(10))");
        db.execute("INSERT INTO member VALUES(1,'tester','ACTIVE','작성자','USER')");
        new ResourceDatabasePopulator(new ClassPathResource("course.sql"), new ClassPathResource("place_post.sql"))
                .execute(db.getDataSource());
        db.execute("""
                INSERT INTO place_post(post_id, member_id, sido_code, category, title, content, place_name, lat, lng)
                VALUES (1, 1, '47', 'ATTRACTION', '금오산 올레길', '평탄한 길', '금오산', 36.093700, 128.306600),
                       (2, 1, '47', 'FOOD', '국밥', '든든', '역전 국밥', 36.128400, 128.330800)
                """);
        db.execute("""
                INSERT INTO course(course_id, member_id, sido_code, title, visibility, view_count)
                VALUES (1, 1, '47', '금오산 하루', 'PUBLIC', 5), (2, 1, '47', '구미 이틀', 'PUBLIC', 9),
                       (3, 1, '47', '비밀 길', 'PRIVATE', 0), (4, 1, '47', '국밥만', 'PUBLIC', 0)
                """);
        db.execute("""
                INSERT INTO course_item(course_id, day_no, visit_order, place_name, lat, lng)
                VALUES (1, 1, 1, '금오산', 36.093700, 128.306600),
                       (2, 1, 1, '역전 국밥', 36.128400, 128.330800), (2, 2, 1, '금오산 정상', 36.093700, 128.306600),
                       (3, 1, 1, '금오산', 36.093700, 128.306600),
                       (4, 1, 1, '역전 국밥', 36.128400, 128.330800)
                """);
    }

    @Test
    void 그_글의_장소와_좌표가_같은_장소가_든_공개_길만_준다() throws Exception {
        mvc.perform(get("/api/courses?placePostId=1&sort=score")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].courseId").value(2))
                .andExpect(jsonPath("$.items[1].courseId").value(1));
        mvc.perform(get("/api/courses?placePostId=2")).andExpect(jsonPath("$.totalCount").value(2));
        mvc.perform(get("/api/courses?placePostId=9")).andExpect(jsonPath("$.totalCount").value(0));
        mvc.perform(get("/api/courses")).andExpect(jsonPath("$.totalCount").value(3));
    }

    @Test
    void 길의_장소는_좌표가_같은_장소_추천_글의_대표_사진을_준다() throws Exception {
        db.update("UPDATE place_post SET image_url='https://img.test/geumo.jpg' WHERE post_id=1");

        // 2번 길: 1일차 역전 국밥(사진 없는 글), 2일차 금오산 정상(이름은 달라도 좌표가 같다)
        mvc.perform(get("/api/courses/2")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].imageUrl").doesNotExist())
                .andExpect(jsonPath("$.items[1].imageUrl").value("https://img.test/geumo.jpg"));
        mvc.perform(get("/api/courses?placePostId=1&sort=score"))
                .andExpect(jsonPath("$.items[0].items[1].imageUrl").value("https://img.test/geumo.jpg"))
                .andExpect(jsonPath("$.items[1].items[0].imageUrl").value("https://img.test/geumo.jpg"));
    }
}
