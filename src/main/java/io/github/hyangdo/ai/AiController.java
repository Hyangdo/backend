package io.github.hyangdo.ai;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
class AiController {
    private final AiService service;

    AiController(AiService service) {
        this.service = service;
    }

    record Request(
            @NotNull @Pattern(regexp = "11|2[6-9]|3[016]|4[134678]|5[012]") String sidoCode,
            @Min(1) @Max(7) Integer days,
            @NotBlank @Size(max = 500) String prompt,
            @Size(max = 30) List<@NotNull @Valid Previous> previousItems) {}

    record Previous(@Min(1) @Max(7) int dayNo, @NotBlank @Size(max = 50) String placeName) {}

    /** items는 길의 items와 같은 형태라 길 만들기에 그대로 채운다. */
    record Response(String comment, String title, List<String> hashtags, List<Item> items) {}

    record Item(int dayNo, int visitOrder, String placeName, BigDecimal lat, BigDecimal lng, String visitTime,
                Integer stayMinutes, String memo) {}

    record DraftRequest(
            @NotNull @Pattern(regexp = "ATTRACTION|FOOD|SPECIALTY") String category,
            @NotBlank @Size(max = 50) String placeName,
            @NotBlank @Size(max = 200) String hint) {}

    record DraftResponse(String title, String content) {}

    @PostMapping("/place-post-drafts")
    DraftResponse draft(@Valid @RequestBody DraftRequest request) {
        return service.draft(request);
    }

    @PostMapping("/course-recommendations")
    Response recommend(@Valid @RequestBody Request request) {
        return service.recommend(request);
    }
}
