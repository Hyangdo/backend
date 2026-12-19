package io.github.hyangdo.region;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
class NaverGeocoder {
    private static final String ENDPOINT = "https://maps.apigw.ntruss.com/map-reversegeocode/v2/gc"
            + "?request=coordsToaddr&sourcecrs=epsg:4326&orders=legalcode&output=json&coords=";
    private static final Duration TIMEOUT = Duration.ofSeconds(3);
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final ObjectMapper json;
    private final String id;
    private final String secret;

    NaverGeocoder(ObjectMapper json, @Value("${NAVER_MAP_CLIENT_ID:}") String id,
                  @Value("${NAVER_MAP_CLIENT_SECRET:}") String secret) {
        this.json = json;
        this.id = id;
        this.secret = secret;
    }

    Optional<String> resolve(double lat, double lng) {
        if (id.isBlank() || secret.isBlank()) return Optional.empty();
        // 네이버는 경도, 위도 순으로 받고 법정동 코드 앞 5자리가 시군구다.
        try {
            var request = HttpRequest.newBuilder(URI.create(ENDPOINT + lng + "," + lat))
                    .timeout(TIMEOUT).header("x-ncp-apigw-api-key-id", id)
                    .header("x-ncp-apigw-api-key", secret).GET().build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) return parseCode(response.body());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (IOException | JacksonException | IllegalArgumentException ex) {
            // 외부 장애는 지역 직접 선택으로 전환하며 위치와 인증 정보는 기록하지 않는다.
            return Optional.empty();
        }
        return Optional.empty();
    }

    Optional<String> parseCode(String body) {
        String code = json.readTree(body).at("/results/0/code/id").asString("");
        return code.matches("[0-9]{10}") ? Optional.of(code.substring(0, 5)) : Optional.empty();
    }
}
