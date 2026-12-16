package com.university.email.dto;

public record CourseRegistrationEvent(
        String notificationId,
        String studentId,
        String courseId,
        int credits
) {
}
