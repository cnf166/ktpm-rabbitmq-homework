package com.university.registration.service;

import com.university.registration.dto.CourseRegistrationEvent;
import com.university.registration.dto.CreateRegistrationRequest;
import com.university.registration.dto.RegistrationResponse;
import com.university.registration.entity.CourseRegistration;
import com.university.registration.messaging.RegistrationEventPublisher;
import com.university.registration.repository.CourseRegistrationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RegistrationServiceTest {

    @Mock
    private CourseRegistrationRepository repository;

    @Mock
    private RegistrationEventPublisher eventPublisher;

    private RegistrationService registrationService;

    @BeforeEach
    void setUp() {
        registrationService = new RegistrationService(repository, eventPublisher);
    }

    @Test
    void register_persistsRegistrationAndPublishesEvent() {
        CreateRegistrationRequest request = new CreateRegistrationRequest("SV001", "INT3306", 3);
        when(repository.existsByStudentIdAndCourseId("SV001", "INT3306")).thenReturn(false);
        when(repository.save(any(CourseRegistration.class))).thenAnswer(invocation -> invocation.getArgument(0));

        RegistrationResponse response = registrationService.register(request);

        assertThat(response.studentId()).isEqualTo("SV001");
        assertThat(response.courseId()).isEqualTo("INT3306");
        assertThat(response.credits()).isEqualTo(3);
        assertThat(response.notificationId()).isNotBlank();

        ArgumentCaptor<CourseRegistrationEvent> eventCaptor = ArgumentCaptor.forClass(CourseRegistrationEvent.class);
        verify(eventPublisher).publish(eventCaptor.capture());

        CourseRegistrationEvent publishedEvent = eventCaptor.getValue();
        assertThat(publishedEvent.notificationId()).isEqualTo(response.notificationId());
        assertThat(publishedEvent.studentId()).isEqualTo("SV001");
        assertThat(publishedEvent.courseId()).isEqualTo("INT3306");
        assertThat(publishedEvent.credits()).isEqualTo(3);
    }

    @Test
    void register_rejectsDuplicateStudentCourseWithoutPublishingEvent() {
        CreateRegistrationRequest request = new CreateRegistrationRequest("SV001", "INT3306", 3);
        when(repository.existsByStudentIdAndCourseId("SV001", "INT3306")).thenReturn(true);

        assertThatThrownBy(() -> registrationService.register(request))
                .isInstanceOf(DuplicateRegistrationException.class)
                .hasMessageContaining("SV001")
                .hasMessageContaining("INT3306");

        verify(repository, never()).save(any());
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    void getRegistrations_returnsFilteredOrAllRecords() {
        CourseRegistration record = new CourseRegistration(
                "notif-1", "SV001", "INT3306", 3, Instant.now());
        when(repository.findByStudentIdOrderByRegisteredAtAsc("SV001")).thenReturn(List.of(record));
        when(repository.findAllByOrderByRegisteredAtAsc()).thenReturn(List.of(record));

        assertThat(registrationService.getRegistrations("SV001")).hasSize(1);
        assertThat(registrationService.getRegistrations(null)).hasSize(1);
    }
}
