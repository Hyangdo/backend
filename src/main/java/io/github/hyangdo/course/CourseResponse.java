package io.github.hyangdo.course;

import java.time.LocalDateTime;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonInclude;

public record CourseResponse(long courseId, String title, String sidoCode, List<String> hashtags,
        String visibility, int viewCount, long likeCount, long score, Author author,
        List<CourseRequest.Item> items, LocalDateTime createdAt, LocalDateTime updatedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean liked) {
    record Author(long memberId, String nickname) {}
    record Like(boolean liked, long likeCount) {}

    static CourseResponse of(CourseMapper.Row row, List<CourseRequest.Item> items, Boolean liked) {
        return new CourseResponse(row.courseId(), row.title(), row.sidoCode(),
                row.hashtags() == null ? List.of() : List.of(row.hashtags().split(" ")),
                row.visibility(), row.viewCount(), row.likeCount(), row.viewCount() + 5 * row.likeCount(),
                new Author(row.memberId(), row.nickname()), items, row.createdAt(), row.updatedAt(), liked);
    }
}
