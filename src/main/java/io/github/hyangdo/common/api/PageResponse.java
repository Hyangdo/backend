package io.github.hyangdo.common.api;

import java.util.List;

public record PageResponse<T>(List<T> items, int page, int size, long totalCount) {
    public PageResponse {
        items = List.copyOf(items);
        if (page < 1 || size < 1 || totalCount < 0) {
            throw new IllegalArgumentException("페이지 정보가 올바르지 않습니다.");
        }
    }

    public static <T> PageResponse<T> of(List<T> items, PageQuery query, long totalCount) {
        return new PageResponse<>(items, query.page(), query.size(), totalCount);
    }
}
