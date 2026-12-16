package com.university.tuition.dto;

public record CourseRegistrationEvent(
        String notificationId,
        String studentId,
        String courseId,
        int credits
) {
}
