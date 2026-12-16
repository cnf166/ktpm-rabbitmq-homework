package com.university.registration.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateRegistrationRequest(
        @NotBlank(message = "studentId must not be blank")
        String studentId,

        @NotBlank(message = "courseId must not be blank")
        String courseId,

        @NotNull(message = "credits is required")
        @Min(value = 1, message = "credits must be at least 1")
        @Max(value = 20, message = "credits must not exceed 20")
        Integer credits
) {
}
