package io.github.hyangdo;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = "jdbc:mysql://.+")
@SpringBootTest(properties = {"spring.datasource.url=${TEST_DB_URL}", "spring.sql.init.mode=always"})
@Transactional
class CourseMySqlIntegrationTest {
    @Test
    void courseLifecycle(@Autowired WebApplicationContext context, @Autowired JdbcTemplate db,
                         @Autowired ObjectMapper json) throws Exception {
        var mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String owner = "owner" + UUID.randomUUID().toString().substring(0, 8);
        String reader = "reader" + owner;
        for (var login : new String[]{owner, reader}) {
            db.update("INSERT INTO member(login_id,password_hash,nickname) VALUES (?, 'unused', ?)", login, login);
        }
        String body = """
                {"title":"구미 산책","sidoCode":"47","visibility":"PUBLIC","hashtags":["단풍","%s"],
                 "items":[{"dayNo":1,"visitOrder":1,"lat":36.128412,"lng":128.330812,
                           "placeName":"구미역","visitTime":"09:15","stayMinutes":20,"memo":"출발"}]}
                """.formatted(owner);
        var created = mvc.perform(post("/api/courses").with(user(owner)).with(csrf())
                .contentType("application/json").content(body)).andExpect(status().isCreated()).andReturn();
        long id = json.readTree(created.getResponse().getContentAsByteArray()).get("courseId").asLong();
        String url = "/api/courses/" + id;
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(jsonPath("$.viewCount").value(1))
                .andExpect(jsonPath("$.items[0].visitTime").value("09:15"))
                .andExpect(jsonPath("$.items[0].lat").value(36.128412));
        for (int i = 0; i < 2; i++) {
            mvc.perform(put(url + "/like").with(user(reader)).with(csrf()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.likeCount").value(1));
        }
        mvc.perform(get("/api/courses").param("keyword", owner).param("sort", "score"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].score").value(6));
        mvc.perform(put(url).with(user(owner)).with(csrf()).contentType("application/json")
                .content(body.replace("PUBLIC", "PRIVATE").replace("구미역", "금오산")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].placeName").value("금오산"));
        mvc.perform(get(url).with(user(reader))).andExpect(status().isNotFound());
        mvc.perform(delete(url).with(user(owner)).with(csrf())).andExpect(status().isNoContent());
        for (String table : new String[]{"course", "course_item", "course_like"}) {
            assertThat(db.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE course_id=?", Long.class, id))
                    .isZero();
        }
    }
}
