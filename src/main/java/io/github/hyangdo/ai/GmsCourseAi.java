package io.github.hyangdo.ai;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** SSAFY GMS를 거쳐 OpenAI Chat Completions를 호출한다. GMS는 요청 본문을 그대로 중계한다. */
@Component
class GmsCourseAi implements CourseAi, PlaceDraftAi {
    private static final Duration TIMEOUT = Duration.ofSeconds(30);
    private static final String SYSTEM = """
            너는 한국 여행 길을 짜 주는 도우미다.
            사용자가 준 후보 장소 목록 안에서만 골라 여행 조건에 맞는 길을 만든다.
            - id는 후보 목록에 있는 값만 쓴다. 후보에 없는 장소를 지어내지 않는다.
            - dayNo는 1부터 일차 수까지, visitOrder는 일차마다 1부터 방문 순서대로 매긴다.
            - 일차 수가 2 이상이면 장소를 일차별로 나누어 모든 일차에 한 곳 이상 넣는다. 가까운 장소끼리 같은 날로 묶는다.
            - 한 장소는 한 번만 넣고, 하루에 2~5곳 정도로 이동 거리가 짧게 이어지도록 좌표를 참고한다.
            - reason은 그 장소를 고른 이유를 한국어 한 문장으로 쓴다.
            - visitTime은 그 장소에 도착하는 시각을 24시간제 HH:mm으로 쓴다. 하루는 보통 09:00~20:00 사이로 잡고, 앞 장소에 머무는 시간과 이동 시간을 더해 순서대로 늦어지게 한다. 맛집은 식사 시간대에 둔다.
            - stayMinutes는 그 장소에 머무는 시간을 분으로 쓴다. 보통 30~150 사이다.
            - comment는 전체 추천 이유를 한국어 2~3문장으로 쓴다.
            - title은 이 길에 어울리는 제목을 한국어 20자 안팎으로 쓴다.
            - hashtags는 길을 설명하는 낱말 2~4개를 공백과 # 없이 쓴다.
            - '이전 추천'이 있으면 새로 짜지 말고 그 길을 여행 조건에 맞게 고친다. 조건과 상관없는 장소는 그대로 둔다.
            """;
    private static final Map<String, Object> SCHEMA = Map.of(
            "type", "object",
            "additionalProperties", false,
            "required", List.of("comment", "title", "hashtags", "items"),
            "properties", Map.of(
                    "comment", Map.of("type", "string"),
                    "title", Map.of("type", "string"),
                    "hashtags", Map.of("type", "array", "items", Map.of("type", "string")),
                    "items", Map.of("type", "array", "items", Map.of(
                            "type", "object",
                            "additionalProperties", false,
                            "required", List.of("id", "dayNo", "visitOrder", "reason", "visitTime", "stayMinutes"),
                            "properties", Map.of(
                                    "id", Map.of("type", "integer"),
                                    "dayNo", Map.of("type", "integer"),
                                    "visitOrder", Map.of("type", "integer"),
                                    "reason", Map.of("type", "string"),
                                    "visitTime", Map.of("type", "string"),
                                    "stayMinutes", Map.of("type", "integer"))))));

    private static final String DRAFT_SYSTEM = """
            너는 한국의 지역 주민이 쓰는 장소 추천 글을 도와주는 도우미다.
            사용자가 준 분류, 장소 이름, 특징만으로 추천 글의 제목과 소개 내용을 쓴다.
            - 특징에 없는 사실(가격, 영업시간, 주소, 전화번호, 메뉴 이름, 수상 이력 등)은 지어내지 않는다.
            - title은 한국어 25자 안팎으로, 장소 이름이나 특징이 드러나게 쓴다.
            - content는 한국어 3~5문장으로, 다녀온 주민이 이웃에게 권하듯 담백하게 쓴다. 과장된 광고 문구는 쓰지 않는다.
            """;
    private static final Map<String, Object> DRAFT_SCHEMA = Map.of(
            "type", "object",
            "additionalProperties", false,
            "required", List.of("title", "content"),
            "properties", Map.of(
                    "title", Map.of("type", "string"),
                    "content", Map.of("type", "string")));
    private static final Map<String, String> CATEGORY_NAMES =
            Map.of("ATTRACTION", "명소", "FOOD", "맛집", "SPECIALTY", "특산물");

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final ObjectMapper json;
    private final String endpoint;
    private final String key;
    private final String model;

    GmsCourseAi(ObjectMapper json,
                @Value("${hyangdo.ai.endpoint}") String endpoint,
                @Value("${hyangdo.ai.key}") String key,
                @Value("${hyangdo.ai.model}") String model) {
        this.json = json;
        this.endpoint = endpoint;
        this.key = key;
        this.model = model;
    }

    @Override
    public Plan recommend(List<Candidate> candidates, int days, String prompt, List<Previous> previous) {
        return parse(send(requestBody(candidates, days, prompt, previous)));
    }

    @Override
    public Draft draft(String category, String placeName, String hint) {
        String user = "분류: " + CATEGORY_NAMES.getOrDefault(category, category) + "\n장소 이름: " + placeName
                + "\n특징: " + hint;
        return parse(send(chatBody(DRAFT_SYSTEM, user, "place_post_draft", DRAFT_SCHEMA)), Draft.class);
    }

    /** GMS에 보내고 응답 본문을 돌려준다. 키가 없거나 연결에 실패하면 AI_UNAVAILABLE. */
    private String send(Map<String, Object> chatBody) {
        if (key.isBlank()) throw new ApiException(ErrorCode.AI_UNAVAILABLE);
        String body = json.writeValueAsString(chatBody);
        var request = HttpRequest.newBuilder(URI.create(endpoint)).timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + key)
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        HttpResponse<String> response;
        try {
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ApiException(ErrorCode.AI_UNAVAILABLE);
        } catch (IOException ex) {
            // 연결 실패와 시간 초과. 키가 담긴 요청은 기록하지 않는다.
            throw new ApiException(ErrorCode.AI_UNAVAILABLE);
        }
        if (response.statusCode() != 200) throw new ApiException(ErrorCode.AI_UNAVAILABLE);
        return response.body();
    }

    Map<String, Object> requestBody(List<Candidate> candidates, int days, String prompt, List<Previous> previous) {
        String user = "일차 수: " + days + "\n여행 조건: " + prompt
                + (previous.isEmpty() ? "" : "\n이전 추천(JSON): " + json.writeValueAsString(previous))
                + "\n후보 장소(JSON): " + json.writeValueAsString(candidates);
        return chatBody(SYSTEM, user, "course_plan", SCHEMA);
    }

    private Map<String, Object> chatBody(String system, String user, String schemaName, Map<String, Object> schema) {
        return Map.of(
                "model", model,
                "temperature", 0.4,
                "messages", List.of(
                        Map.of("role", "system", "content", system),
                        Map.of("role", "user", "content", user)),
                "response_format", Map.of("type", "json_schema", "json_schema",
                        Map.of("name", schemaName, "strict", true, "schema", schema)));
    }

    /** 응답 본문에서 AI가 쓴 JSON을 꺼낸다. 형식이 맞지 않으면 AI_BAD_RESPONSE. */
    Plan parse(String body) {
        return parse(body, Plan.class);
    }

    <T> T parse(String body, Class<T> type) {
        try {
            String content = json.readTree(body).at("/choices/0/message/content").asString("");
            if (content.isBlank()) throw new ApiException(ErrorCode.AI_BAD_RESPONSE);
            return json.readValue(content, type);
        } catch (JacksonException ex) {
            throw new ApiException(ErrorCode.AI_BAD_RESPONSE);
        }
    }
}
