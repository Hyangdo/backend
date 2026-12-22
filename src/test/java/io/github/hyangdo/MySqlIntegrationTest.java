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
            INSERT INTO member (login_id, password_hash, nickname)
            VALUES ('schema_probe', 'unused', '금오산지기')
            ON DUPLICATE KEY UPDATE nickname = '금오산지기';
            """)
    void readsMemberColumnsThroughXmlMapper(@Autowired SchemaProbeMapper mapper) {
        MemberProbe result = mapper.readMember("schema_probe");
        assertThat(result.getLoginId()).isEqualTo("schema_probe");
        assertThat(result.getPasswordHash()).isEqualTo("unused");
    }
}

@Mapper
interface SchemaProbeMapper {
    MemberProbe readMember(String loginId);
}

@Getter
@Setter
class MemberProbe {
    private String loginId;
    private String passwordHash;
}
