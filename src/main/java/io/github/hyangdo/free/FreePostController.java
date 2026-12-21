package io.github.hyangdo.free;

import java.security.Principal;

import io.github.hyangdo.common.api.PageQuery;
import io.github.hyangdo.common.api.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/free-posts")
class FreePostController {
    private final FreePostService service;

    FreePostController(FreePostService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Created create(Principal principal, @Valid @RequestBody FreePostRequest request) {
        return new Created(service.create(principal.getName(), request));
    }

    record Created(long freePostId) {}

    // 자유게시판은 최신순만 있다.
    @GetMapping
    PageResponse<FreePostResponse> list(Principal principal, @Valid @ModelAttribute PageQuery page,
            @RequestParam(required = false) String sidoCode, @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "false") boolean mine) {
        return service.list(principal == null ? null : principal.getName(), page, sidoCode, keyword, mine);
    }

    @GetMapping("/{id}")
    FreePostResponse detail(@PathVariable long id) {
        return service.detail(id);
    }

    @PutMapping("/{id}")
    FreePostResponse update(@PathVariable long id, Principal principal, @Valid @RequestBody FreePostRequest request) {
        return service.update(id, principal.getName(), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id, Principal principal) {
        service.delete(id, principal.getName());
    }
}
