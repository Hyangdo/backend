package io.github.hyangdo.common.api;

import jakarta.validation.constraints.Positive;

public record PageQuery(
        @Positive(message = "페이지는 1 이상이어야 합니다.") Integer page,
        @Positive(message = "페이지 크기는 1 이상이어야 합니다.") Integer size
) {
    public PageQuery {
        page = page == null ? 1 : page;
        size = size == null ? 20 : size;
    }

    public long offset() {
        return (page - 1L) * size;
    }
}
