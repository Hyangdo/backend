package io.github.hyangdo.common.api;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler
    ResponseEntity<ApiError> handleApiException(ApiException ex) {
        ErrorCode code = ex.getErrorCode();
        return ResponseEntity.status(code.getStatus()).body(new ApiError(code, ex.getFieldErrors()));
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ApiError> authenticationFailed() {
        return ResponseEntity.status(401).body(new ApiError(ErrorCode.UNAUTHORIZED));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> accessDenied() {
        return ResponseEntity.status(403).body(new ApiError(ErrorCode.FORBIDDEN));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unexpected(Exception ex) {
        log.error("API 요청 처리 실패", ex);
        return ResponseEntity.internalServerError().body(new ApiError(ErrorCode.INTERNAL_SERVER_ERROR));
    }

    // Spring이 결정한 HTTP 상태와 Allow 등의 응답 헤더를 유지한다.
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            log.error("MVC 요청 처리 실패", ex);
        }
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.putAll(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_JSON);
        return super.handleExceptionInternal(ex, mvcError(ex, status), responseHeaders, status, request);
    }

    private ApiError mvcError(Exception ex, HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return new ApiError(ErrorCode.INTERNAL_SERVER_ERROR);
        }
        return switch (ex) {
            case MethodArgumentNotValidException invalid -> new ApiError(ErrorCode.VALIDATION_FAILED,
                    invalid.getFieldErrors().stream().map(this::fieldError).toList());
            case HandlerMethodValidationException invalid -> methodErrors(invalid);
            case MissingServletRequestParameterException missing ->
                    invalidParameter(missing.getParameterName(), "필수 항목입니다.");
            case MethodArgumentTypeMismatchException mismatch ->
                    invalidParameter(mismatch.getName(), "형식이 올바르지 않습니다.");
            default -> new ApiError(switch (status.value()) {
                case 401 -> ErrorCode.UNAUTHORIZED;
                case 403 -> ErrorCode.FORBIDDEN;
                case 404 -> ErrorCode.NOT_FOUND;
                case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
                case 406 -> ErrorCode.NOT_ACCEPTABLE;
                case 413 -> ErrorCode.FILE_TOO_LARGE;
                case 415 -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
                default -> ErrorCode.INVALID_REQUEST;
            });
        };
    }

    private ApiError invalidParameter(String name, String reason) {
        return new ApiError(ErrorCode.VALIDATION_FAILED, List.of(new ApiError.FieldError(name, reason)));
    }

    private ApiError.FieldError fieldError(FieldError error) {
        // 바인딩 예외 원문에는 사용자가 보낸 값과 내부 타입명이 포함될 수 있다.
        String reason = error.isBindingFailure() ? "형식이 올바르지 않습니다."
                : Objects.requireNonNullElse(error.getDefaultMessage(), "입력값을 확인해 주세요.");
        return new ApiError.FieldError(error.getField(), reason);
    }

    private ApiError methodErrors(HandlerMethodValidationException ex) {
        List<ApiError.FieldError> fields = new ArrayList<>();
        for (var result : ex.getParameterValidationResults()) {
            if (result instanceof ParameterErrors errors) {
                errors.getFieldErrors().stream().map(this::fieldError).forEach(fields::add);
            } else {
                String name = Objects.requireNonNullElse(result.getMethodParameter().getParameterName(), "request");
                for (var error : result.getResolvableErrors()) {
                    fields.add(new ApiError.FieldError(name,
                            Objects.requireNonNullElse(error.getDefaultMessage(), "입력값을 확인해 주세요.")));
                }
            }
        }
        return new ApiError(ErrorCode.VALIDATION_FAILED, fields);
    }
}
