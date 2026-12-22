package io.github.hyangdo.place;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Comparator;
import java.util.stream.StreamSupport;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 한국관광공사 TourAPI(국문 관광정보 서비스)의 키워드 검색으로 대표 사진을 찾는다.
 * 사진은 공공누리 1·3유형이라 화면에 출처를 표시해야 한다.
 */
@Component
class TourApiPhotoFinder implements PlacePhotoFinder {
    // 글 저장을 오래 붙잡지 않는다.
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    /** 이름이 같아도 이보다 멀면 다른 곳으로 본다(m). */
    private static final double MAX_DISTANCE = 2000;
    private static final String LODGING = "32";

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final ObjectMapper json;
    private final String endpoint;
    private final String key;

    TourApiPhotoFinder(ObjectMapper json,
                       @Value("${hyangdo.tour.endpoint}") String endpoint,
                       @Value("${hyangdo.tour.key}") String key) {
        this.json = json;
        this.endpoint = endpoint;
        this.key = key.strip();
    }

    @Override
    public String find(String placeName, BigDecimal lat, BigDecimal lng) {
        if (key.isEmpty()) return null;
        // 포털은 이미 인코딩한 키를 준다. 디코딩한 키를 넣은 경우에만 인코딩한다.
        String serviceKey = key.contains("%") ? key : URLEncoder.encode(key, StandardCharsets.UTF_8);
        var uri = URI.create(endpoint + "/searchKeyword2?MobileOS=ETC&MobileApp=hyangdo&_type=json&numOfRows=20"
                + "&keyword=" + URLEncoder.encode(placeName, StandardCharsets.UTF_8) + "&serviceKey=" + serviceKey);
        try {
            var response = client.send(HttpRequest.newBuilder(uri).timeout(TIMEOUT).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200
                    ? pick(response.body(), placeName, lat.doubleValue(), lng.doubleValue()) : null;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return null;
        } catch (IOException | RuntimeException ex) {
            // 연결 실패와 시간 초과. 키가 담긴 주소는 기록하지 않는다.
            return null;
        }
    }

    /**
     * 검색 결과에서 같은 장소의 사진을 고른다. 좌표가 가깝고 이름이 같거나 이름으로 시작·끝나는 것만 인정하고,
     * 그중 이름이 가장 짧은 것을 고른다. '○○점' 같은 주변 가게와 숙박 시설을 거르기 위해서다.
     */
    String pick(String body, String placeName, double lat, double lng) {
        JsonNode items;
        try {
            items = json.readTree(body).at("/response/body/items/item");
        } catch (JacksonException ex) {
            return null;
        }
        String name = normalize(placeName);
        return StreamSupport.stream(items.spliterator(), false)
                .filter(item -> !item.path("firstimage").asString("").isBlank())
                .filter(item -> !LODGING.equals(item.path("contenttypeid").asString("")))
                .filter(item -> distance(lat, lng, item.path("mapy").asDouble(), item.path("mapx").asDouble())
                        <= MAX_DISTANCE)
                .filter(item -> {
                    String title = normalize(item.path("title").asString(""));
                    return title.startsWith(name) || title.endsWith(name);
                })
                .min(Comparator.comparingInt(item -> normalize(item.path("title").asString("")).length()))
                .map(item -> item.path("firstimage").asString().replaceFirst("^http://", "https://"))
                .orElse(null);
    }

    /** 공백과 뒤에 붙는 '[유네스코 세계유산]' 같은 꼬리표를 뗀다. */
    private static String normalize(String name) {
        return name.replaceFirst("\\s*\\[[^\\]]*]\\s*$", "").replaceAll("\\s+", "");
    }

    private static double distance(double lat1, double lng1, double lat2, double lng2) {
        double rad = Math.PI / 180;
        double a = Math.pow(Math.sin((lat2 - lat1) * rad / 2), 2)
                + Math.cos(lat1 * rad) * Math.cos(lat2 * rad) * Math.pow(Math.sin((lng2 - lng1) * rad / 2), 2);
        return 2 * 6_371_000 * Math.asin(Math.sqrt(a));
    }
}
