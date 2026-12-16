package com.university.email.messaging;

import com.rabbitmq.client.Channel;
import com.university.email.dto.CourseRegistrationEvent;
import com.university.email.service.EmailNotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailRegistrationListenerTest {

    @Mock
    private EmailNotificationService emailNotificationService;

    @Mock
    private Channel channel;

    private EmailRegistrationListener listener;

    @BeforeEach
    void setUp() {
        listener = new EmailRegistrationListener(emailNotificationService, 3, 0);
    }

    @Test
    void onRegistrationEvent_acksOnSuccess() throws Exception {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-1", "SV001", "INT3306", 3);
        when(emailNotificationService.handleRegistrationEvent(event)).thenReturn(true);

        listener.onRegistrationEvent(event, channel, 42L);

        verify(emailNotificationService, times(1)).handleRegistrationEvent(event);
        verify(channel).basicAck(42L, false);
        verify(channel, never()).basicNack(42L, false, false);
    }

    @Test
    void onRegistrationEvent_retriesTransientFailureAndAcksWhenRecovered() throws Exception {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-2", "SV001", "INT3306", 3);
        when(emailNotificationService.handleRegistrationEvent(event))
                .thenThrow(new RuntimeException("temporary DB error"))
                .thenReturn(true);

        listener.onRegistrationEvent(event, channel, 7L);

        verify(emailNotificationService, times(2)).handleRegistrationEvent(event);
        verify(channel).basicAck(7L, false);
        verify(channel, never()).basicNack(7L, false, false);
    }

    @Test
    void onRegistrationEvent_nacksWithoutRequeueToDlqWhenRetriesExhausted() throws Exception {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-3", "SV001", "INT3306", 3);
        when(emailNotificationService.handleRegistrationEvent(event))
                .thenThrow(new RuntimeException("persistent failure"));

        listener.onRegistrationEvent(event, channel, 99L);

        verify(emailNotificationService, times(3)).handleRegistrationEvent(event);
        verify(channel, never()).basicAck(99L, false);
        verify(channel).basicNack(99L, false, false);
    }

    @Test
    void onRegistrationEvent_immediatelyNacksInvalidEventWithoutRetry() throws Exception {
        CourseRegistrationEvent invalid = new CourseRegistrationEvent("notif-4", "", "INT3306", 3);
        when(emailNotificationService.handleRegistrationEvent(invalid))
                .thenThrow(new IllegalArgumentException("studentId must not be blank"));

        listener.onRegistrationEvent(invalid, channel, 11L);

        verify(emailNotificationService, times(1)).handleRegistrationEvent(invalid);
        verify(channel).basicNack(11L, false, false);
    }
}
