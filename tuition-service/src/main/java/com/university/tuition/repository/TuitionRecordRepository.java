package com.university.tuition.repository;

import com.university.tuition.entity.TuitionRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface TuitionRecordRepository extends JpaRepository<TuitionRecord, Long> {

    List<TuitionRecord> findByStudentIdOrderByCalculatedAtAsc(String studentId);

    @Query("SELECT COALESCE(SUM(t.totalAmount), 0) FROM TuitionRecord t WHERE t.studentId = :studentId")
    long sumTotalAmountByStudentId(@Param("studentId") String studentId);
}
