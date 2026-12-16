package com.university.tuition.service;

import com.university.tuition.config.TuitionProperties;
import com.university.tuition.dto.CourseRegistrationEvent;
import com.university.tuition.repository.ProcessedNotificationRepository;
import com.university.tuition.repository.TuitionRecordRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class TuitionIdempotencyRepositoryTest {

    @Autowired
    private ProcessedNotificationRepository processedRepository;

    @Autowired
    private TuitionRecordRepository tuitionRepository;

    @Test
    void duplicateNotificationDoesNotDoubleChargeStudent() {
        TuitionProperties props = new TuitionProperties();
        props.setPricePerCredit(500_000L);
        TuitionCalculationService service = new TuitionCalculationService(processedRepository, tuitionRepository, props);

        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-same", "SV001", "INT3306", 3);

        assertThat(service.calculateAndRecord(event)).isPresent();
        assertThat(service.calculateAndRecord(event)).isEmpty();

        assertThat(tuitionRepository.count()).isEqualTo(1);
        assertThat(tuitionRepository.sumTotalAmountByStudentId("SV001")).isEqualTo(1_500_000L);
    }
}
