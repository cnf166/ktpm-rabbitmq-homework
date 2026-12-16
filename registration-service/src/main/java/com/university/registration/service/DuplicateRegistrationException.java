package com.university.registration.service;

public class DuplicateRegistrationException extends RuntimeException {

    public DuplicateRegistrationException(String studentId, String courseId) {
        super("Student " + studentId + " is already registered for course " + courseId);
    }
}
