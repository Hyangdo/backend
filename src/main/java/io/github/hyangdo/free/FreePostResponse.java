package io.github.hyangdo.free;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonInclude;

// 목록은 content와 updatedAt을 주지 않는다.
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FreePostResponse(long freePostId, String title, String sidoCode, Author author,
        LocalDateTime createdAt, String content, LocalDateTime updatedAt) {
    record Author(long memberId, String nickname) {}

    static FreePostResponse item(FreePostMapper.Row row) {
        return new FreePostResponse(row.freePostId(), row.title(), row.sidoCode(),
                new Author(row.memberId(), row.nickname()), row.createdAt(), null, null);
    }

    static FreePostResponse detail(FreePostMapper.Row row) {
        return new FreePostResponse(row.freePostId(), row.title(), row.sidoCode(),
                new Author(row.memberId(), row.nickname()), row.createdAt(), row.content(), row.updatedAt());
    }
}
