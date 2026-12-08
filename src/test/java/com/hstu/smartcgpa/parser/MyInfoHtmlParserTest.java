package com.hstu.smartcgpa.parser;

import com.hstu.smartcgpa.dto.ImportPreviewDto;
import com.hstu.smartcgpa.dto.ParsedCourseDto;
import com.hstu.smartcgpa.dto.ParsedSemesterDto;
import com.hstu.smartcgpa.exception.MyInfoParseException;
import com.hstu.smartcgpa.model.CourseType;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatStatus;
import com.hstu.smartcgpa.validation.CourseInputValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MyInfoHtmlParserTest {

    private MyInfoHtmlParser parser;
    private List<GradeConfiguration> hstuGrades;

    @BeforeEach
    void setUp() {
        parser = new MyInfoHtmlParser(new CourseInputValidator());
        hstuGrades = List.of(
                new GradeConfiguration("A+", new BigDecimal("4.00"), 1),
                new GradeConfiguration("A", new BigDecimal("3.75"), 2),
                new GradeConfiguration("A-", new BigDecimal("3.50"), 3),
                new GradeConfiguration("B+", new BigDecimal("3.25"), 4),
                new GradeConfiguration("B", new BigDecimal("3.00"), 5),
                new GradeConfiguration("B-", new BigDecimal("2.75"), 6),
                new GradeConfiguration("C+", new BigDecimal("2.50"), 7),
                new GradeConfiguration("C", new BigDecimal("2.25"), 8),
                new GradeConfiguration("D", new BigDecimal("2.00"), 9),
                new GradeConfiguration("F", new BigDecimal("0.00"), 10)
        );
    }

    @Test
    void parsesRealMyInfoFixtureAccurately() throws IOException {
        String html = new ClassPathResource("fixtures/Myinfo-HSTU_6ea53841.html")
                .getContentAsString(StandardCharsets.UTF_8);

        ImportPreviewDto preview = parser.parse(html, hstuGrades);

        assertThat(preview.hasErrors()).isFalse();
        assertThat(preview.getDetectedStudentName()).isEqualTo("MD. YEASIN ARAFAT");
        assertThat(preview.getSemesters()).hasSize(4);
        assertThat(preview.getTotalCoursesCount()).isEqualTo(29);

        // Panel 1: Level-1 Semester-I, 2026, Unpublished, Repeat MEE 101
        ParsedSemesterDto sem1_2026 = preview.getSemesters().get(0);
        assertThat(sem1_2026.getLevelNumber()).isEqualTo(1);
        assertThat(sem1_2026.getSemesterNumber()).isEqualTo(1);
        assertThat(sem1_2026.getAcademicYear()).isEqualTo(2026);
        assertThat(sem1_2026.getPublicationStatus()).isEqualTo(PublicationStatus.UNPUBLISHED);
        assertThat(sem1_2026.getCourses()).hasSize(1);

        ParsedCourseDto repeatMee = sem1_2026.getCourses().get(0);
        assertThat(repeatMee.getSerialNumber()).isEqualTo(1);
        assertThat(repeatMee.getExternalRecordId()).isEqualTo("362722");
        assertThat(repeatMee.getCourseCode()).isEqualTo("MEE 101");
        assertThat(repeatMee.getCredit()).isEqualByComparingTo("3.00");
        assertThat(repeatMee.getCourseType()).isEqualTo(CourseType.THEORETICAL);
        assertThat(repeatMee.getRepeatStatus()).isEqualTo(RepeatStatus.REPEAT);
        assertThat(repeatMee.getLetterGrade()).isNull();
        assertThat(repeatMee.getGradePoint()).isNull();
        assertThat(repeatMee.getPublicationStatus()).isEqualTo(PublicationStatus.UNPUBLISHED);

        // Panel 2: Level-2 Semester-I, 2025, Unpublished, 10 Regular courses
        ParsedSemesterDto sem2_2025 = preview.getSemesters().get(1);
        assertThat(sem2_2025.getLevelNumber()).isEqualTo(2);
        assertThat(sem2_2025.getSemesterNumber()).isEqualTo(1);
        assertThat(sem2_2025.getAcademicYear()).isEqualTo(2025);
        assertThat(sem2_2025.getPublicationStatus()).isEqualTo(PublicationStatus.UNPUBLISHED);
        assertThat(sem2_2025.getCourses()).hasSize(10);
        assertThat(sem2_2025.getCourses()).allMatch(c -> c.getLetterGrade() == null && c.getGradePoint() == null);
        assertThat(sem2_2025.getCourses().get(0).getCourseCode()).isEqualTo("EEE 210");
        assertThat(sem2_2025.getCourses().get(0).getCourseType()).isEqualTo(CourseType.SESSIONAL);
        assertThat(sem2_2025.getCourses().get(0).getCredit()).isEqualByComparingTo("0.75");

        // Panel 3: Level-1 Semester-II, 2024, Publish -> Published, 9 courses
        ParsedSemesterDto sem1_2_2024 = preview.getSemesters().get(2);
        assertThat(sem1_2_2024.getLevelNumber()).isEqualTo(1);
        assertThat(sem1_2_2024.getSemesterNumber()).isEqualTo(2);
        assertThat(sem1_2_2024.getAcademicYear()).isEqualTo(2024);
        assertThat(sem1_2_2024.getPublicationStatus()).isEqualTo(PublicationStatus.PUBLISHED);
        assertThat(sem1_2_2024.getCourses()).hasSize(9);
        assertThat(sem1_2_2024.getCourses().get(7).getCourseCode()).isEqualTo("CSE 152");
        assertThat(sem1_2_2024.getCourses().get(7).getLetterGrade()).isEqualTo("A+");
        assertThat(sem1_2_2024.getCourses().get(7).getGradePoint()).isEqualByComparingTo("4.00");

        // Panel 4: Level-1 Semester-I, 2024, Publish -> Published, 9 courses including Re-Enrolled MEE 101
        ParsedSemesterDto sem1_1_2024 = preview.getSemesters().get(3);
        assertThat(sem1_1_2024.getLevelNumber()).isEqualTo(1);
        assertThat(sem1_1_2024.getSemesterNumber()).isEqualTo(1);
        assertThat(sem1_1_2024.getAcademicYear()).isEqualTo(2024);
        assertThat(sem1_1_2024.getPublicationStatus()).isEqualTo(PublicationStatus.PUBLISHED);
        assertThat(sem1_1_2024.getCourses()).hasSize(9);

        ParsedCourseDto reEnrolledMee = sem1_1_2024.getCourses().get(3);
        assertThat(reEnrolledMee.getExternalRecordId()).isEqualTo("173286");
        assertThat(reEnrolledMee.getCourseCode()).isEqualTo("MEE 101");
        assertThat(reEnrolledMee.getRepeatStatus()).isEqualTo(RepeatStatus.RE_ENROLLED);
        assertThat(reEnrolledMee.getLetterGrade()).isEqualTo("D");
        assertThat(reEnrolledMee.getGradePoint()).isEqualByComparingTo("2.00");
    }

    @Test
    void reportsDetailedErrorsInsteadOfSilentlyIgnoringInvalidRows() {
        String malformedHtml = """
                <html><body>
                  <div class="panel panel-primary">
                    <div class="panel-heading">
                      <h4 class="panel-title">
                        B.Sc. in CSE Level 1 Semester I, 2024
                        <small>(Level-1 Semester-I)</small>
                        <span class="badge bg-green">Publish</span>
                      </h4>
                    </div>
                    <div class="panel-body">
                      <table>
                        <thead>
                          <tr><th>#</th><th>Course Code</th><th>Course Name</th><th>Credit</th><th>Type</th><th>Repeat Status</th><th>LG</th></tr>
                        </thead>
                        <tbody>
                          <tr>
                            <td>1</td><td>CSE 101</td><td>Intro <script>alert('xss')</script>CS</td><td>abc</td><td>Theoretical</td><td>Regular</td><td>Z+</td>
                          </tr>
                          <tr>
                            <td>2</td><td>BAD</td>
                          </tr>
                        </tbody>
                      </table>
                    </div>
                  </div>
                </body></html>
                """;

        ImportPreviewDto preview = parser.parse(malformedHtml, hstuGrades);
        assertThat(preview.hasErrors()).isTrue();
        ParsedSemesterDto sem = preview.getSemesters().get(0);
        assertThat(sem.getPanelErrors()).anyMatch(e -> e.contains("Expected at least 7 columns"));
        ParsedCourseDto badCourse = sem.getCourses().get(0);
        assertThat(badCourse.getCourseName()).isEqualTo("Intro CS");
        assertThat(badCourse.getRowErrors()).anyMatch(e -> e.contains("Invalid credit value"));
        assertThat(badCourse.getRowErrors()).anyMatch(e -> e.contains("Unrecognized letter grade"));
    }

    @Test
    void throwsParseExceptionWhenNoResultPanelsExist() {
        assertThatThrownBy(() -> parser.parse("<html><body><p>Not MyInfo</p></body></html>", hstuGrades))
                .isInstanceOf(MyInfoParseException.class)
                .hasMessageContaining("div.panel");
    }
}
