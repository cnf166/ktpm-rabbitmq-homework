package com.university.tuition.messaging;

import com.rabbitmq.client.Channel;
import com.university.tuition.dto.CourseRegistrationEvent;
import com.university.tuition.service.TuitionCalculationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TuitionRegistrationListenerTest {

    @Mock
    private TuitionCalculationService service;

    @Mock
    private Channel channel;

    private TuitionRegistrationListener listener;

    @BeforeEach
    void setUp() {
        listener = new TuitionRegistrationListener(service, 3, 0);
    }

    @Test
    void onRegistrationEvent_acksOnSuccess() throws Exception {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-1", "SV001", "INT3306", 3);
        when(service.calculateAndRecord(event)).thenReturn(Optional.empty());

        listener.onRegistrationEvent(event, channel, 10L);

        verify(channel).basicAck(10L, false);
        verify(channel, never()).basicNack(10L, false, false);
    }

    @Test
    void onRegistrationEvent_nacksToDlqAfterExhaustingRetries() throws Exception {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-err", "SV001", "INT3306", 3);
        when(service.calculateAndRecord(event)).thenThrow(new RuntimeException("DB unavailable"));

        listener.onRegistrationEvent(event, channel, 15L);

        verify(service, times(3)).calculateAndRecord(event);
        verify(channel, never()).basicAck(15L, false);
        verify(channel).basicNack(15L, false, false);
    }
}
