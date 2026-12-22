package io.github.hyangdo.ai;

import java.util.List;
import java.util.Map;

import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GmsCourseAiTest {
    private final GmsCourseAi ai = new GmsCourseAi(JsonMapper.builder().build(), "http://localhost:1/unused", "",
            "gpt-4.1-mini");

    @Test
    void 응답_본문에서_AI가_쓴_JSON을_꺼낸다() {
        String body = """
                {"choices":[{"message":{"role":"assistant","content":
                  "{\\"comment\\":\\"가깝게 묶었습니다.\\",\\"title\\":\\"구미 하루\\",\\"hashtags\\":[\\"산책\\"],\\"items\\":[{\\"id\\":3,\\"dayNo\\":1,\\"visitOrder\\":1,\\"reason\\":\\"전망\\",\\"visitTime\\":\\"10:00\\",\\"stayMinutes\\":60}]}"}}]}
                """;
        var plan = ai.parse(body);
        assertThat(plan.comment()).isEqualTo("가깝게 묶었습니다.");
        assertThat(plan.title()).isEqualTo("구미 하루");
        assertThat(plan.hashtags()).containsExactly("산책");
        assertThat(plan.items()).containsExactly(new CourseAi.Pick(3, 1, 1, "전망", "10:00", 60));
    }

    @Test
    void 형식이_맞지_않으면_AI_BAD_RESPONSE() {
        for (String body : List.of("not json", "{\"choices\":[]}",
                "{\"choices\":[{\"message\":{\"content\":\"그냥 글\"}}]}")) {
            assertThatThrownBy(() -> ai.parse(body)).isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode()).isEqualTo(ErrorCode.AI_BAD_RESPONSE);
        }
    }

    @Test
    void 키가_없으면_호출하지_않고_AI_UNAVAILABLE() {
        assertThatThrownBy(() -> ai.recommend(List.of(), 1, "조건", List.of())).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode()).isEqualTo(ErrorCode.AI_UNAVAILABLE);
    }

    @Test
    void 요청은_모델과_JSON_스키마를_담는다() {
        var body = ai.requestBody(List.of(new CourseAi.Candidate(1, "금오산 올레길", "ATTRACTION", "금오산",
                36.0937, 128.3066, "평탄한 길")), 2, "걷기 편한 길",
                List.of(new CourseAi.Previous(1, "구미역")));
        assertThat(body.get("model")).isEqualTo("gpt-4.1-mini");
        @SuppressWarnings("unchecked")
        var format = (Map<String, Object>) body.get("response_format");
        assertThat(format.get("type")).isEqualTo("json_schema");
        assertThat(body.get("messages").toString()).contains("일차 수: 2", "걷기 편한 길", "금오산", "이전 추천", "구미역");
    }

    @Test
    void 초안_응답을_꺼내고_키가_없으면_호출하지_않는다() {
        var draft = ai.parse("""
                {"choices":[{"message":{"content":"{\\"title\\":\\"아침 국밥\\",\\"content\\":\\"든든합니다.\\"}"}}]}
                """, PlaceDraftAi.Draft.class);
        assertThat(draft).isEqualTo(new PlaceDraftAi.Draft("아침 국밥", "든든합니다."));
        assertThatThrownBy(() -> ai.draft("FOOD", "역전 국밥", "양이 많다")).isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode()).isEqualTo(ErrorCode.AI_UNAVAILABLE);
    }
}
