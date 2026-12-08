package com.hstu.smartcgpa.service;

import com.hstu.smartcgpa.dto.ImportPreviewDto;
import com.hstu.smartcgpa.exception.DuplicateImportException;
import com.hstu.smartcgpa.exception.InvalidFileUploadException;
import com.hstu.smartcgpa.model.ImportHistory;
import com.hstu.smartcgpa.model.Semester;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.repository.ImportHistoryRepository;
import com.hstu.smartcgpa.repository.SemesterRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ImportServiceTest {

    @Autowired
    private ImportService importService;

    @Autowired
    private AcademicContextService academicContextService;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private ImportHistoryRepository importHistoryRepository;

    @Test
    void importsRealFixtureAndBlocksAccidentalDuplicateImport() throws IOException {
        byte[] bytes = new ClassPathResource("fixtures/Myinfo-HSTU_6ea53841.html").getContentAsByteArray();
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "Myinfo-HSTU.html",
                "text/html",
                bytes
        );

        ImportPreviewDto preview = importService.parseUploadPreview(file);
        assertThat(preview.isDuplicateFileDetected()).isFalse();
        assertThat(preview.getSemesters()).hasSize(4);

        ImportHistory history = importService.confirmAndSaveImport(preview);
        assertThat(history.getImportedSemestersCount()).isEqualTo(4);
        assertThat(history.getImportedCoursesCount()).isEqualTo(29);

        StudentProfile profile = academicContextService.getActiveProfile();
        assertThat(profile.getFullName()).isEqualTo("MD. YEASIN ARAFAT");

        List<Semester> storedSemesters = semesterRepository
                .findByStudentProfileIdOrderByLevelNumberAscSemesterNumberAscAcademicYearAsc(profile.getId());
        assertThat(storedSemesters).hasSize(4);

        // Re-uploading the exact same file flags duplicate and blocks blind save
        ImportPreviewDto duplicatePreview = importService.parseUploadPreview(file);
        assertThat(duplicatePreview.isDuplicateFileDetected()).isTrue();

        assertThatThrownBy(() -> importService.confirmAndSaveImport(duplicatePreview))
                .isInstanceOf(DuplicateImportException.class);

        assertThat(importHistoryRepository.findByStudentProfileIdOrderByImportedAtDesc(profile.getId()))
                .anyMatch(ImportHistory::isDuplicateDetected);
    }

    @Test
    void rejectsUnsupportedUploadExtensions() {
        MockMultipartFile badFile = new MockMultipartFile(
                "file",
                "malicious.exe",
                "application/octet-stream",
                "MZ".getBytes()
        );

        assertThatThrownBy(() -> importService.parseUploadPreview(badFile))
                .isInstanceOf(InvalidFileUploadException.class)
                .hasMessageContaining("Unsupported file type");
    }
}
