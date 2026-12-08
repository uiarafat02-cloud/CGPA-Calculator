package com.hstu.smartcgpa.repository;

import com.hstu.smartcgpa.model.ImportHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ImportHistoryRepository extends JpaRepository<ImportHistory, Long> {

    List<ImportHistory> findByStudentProfileIdOrderByImportedAtDesc(Long studentProfileId);

    Optional<ImportHistory> findFirstByStudentProfileIdAndFileSha256AndDuplicateDetectedFalse(
            Long studentProfileId,
            String fileSha256
    );
}
