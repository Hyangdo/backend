package io.github.hyangdo.place;

import java.security.Principal;

import io.github.hyangdo.common.api.PageQuery;
import io.github.hyangdo.common.api.PageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/place-posts")
class PlacePostController {
    private final PlacePostService service;

    PlacePostController(PlacePostService service) {
        this.service = service;
    }

    private static String login(Principal principal) {
        return principal == null ? null : principal.getName();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Created create(Principal principal, @Valid @RequestBody PlacePostRequest request) {
        return new Created(service.create(principal.getName(), request));
    }

    record Created(long postId) {}

    @GetMapping
    PageResponse<PlacePostResponse> list(Principal principal, @Valid @ModelAttribute PageQuery page,
            @RequestParam(required = false) String sidoCode, @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword, @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "false") boolean liked) {
        return service.list(login(principal), page, sidoCode, category, keyword, sort, mine, liked);
    }

    @GetMapping("/{id}")
    PlacePostResponse detail(@PathVariable long id, Principal principal) {
        return service.detail(id, login(principal));
    }

    @PutMapping("/{id}")
    PlacePostResponse update(@PathVariable long id, Principal principal,
                             @Valid @RequestBody PlacePostRequest request) {
        return service.update(id, principal.getName(), request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id, Principal principal) {
        service.delete(id, principal.getName());
    }

    @PutMapping("/{id}/like")
    PlacePostResponse.Like like(@PathVariable long id, Principal principal) {
        return service.like(id, principal.getName(), true);
    }

    @DeleteMapping("/{id}/like")
    PlacePostResponse.Like unlike(@PathVariable long id, Principal principal) {
        return service.like(id, principal.getName(), false);
    }
}
