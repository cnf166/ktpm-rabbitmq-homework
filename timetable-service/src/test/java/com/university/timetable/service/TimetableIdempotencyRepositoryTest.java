package com.university.timetable.service;

import com.university.timetable.dto.CourseRegistrationEvent;
import com.university.timetable.repository.ProcessedNotificationRepository;
import com.university.timetable.repository.TimetableEntryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class TimetableIdempotencyRepositoryTest {

    @Autowired
    private ProcessedNotificationRepository processedRepository;

    @Autowired
    private TimetableEntryRepository timetableRepository;

    @Test
    void multipleCoursesAreTrackedAndDuplicateNotificationIsIgnored() {
        TimetableManagementService service = new TimetableManagementService(processedRepository, timetableRepository);

        CourseRegistrationEvent event1 = new CourseRegistrationEvent("notif-1", "SV001", "INT3306", 3);
        CourseRegistrationEvent event2 = new CourseRegistrationEvent("notif-2", "SV001", "INT3401", 3);

        assertThat(service.addCourse(event1)).isTrue();
        assertThat(service.addCourse(event1)).isFalse();
        assertThat(service.addCourse(event2)).isTrue();

        var entries = timetableRepository.findByStudentIdOrderByAddedAtAscIdAsc("SV001");
        assertThat(entries).hasSize(2);
        assertThat(entries.get(0).getCourseId()).isEqualTo("INT3306");
        assertThat(entries.get(1).getCourseId()).isEqualTo("INT3401");
    }
}
