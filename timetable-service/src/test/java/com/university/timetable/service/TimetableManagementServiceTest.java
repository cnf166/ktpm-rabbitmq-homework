package com.university.timetable.service;

import com.university.timetable.dto.CourseRegistrationEvent;
import com.university.timetable.entity.TimetableEntry;
import com.university.timetable.repository.ProcessedNotificationRepository;
import com.university.timetable.repository.TimetableEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TimetableManagementServiceTest {

    @Mock
    private ProcessedNotificationRepository processedRepository;

    @Mock
    private TimetableEntryRepository timetableRepository;

    private ByteArrayOutputStream outputBuffer;
    private TimetableManagementService service;

    @BeforeEach
    void setUp() {
        outputBuffer = new ByteArrayOutputStream();
        service = new TimetableManagementService(
                processedRepository,
                timetableRepository,
                new PrintStream(outputBuffer, true, StandardCharsets.UTF_8)
        );
    }

    @Test
    void addCourse_updatesStudentCourseListAndPrintsFormattedOutput() {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-2", "SV001", "INT3401", 3);
        when(processedRepository.existsById("notif-2")).thenReturn(false);
        when(timetableRepository.existsByStudentIdAndCourseId("SV001", "INT3401")).thenReturn(false);
        when(timetableRepository.findByStudentIdOrderByAddedAtAscIdAsc("SV001")).thenReturn(List.of(
                new TimetableEntry("SV001", "INT3306", 3, Instant.now()),
                new TimetableEntry("SV001", "INT3401", 3, Instant.now())
        ));

        boolean processed = service.addCourse(event);

        assertThat(processed).isTrue();
        verify(timetableRepository).saveAndFlush(any(TimetableEntry.class));

        String console = outputBuffer.toString(StandardCharsets.UTF_8);
        assertThat(console)
                .contains("[TIMETABLE] Student: SV001")
                .contains("Registered courses:")
                .contains("- INT3306 (3 credits)")
                .contains("- INT3401 (3 credits)");
    }

    @Test
    void addCourse_skipsDuplicateNotificationId() {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-dup", "SV001", "INT3306", 3);
        when(processedRepository.existsById("notif-dup")).thenReturn(true);

        boolean processed = service.addCourse(event);

        assertThat(processed).isFalse();
        verify(timetableRepository, never()).saveAndFlush(any());
        assertThat(outputBuffer.toString(StandardCharsets.UTF_8)).isEmpty();
    }
}
