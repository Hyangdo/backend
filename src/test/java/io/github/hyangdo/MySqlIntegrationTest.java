package io.github.hyangdo;

import lombok.Getter;
import lombok.Setter;
import org.apache.ibatis.annotations.Mapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

// 전용 테스트 DB를 명시한 경우에만 스키마를 생성한다.
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = "jdbc:mysql://.+")
@SpringBootTest(properties = {
        "spring.datasource.url=${TEST_DB_URL}",
        "spring.sql.init.mode=always"
})
class MySqlIntegrationTest {

    @Test
    @Transactional
    @Sql(statements = """
            INSERT INTO region (region_code, sido_name, sigungu_name, population, center_lat, center_lng)
            VALUES ('47190', '경상북도', '구미시', 1, 36.1195, 128.3446)
            ON DUPLICATE KEY UPDATE sigungu_name = '구미시';
            """)
    void readsRegionColumnsThroughXmlMapper(@Autowired SchemaProbeMapper mapper) {
        RegionProbe result = mapper.readRegion("47190");
        assertThat(result.getRegionCode()).isEqualTo("47190");
        assertThat(result.getSigunguName()).isEqualTo("구미시");
    }
}

@Mapper
interface SchemaProbeMapper {
    RegionProbe readRegion(String regionCode);
}

@Getter
@Setter
class RegionProbe {
    private String regionCode;
    private String sigunguName;
}
