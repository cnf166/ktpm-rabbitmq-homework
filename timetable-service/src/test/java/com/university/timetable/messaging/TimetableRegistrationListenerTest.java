package com.university.timetable.messaging;

import com.rabbitmq.client.Channel;
import com.university.timetable.dto.CourseRegistrationEvent;
import com.university.timetable.service.TimetableManagementService;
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
class TimetableRegistrationListenerTest {

    @Mock
    private TimetableManagementService service;

    @Mock
    private Channel channel;

    private TimetableRegistrationListener listener;

    @BeforeEach
    void setUp() {
        listener = new TimetableRegistrationListener(service, 3, 0);
    }

    @Test
    void onRegistrationEvent_acksOnSuccess() throws Exception {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-1", "SV001", "INT3306", 3);
        when(service.addCourse(event)).thenReturn(true);

        listener.onRegistrationEvent(event, channel, 5L);

        verify(channel).basicAck(5L, false);
        verify(channel, never()).basicNack(5L, false, false);
    }

    @Test
    void onRegistrationEvent_nacksToDlqWhenRetriesExhausted() throws Exception {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-fail", "SV001", "INT3306", 3);
        when(service.addCourse(event)).thenThrow(new RuntimeException("Storage failure"));

        listener.onRegistrationEvent(event, channel, 8L);

        verify(service, times(3)).addCourse(event);
        verify(channel, never()).basicAck(8L, false);
        verify(channel).basicNack(8L, false, false);
    }
}
