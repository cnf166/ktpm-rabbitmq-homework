package com.university.tuition.service;

import com.university.tuition.config.TuitionProperties;
import com.university.tuition.dto.CourseRegistrationEvent;
import com.university.tuition.entity.TuitionRecord;
import com.university.tuition.repository.ProcessedNotificationRepository;
import com.university.tuition.repository.TuitionRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TuitionCalculationServiceTest {

    @Mock
    private ProcessedNotificationRepository processedRepository;

    @Mock
    private TuitionRecordRepository tuitionRepository;

    private ByteArrayOutputStream outputBuffer;
    private TuitionCalculationService service;

    @BeforeEach
    void setUp() {
        TuitionProperties properties = new TuitionProperties();
        properties.setPricePerCredit(500_000L);
        properties.setCurrency("VND");

        outputBuffer = new ByteArrayOutputStream();
        service = new TuitionCalculationService(
                processedRepository,
                tuitionRepository,
                properties,
                new PrintStream(outputBuffer, true, StandardCharsets.UTF_8)
        );
    }

    @Test
    void calculateAndRecord_computesTuitionUsingConfiguredPricePerCredit() {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-1", "SV001", "INT3306", 3);
        when(processedRepository.existsById("notif-1")).thenReturn(false);
        when(tuitionRepository.saveAndFlush(any(TuitionRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tuitionRepository.sumTotalAmountByStudentId("SV001")).thenReturn(1_500_000L);

        Optional<TuitionRecord> result = service.calculateAndRecord(event);

        assertThat(result).isPresent();
        assertThat(result.get().getTotalAmount()).isEqualTo(1_500_000L);
        assertThat(result.get().getPricePerCredit()).isEqualTo(500_000L);

        String console = outputBuffer.toString(StandardCharsets.UTF_8);
        assertThat(console)
                .contains("[TUITION] Student: SV001")
                .contains("Course: INT3306")
                .contains("Credits: 3")
                .contains("Price per credit: 500000 VND")
                .contains("Total: 1500000 VND");
    }

    @Test
    void calculateAndRecord_respectsCustomConfigurableRate() {
        TuitionProperties customProperties = new TuitionProperties();
        customProperties.setPricePerCredit(750_000L);
        customProperties.setCurrency("VND");

        TuitionCalculationService customService = new TuitionCalculationService(
                processedRepository,
                tuitionRepository,
                customProperties,
                new PrintStream(outputBuffer, true, StandardCharsets.UTF_8)
        );

        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-custom", "SV002", "INT3401", 4);
        when(processedRepository.existsById("notif-custom")).thenReturn(false);
        when(tuitionRepository.saveAndFlush(any(TuitionRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tuitionRepository.sumTotalAmountByStudentId("SV002")).thenReturn(3_000_000L);

        Optional<TuitionRecord> result = customService.calculateAndRecord(event);

        assertThat(result).isPresent();
        assertThat(result.get().getTotalAmount()).isEqualTo(3_000_000L);
    }

    @Test
    void calculateAndRecord_skipsDuplicateNotificationId() {
        CourseRegistrationEvent event = new CourseRegistrationEvent("notif-dup", "SV001", "INT3306", 3);
        when(processedRepository.existsById("notif-dup")).thenReturn(true);

        Optional<TuitionRecord> result = service.calculateAndRecord(event);

        assertThat(result).isEmpty();
        verify(tuitionRepository, never()).saveAndFlush(any());
        assertThat(outputBuffer.toString(StandardCharsets.UTF_8)).isEmpty();
    }
}
