package io.github.hyangdo.place;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonInclude;

// 목록은 summary, 상세는 content·updatedAt·liked를 준다. imageUrl은 대표 사진을 찾은 글에만 있다.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PlacePostResponse(long postId, String title, String category, String sidoCode,
        String summary, String content, String placeName, BigDecimal lat, BigDecimal lng, String imageUrl,
        int viewCount, long likeCount, long score, Author author,
        LocalDateTime createdAt, LocalDateTime updatedAt, Boolean liked) {
    static final int SUMMARY_LENGTH = 60;

    record Author(long memberId, String nickname) {}
    record Like(boolean liked, long likeCount) {}

    static PlacePostResponse item(PlacePostMapper.Row row) {
        return of(row, summary(row.content()), null, null, null);
    }

    static PlacePostResponse detail(PlacePostMapper.Row row, boolean liked) {
        return of(row, null, row.content(), row.updatedAt(), liked);
    }

    private static PlacePostResponse of(PlacePostMapper.Row row, String summary, String content,
                                        LocalDateTime updatedAt, Boolean liked) {
        return new PlacePostResponse(row.postId(), row.title(), row.category(), row.sidoCode(), summary, content,
                row.placeName(), row.lat(), row.lng(), row.imageUrl(), row.viewCount(), row.likeCount(),
                row.viewCount() + 5 * row.likeCount(), new Author(row.memberId(), row.nickname()),
                row.createdAt(), updatedAt, liked);
    }

    private static String summary(String content) {
        if (content.codePointCount(0, content.length()) <= SUMMARY_LENGTH) return content;
        return content.substring(0, content.offsetByCodePoints(0, SUMMARY_LENGTH));
    }
}
