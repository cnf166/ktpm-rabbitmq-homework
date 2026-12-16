package com.university.timetable.dto;

public record CourseRegistrationEvent(
        String notificationId,
        String studentId,
        String courseId,
        int credits
) {
}
