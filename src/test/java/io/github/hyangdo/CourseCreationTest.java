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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
        db.execute("CREATE TABLE member(member_id BIGINT PRIMARY KEY, login_id VARCHAR(30), status VARCHAR(20))");
        db.execute("INSERT INTO member VALUES(9,'tester','ACTIVE')");
        new ResourceDatabasePopulator(
                new ClassPathResource("course.sql")).execute(db.getDataSource());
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
}
