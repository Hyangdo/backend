package io.github.hyangdo.place;

import java.math.BigDecimal;

import jakarta.validation.constraints.*;

public record PlacePostRequest(
        @NotNull @Pattern(regexp = "11|2[6-9]|3[016]|4[134678]|5[012]") String sidoCode,
        @NotNull @Pattern(regexp = "ATTRACTION|FOOD|SPECIALTY") String category,
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 5000) String content,
        @NotBlank @Size(max = 50) String placeName,
        @NotNull @DecimalMin("33") @DecimalMax("39") BigDecimal lat,
        @NotNull @DecimalMin("124") @DecimalMax("132") BigDecimal lng) {}
