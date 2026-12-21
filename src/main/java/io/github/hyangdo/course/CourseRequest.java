package io.github.hyangdo.course;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record CourseRequest(
        @NotBlank @Size(max = 100) String title,
        @NotNull @Pattern(regexp = "11|2[6-9]|3[016]|4[134678]|5[012]") String sidoCode,
        @Size(max = 5) List<@NotBlank @Size(max = 20) @Pattern(regexp = "(?U)\\S+") String> hashtags,
        @NotNull @Pattern(regexp = "PUBLIC|PRIVATE") String visibility,
        @NotEmpty @Size(max = 30) List<@NotNull @Valid Item> items) {

    public record Item(
            @Min(1) @Max(7) int dayNo,
            @Min(1) @Max(30) int visitOrder,
            @NotBlank @Size(max = 50) String placeName,
            @NotNull @DecimalMin("33") @DecimalMax("39") BigDecimal lat,
            @NotNull @DecimalMin("124") @DecimalMax("132") BigDecimal lng,
            @Pattern(regexp = "([01][0-9]|2[0-3]):[0-5][0-9]") String visitTime,
            @Min(1) @Max(32767) Integer stayMinutes,
            @Size(max = 500) String memo) {}
}
