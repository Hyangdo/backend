package io.github.hyangdo.place;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class TourApiPhotoFinderTest {
    private final TourApiPhotoFinder finder =
            new TourApiPhotoFinder(JsonMapper.builder().build(), "http://localhost:1/unused", "");

    private static String body(String items) {
        return "{\"response\":{\"body\":{\"items\":" + items + "}}}";
    }

    private static String item(String title, String type, double lat, double lng, String image) {
        return "{\"title\":\"%s\",\"contenttypeid\":\"%s\",\"mapy\":\"%s\",\"mapx\":\"%s\",\"firstimage\":\"%s\"}"
                .formatted(title, type, lat, lng, image);
    }

    private String pick(String items, String name) {
        return finder.pick(body(items), name, 33.4581, 126.9425);
    }

    @Test
    void 이름이_맞는_가까운_장소의_사진을_https로_고른다() {
        String items = "{\"item\":[" + String.join(",",
                // 이름이 들어 있을 뿐인 주변 가게
                item("성산흑돼지두루치기 성산일출봉점", "39", 33.4590, 126.9400, "http://img/food.jpg"),
                // 숙박
                item("성산일출봉 호텔", "32", 33.4585, 126.9420, "http://img/hotel.jpg"),
                // 이름은 같지만 멀리 있는 곳
                item("성산일출봉", "12", 35.1, 129.0, "http://img/far.jpg"),
                // 사진이 없는 결과
                item("성산일출봉", "12", 33.4581, 126.9425, ""),
                item("성산일출봉 [유네스코 세계자연유산]", "12", 33.4583, 126.9426, "http://img/peak.jpg"),
                item("성산일출봉 해녀물질공연장", "12", 33.4600, 126.9400, "http://img/show.jpg")) + "]}";
        assertThat(pick(items, "성산일출봉")).isEqualTo("https://img/peak.jpg");
        // 띄어쓰기가 달라도, 지역 이름이 앞에 붙어도 같은 곳으로 본다.
        assertThat(pick("{\"item\":[" + item("부산 자갈치 시장", "38", 33.4581, 126.9425, "https://img/a.jpg") + "]}",
                "자갈치시장")).isEqualTo("https://img/a.jpg");
    }

    @Test
    void 맞는_사진이_없거나_응답이_이상하면_null() {
        String shop = "{\"item\":[" + item("다이소 제주동문시장점", "38", 33.4581, 126.9425, "http://img/x.jpg") + "]}";
        assertThat(pick(shop, "제주동문시장")).isNull();
        // 결과가 없으면 items가 빈 문자열로 온다.
        assertThat(pick("\"\"", "역전 국밥")).isNull();
        assertThat(finder.pick("not json", "경복궁", 37.5, 126.9)).isNull();
        // 키가 없으면 바깥을 부르지 않는다.
        assertThat(finder.find("경복궁", new BigDecimal("37.5796"), new BigDecimal("126.977"))).isNull();
    }
}
