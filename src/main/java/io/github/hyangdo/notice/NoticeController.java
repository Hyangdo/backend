package io.github.hyangdo.notice;

import java.security.Principal;
import java.util.List;

import io.github.hyangdo.common.api.ApiException;
import io.github.hyangdo.common.api.ErrorCode;
import io.github.hyangdo.common.api.PageQuery;
import io.github.hyangdo.common.api.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// 쓰기 API의 운영자 권한은 ApiSecurityConfig에서 확인한다.
@RestController
@RequestMapping("/api/notices")
class NoticeController {
    private final NoticeMapper mapper;

    NoticeController(NoticeMapper mapper) {
        this.mapper = mapper;
    }

    record Request(@NotBlank @Size(max = 100) String title, @NotBlank @Size(max = 5000) String content) {}

    record Created(long noticeId) {}

    @GetMapping
    PageResponse<NoticeMapper.Notice> list(@Valid @ModelAttribute PageQuery page) {
        long total = mapper.count();
        if (page.offset() >= total) return PageResponse.of(List.of(), page, total);
        return PageResponse.of(mapper.list(page.size(), page.offset()), page, total);
    }

    @GetMapping("/{id}")
    NoticeMapper.Notice detail(@PathVariable long id) {
        var notice = mapper.detail(id);
        if (notice == null) throw new ApiException(ErrorCode.NOT_FOUND);
        return notice;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Created create(Principal principal, @Valid @RequestBody Request request) {
        Long memberId = mapper.memberId(principal.getName());
        if (memberId == null) throw new ApiException(ErrorCode.UNAUTHORIZED);
        var key = new NoticeMapper.GeneratedKey();
        mapper.insert(memberId, request, key);
        return new Created(key.noticeId);
    }

    @PutMapping("/{id}")
    NoticeMapper.Notice update(@PathVariable long id, @Valid @RequestBody Request request) {
        if (mapper.update(id, request) == 0) throw new ApiException(ErrorCode.NOT_FOUND);
        return mapper.detail(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        if (mapper.delete(id) == 0) throw new ApiException(ErrorCode.NOT_FOUND);
    }
}
