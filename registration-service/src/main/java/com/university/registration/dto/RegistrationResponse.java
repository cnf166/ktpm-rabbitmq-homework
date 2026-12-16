package com.university.registration.dto;

import java.time.Instant;

public record RegistrationResponse(
        Long id,
        String notificationId,
        String studentId,
        String courseId,
        int credits,
        Instant registeredAt
) {
}
