package io.github.hyangdo.common.api;

import java.util.List;

public record ApiError(String code, String message, List<FieldError> fieldErrors) {
    public record FieldError(String field, String reason) {}

    public ApiError(ErrorCode error, List<FieldError> fields) {
        this(error.name(), error.getMessage(), List.copyOf(fields));
    }

    public ApiError(ErrorCode error) {
        this(error, List.of());
    }
}
