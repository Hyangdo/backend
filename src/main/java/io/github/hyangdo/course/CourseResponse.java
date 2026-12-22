package io.github.hyangdo.course;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonInclude;

public record CourseResponse(long courseId, String title, String sidoCode, List<String> hashtags,
        String visibility, int viewCount, long likeCount, long score, Author author,
        List<Item> items, LocalDateTime createdAt, LocalDateTime updatedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean liked) {
    record Author(long memberId, String nickname) {}
    /** 요청의 장소에 대표 사진을 더한 것. 사진이 없는 장소는 imageUrl을 뺀다. */
    record Item(int dayNo, int visitOrder, String placeName, BigDecimal lat, BigDecimal lng, String visitTime,
                Integer stayMinutes, String memo, @JsonInclude(JsonInclude.Include.NON_NULL) String imageUrl) {}
    record Like(boolean liked, long likeCount) {}

    static CourseResponse of(CourseMapper.Row row, List<Item> items, Boolean liked) {
        return new CourseResponse(row.courseId(), row.title(), row.sidoCode(),
                row.hashtags() == null ? List.of() : List.of(row.hashtags().split(" ")),
                row.visibility(), row.viewCount(), row.likeCount(), row.viewCount() + 5 * row.likeCount(),
                new Author(row.memberId(), row.nickname()), items, row.createdAt(), row.updatedAt(), liked);
    }
}
