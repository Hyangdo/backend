package io.github.hyangdo.free;

import jakarta.validation.constraints.*;

public record FreePostRequest(
        @NotNull @Pattern(regexp = "11|2[6-9]|3[016]|4[134678]|5[012]") String sidoCode,
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 5000) String content) {}
