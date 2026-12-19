package io.github.hyangdo.region;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = "jdbc:mysql://.+")
@SpringBootTest(properties = {"spring.datasource.url=${TEST_DB_URL}", "spring.sql.init.mode=always",
        "NAVER_MAP_CLIENT_ID="})
@Transactional
@Sql(statements = {
        "INSERT INTO region VALUES ('99001','테스트도','테스트시',1,36,128)",
        """
        INSERT INTO public_place(region_code, source, source_ref, category, name, lat, lng, image_url)
        VALUES ('99001','TOUR','testA','FOOD','A%식당',36,128,NULL),
               ('99001','TOUR','testB','FOOD','B식당',36,128,'https://example.org/b.jpg');
        """
})
class RegionApiTest {
    private MockMvc mvc;

    @BeforeEach
    void setup(@Autowired WebApplicationContext context) {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void regions(@Autowired NaverGeocoder geocoder, @Autowired RegionMapper mapper) throws Exception {
        mvc.perform(get("/api/regions/sido")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sidoCode").exists());
        mvc.perform(get("/api/regions?sidoCode=99")).andExpect(jsonPath("$[0].regionCode").value("99001"));
        assertThat(geocoder.parseCode("{\"results\":[{\"code\":{\"id\":\"9900112345\"}}]}")
                .map(mapper::region).orElseThrow().sigunguName()).isEqualTo("테스트시");
        mvc.perform(get("/api/regions/resolve?lat=36&lng=128")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REGION_NOT_FOUND"));
        mvc.perform(get("/api/regions?sidoCode=x")).andExpect(status().isBadRequest());
    }

    @Test
    void publicSearch() throws Exception {
        String path = "/api/public-places?regionCode=99001&category=FOOD&withoutPost=true&size=1";
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.totalCount").value(2))
                .andExpect(jsonPath("$.items[0].name").value("B식당"));
        mvc.perform(get(path + "&page=2")).andExpect(jsonPath("$.items[0].name").value("A%식당"));
        mvc.perform(get(path).param("keyword","%")).andExpect(jsonPath("$.totalCount").value(1));
        mvc.perform(get(path + "&page=0")).andExpect(status().isBadRequest());
    }
}
