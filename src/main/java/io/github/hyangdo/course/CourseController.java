package io.github.hyangdo.course;

import java.security.Principal;
import io.github.hyangdo.common.api.PageQuery;
import io.github.hyangdo.common.api.PageResponse;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/courses")
class CourseController {
    private final CourseService service;

    CourseController(CourseService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Created create(Principal principal, @Valid @RequestBody CourseRequest request) {
        return new Created(service.create(principal.getName(), request));
    }

    record Created(long courseId) {}

    @GetMapping
    PageResponse<CourseResponse> list(Principal principal, @Valid @ModelAttribute PageQuery page,
            @RequestParam(required = false) String sidoCode, @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "latest") String sort, @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "false") boolean liked,
            @RequestParam(required = false) Long placePostId) {
        return service.list(principal == null ? null : principal.getName(), page, sidoCode, keyword, sort, mine,
                liked, placePostId);
    }

    @GetMapping("/{id}")
    CourseResponse detail(@PathVariable long id, Principal principal) {
        return service.detail(id, principal == null ? null : principal.getName());
    }

    @PutMapping("/{id}")
    CourseResponse update(@PathVariable long id, Principal principal, @Valid @RequestBody CourseRequest request) {
        return service.update(id, principal.getName(), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id, Principal principal) {
        service.delete(id, principal.getName());
    }

    @PutMapping("/{id}/like")
    CourseResponse.Like like(@PathVariable long id, Principal principal) {
        return service.like(id, principal.getName(), true);
    }

    @DeleteMapping("/{id}/like")
    CourseResponse.Like unlike(@PathVariable long id, Principal principal) {
        return service.like(id, principal.getName(), false);
    }
}
