package io.github.hyangdo.comment;

import java.security.Principal;
import java.time.LocalDateTime;

import io.github.hyangdo.comment.CommentService.Target;
import io.github.hyangdo.common.api.PageQuery;
import io.github.hyangdo.common.api.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class CommentController {
    private final CommentService service;

    CommentController(CommentService service) {
        this.service = service;
    }

    record Body(@NotBlank @Size(max = 500) String content) {}

    record Created(long commentId) {}

    record Author(long memberId, String nickname) {}

    record Item(long commentId, String content, Author author, LocalDateTime createdAt) {
        static Item of(CommentMapper.Row row) {
            return new Item(row.commentId(), row.content(), new Author(row.memberId(), row.nickname()),
                    row.createdAt());
        }
    }

    private static String login(Principal principal) {
        return principal == null ? null : principal.getName();
    }

    @GetMapping("/courses/{id}/comments")
    PageResponse<Item> courseComments(@PathVariable long id, Principal principal,
                                      @Valid @ModelAttribute PageQuery page) {
        return service.list(Target.COURSE, id, login(principal), page);
    }

    @PostMapping("/courses/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    Created commentOnCourse(@PathVariable long id, Principal principal, @Valid @RequestBody Body body) {
        return new Created(service.create(Target.COURSE, id, principal.getName(), body.content()));
    }

    @GetMapping("/place-posts/{id}/comments")
    PageResponse<Item> postComments(@PathVariable long id, Principal principal,
                                    @Valid @ModelAttribute PageQuery page) {
        return service.list(Target.PLACE_POST, id, login(principal), page);
    }

    @PostMapping("/place-posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    Created commentOnPost(@PathVariable long id, Principal principal, @Valid @RequestBody Body body) {
        return new Created(service.create(Target.PLACE_POST, id, principal.getName(), body.content()));
    }

    @GetMapping("/free-posts/{id}/comments")
    PageResponse<Item> freePostComments(@PathVariable long id, Principal principal,
                                        @Valid @ModelAttribute PageQuery page) {
        return service.list(Target.FREE_POST, id, login(principal), page);
    }

    @PostMapping("/free-posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    Created commentOnFreePost(@PathVariable long id, Principal principal, @Valid @RequestBody Body body) {
        return new Created(service.create(Target.FREE_POST, id, principal.getName(), body.content()));
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id, Principal principal) {
        service.delete(id, principal.getName());
    }
}
