package com.university.registration.dto;

public record CourseRegistrationEvent(
        String notificationId,
        String studentId,
        String courseId,
        int credits
) {
}
