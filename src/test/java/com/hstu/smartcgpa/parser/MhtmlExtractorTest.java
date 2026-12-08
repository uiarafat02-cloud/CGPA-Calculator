package com.hstu.smartcgpa.parser;

import com.hstu.smartcgpa.dto.ImportPreviewDto;
import com.hstu.smartcgpa.exception.MyInfoParseException;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.validation.CourseInputValidator;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MhtmlExtractorTest {

    private final MhtmlExtractor mhtmlExtractor = new MhtmlExtractor();
    private final MyInfoHtmlParser htmlParser = new MyInfoHtmlParser(new CourseInputValidator());

    @Test
    void extractsAndParsesRealMyInfoFixtureFromBase64MhtmlArchive() throws IOException {
        byte[] fixtureBytes = new ClassPathResource("fixtures/Myinfo-HSTU_6ea53841.html")
                .getContentAsByteArray();
        String base64Html = Base64.getMimeEncoder(76, "\r\n".getBytes(StandardCharsets.US_ASCII))
                .encodeToString(fixtureBytes);

        String mhtml = "From: <Saved by Blink>\r\n"
                + "Subject: Myinfo-HSTU\r\n"
                + "MIME-Version: 1.0\r\n"
                + "Content-Type: multipart/related;\r\n"
                + "\ttype=\"text/html\";\r\n"
                + "\tboundary=\"----MultipartBoundary--HSTU123456----\"\r\n\r\n"
                + "------MultipartBoundary--HSTU123456----\r\n"
                + "Content-Type: text/html; charset=\"utf-8\"\r\n"
                + "Content-Transfer-Encoding: base64\r\n"
                + "Content-Location: https://myinfo.hstu.ac.bd/home/past_examinations\r\n\r\n"
                + base64Html + "\r\n"
                + "------MultipartBoundary--HSTU123456------\r\n";

        String extractedHtml = mhtmlExtractor.extractHtml(mhtml.getBytes(StandardCharsets.UTF_8));
        List<GradeConfiguration> grades = List.of(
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

        ImportPreviewDto preview = htmlParser.parse(extractedHtml, grades);
        assertThat(preview.hasErrors()).isFalse();
        assertThat(preview.getSemesters()).hasSize(4);
        assertThat(preview.getTotalCoursesCount()).isEqualTo(29);
    }

    @Test
    void extractsQuotedPrintableHtmlPartFromMhtml() {
        String mhtml = "MIME-Version: 1.0\r\n"
                + "Content-Type: multipart/related; boundary=\"BOUND\"\r\n\r\n"
                + "--BOUND\r\n"
                + "Content-Type: text/html; charset=utf-8\r\n"
                + "Content-Transfer-Encoding: quoted-printable\r\n\r\n"
                + "<html><body><div class=3D\"panel\"><div class=3D\"panel-heading\"><h4>Level 1=20Semester I, 2024</h4></div></div></body></html>\r\n"
                + "--BOUND--\r\n";

        String html = mhtmlExtractor.extractHtml(mhtml.getBytes(StandardCharsets.UTF_8));
        assertThat(html).contains("<div class=\"panel\">");
        assertThat(html).contains("Level 1 Semester I, 2024");
    }

    @Test
    void throwsWhenNoHtmlPartExistsInMhtml() {
        String mhtmlWithoutHtml = "MIME-Version: 1.0\r\n"
                + "Content-Type: text/plain; charset=utf-8\r\n\r\n"
                + "Just plain text.\r\n";

        assertThatThrownBy(() -> mhtmlExtractor.extractHtml(mhtmlWithoutHtml.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(MyInfoParseException.class);
    }
}
