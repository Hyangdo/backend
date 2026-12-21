package io.github.hyangdo.course;

import java.security.Principal;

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
}
