package com.university.email.service;

import com.university.email.dto.CourseRegistrationEvent;
import com.university.email.entity.ProcessedNotification;
import com.university.email.repository.ProcessedNotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailNotificationServiceTest {

    @Mock
    private ProcessedNotificationRepository repository;

    private ByteArrayOutputStream outputBuffer;
    private EmailNotificationService service;

    @BeforeEach
    void setUp() {
        outputBuffer = new ByteArrayOutputStream();
        service = new EmailNotificationService(
                repository, new PrintStream(outputBuffer, true, StandardCharsets.UTF_8));
    }

    @Test
    void handleRegistrationEvent_printsFormattedEmailAndRecordsNotificationId() {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-001", "SV001", "INT3306", 3);
        when(repository.existsById("notif-001")).thenReturn(false);

        boolean processed = service.handleRegistrationEvent(event);

        assertThat(processed).isTrue();
        verify(repository).saveAndFlush(any(ProcessedNotification.class));
        String console = outputBuffer.toString(StandardCharsets.UTF_8);
        assertThat(console)
                .contains("[EMAIL] Đã gửi email cho SV001")
                .contains("Course: INT3306")
                .contains("Credits: 3")
                .contains("Notification ID: notif-001");
    }

    @Test
    void handleRegistrationEvent_skipsDuplicateNotificationId() {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-dup", "SV001", "INT3306", 3);
        when(repository.existsById("notif-dup")).thenReturn(true);

        boolean processed = service.handleRegistrationEvent(event);

        assertThat(processed).isFalse();
        verify(repository, never()).saveAndFlush(any());
        assertThat(outputBuffer.toString(StandardCharsets.UTF_8)).isEmpty();
    }

    @Test
    void handleRegistrationEvent_rejectsInvalidEvent() {
        CourseRegistrationEvent invalid = new CourseRegistrationEvent("", "SV001", "INT3306", 3);

        assertThatThrownBy(() -> service.handleRegistrationEvent(invalid))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("notificationId");
    }
}
