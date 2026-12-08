package com.hstu.smartcgpa.parser;

import com.hstu.smartcgpa.dto.ImportPreviewDto;
import com.hstu.smartcgpa.dto.ParsedCourseDto;
import com.hstu.smartcgpa.dto.ParsedSemesterDto;
import com.hstu.smartcgpa.exception.MyInfoParseException;
import com.hstu.smartcgpa.model.CourseType;
import com.hstu.smartcgpa.model.GradeConfiguration;
import com.hstu.smartcgpa.model.PublicationStatus;
import com.hstu.smartcgpa.model.RepeatStatus;
import com.hstu.smartcgpa.util.HtmlSanitizerUtils;
import com.hstu.smartcgpa.validation.CourseInputValidator;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class MyInfoHtmlParser {

    private static final Pattern LEVEL_SEMESTER_PATTERN =
            Pattern.compile("(?i)Level\\s*[-:]?\\s*([1-6])\\s*,?\\s*(?:Semester|Sem\\.?|Term)\\s*[-:]?\\s*(II|I|2nd|1st|Second|First|2|1)\\b");

    private static final Pattern ACADEMIC_YEAR_PATTERN =
            Pattern.compile("\\b(19\\d{2}|20\\d{2}|21\\d{2})\\b");

    private static final Pattern PROGRAM_SPLIT_PATTERN =
            Pattern.compile("(?i)\\bLevel\\b");

    private static final Pattern DIGITS_PATTERN =
            Pattern.compile("\\d+");

    private static final Pattern STUDENT_ID_URL_PATTERN =
            Pattern.compile("(?i)/img/student/(\\d{4,12})");

    private static final Pattern STUDENT_ID_SAVED_FILE_PATTERN =
            Pattern.compile("(?i)[/\\\\](\\d{5,10})(?:\\.(?:jpg|jpeg|png|webp|gif|bmp))?(?:\\.download)?$");

    private static final Pattern STUDENT_ID_TEXT_PATTERN =
            Pattern.compile("(?i)(?:Student\\s*ID|ID)\\s*[:#-]*\\s*(\\d{5,12})");

    private static final Pattern DEPT_IN_PROGRAM_PATTERN =
            Pattern.compile("(?i)\\bin\\s+(.+)$");

    private final CourseInputValidator courseInputValidator;

    public MyInfoHtmlParser(CourseInputValidator courseInputValidator) {
        this.courseInputValidator = courseInputValidator;
    }

    public ImportPreviewDto parse(String rawHtml, List<GradeConfiguration> gradeConfigurations) {
        if (rawHtml == null || rawHtml.isBlank()) {
            throw new MyInfoParseException("Uploaded HTML content is empty.");
        }

        Map<String, GradeConfiguration> activeGradeMap = new HashMap<>();
        for (GradeConfiguration gc : gradeConfigurations) {
            if (gc.isActive() && gc.getLetterGrade() != null) {
                activeGradeMap.put(gc.getLetterGrade().trim().toUpperCase(), gc);
            }
        }

        Document doc = Jsoup.parse(rawHtml);
        ImportPreviewDto preview = new ImportPreviewDto();
        preview.setDetectedStudentName(extractStudentName(doc));
        preview.setDetectedStudentId(extractStudentId(doc));

        Elements rawPanels = doc.select("div.panel");
        if (rawPanels.isEmpty()) {
            throw new MyInfoParseException(
                    "No semester result containers (div.panel) were found. Please upload the saved MyInfo Exam Results page."
            );
        }

        Set<String> seenSemesterKeys = new HashSet<>();
        int panelIndex = 0;

        for (Element panel : rawPanels) {
            // Skip outer wrapper panels that enclose nested div.panel containers with tables
            if (!panel.select("div.panel table").isEmpty()) {
                continue;
            }
            panelIndex++;
            Element headingEl = panel.selectFirst(".panel-heading");
            Element tableEl = panel.selectFirst("table");

            if (headingEl == null && tableEl == null) {
                continue;
            }

            ParsedSemesterDto semesterDto = new ParsedSemesterDto();
            String contextLabel = "Panel #" + panelIndex;

            if (headingEl == null) {
                semesterDto.getPanelErrors().add(contextLabel + ": Missing .panel-heading element.");
            } else {
                parsePanelHeading(headingEl, semesterDto, contextLabel);
                contextLabel = semesterDto.getCanonicalLabel();
            }

            if (semesterDto.getLevelNumber() != null
                    && semesterDto.getSemesterNumber() != null
                    && semesterDto.getAcademicYear() != null) {
                String compositeKey = semesterDto.getLevelNumber() + "-"
                        + semesterDto.getSemesterNumber() + "-"
                        + semesterDto.getAcademicYear();
                if (!seenSemesterKeys.add(compositeKey)) {
                    semesterDto.getPanelErrors().add(
                            "Duplicate semester panel detected in file for " + semesterDto.getCanonicalLabel() + "."
                    );
                }
            }

            if (tableEl == null) {
                semesterDto.getPanelErrors().add(contextLabel + ": Missing results table.");
            } else {
                parseCoursesTable(tableEl, semesterDto, activeGradeMap, contextLabel);
            }

            preview.getSemesters().add(semesterDto);
        }

        if (preview.getSemesters().isEmpty()) {
            throw new MyInfoParseException("No valid MyInfo result panels containing course tables were found.");
        }

        preview.setDetectedDepartment(extractDepartment(preview.getSemesters()));
        preview.setDetectedSession(extractSession(preview.getSemesters()));

        return preview;
    }

    private String extractStudentName(Document doc) {
        for (String selector : List.of(".user-panel .info p", ".user-menu .hidden-xs", ".user-header p")) {
            Element el = doc.selectFirst(selector);
            if (el != null) {
                Element clone = el.clone();
                clone.select("small, i, .caret").remove();
                String cleaned = HtmlSanitizerUtils.cleanPlainText(clone.text());
                if (!cleaned.isBlank() && !"HSTU Student".equalsIgnoreCase(cleaned)) {
                    return cleaned;
                }
            }
        }
        return null;
    }

    private String extractStudentId(Document doc) {
        Elements imgCandidates = new Elements();
        imgCandidates.addAll(doc.select("img[src*=/img/student/]"));
        imgCandidates.addAll(doc.select(".user-panel img, .user-menu img.user-image, .user-header img"));

        for (Element img : imgCandidates) {
            String src = img.attr("src").trim();
            if (src.isEmpty() || src.startsWith("data:") || src.startsWith("cid:") || src.startsWith("blob:")) {
                continue;
            }
            Matcher urlMatcher = STUDENT_ID_URL_PATTERN.matcher(src);
            if (urlMatcher.find()) {
                return urlMatcher.group(1);
            }
            int qIdx = src.indexOf('?');
            String srcNoQuery = qIdx >= 0 ? src.substring(0, qIdx) : src;
            int hIdx = srcNoQuery.indexOf('#');
            if (hIdx >= 0) {
                srcNoQuery = srcNoQuery.substring(0, hIdx);
            }
            Matcher savedMatcher = STUDENT_ID_SAVED_FILE_PATTERN.matcher(srcNoQuery);
            if (savedMatcher.find()) {
                return savedMatcher.group(1);
            }
        }

        String infoText = HtmlSanitizerUtils.cleanPlainText(
                (doc.selectFirst(".user-panel .info") != null ? doc.selectFirst(".user-panel .info").text() : "")
                        + " "
                        + (doc.selectFirst(".user-header") != null ? doc.selectFirst(".user-header").text() : "")
        );
        Matcher textMatcher = STUDENT_ID_TEXT_PATTERN.matcher(infoText);
        if (textMatcher.find()) {
            return textMatcher.group(1);
        }
        return null;
    }

    private String extractDepartment(List<ParsedSemesterDto> semesters) {
        for (ParsedSemesterDto s : semesters) {
            if (s.getProgramTitle() != null && !s.getProgramTitle().isBlank()) {
                String cleanedProgram = s.getProgramTitle()
                        .replaceAll("\\(\\s+", "(")
                        .replaceAll("\\s+\\)", ")")
                        .trim();
                Matcher m = DEPT_IN_PROGRAM_PATTERN.matcher(cleanedProgram);
                if (m.find()) {
                    return HtmlSanitizerUtils.cleanPlainText(m.group(1));
                }
                return HtmlSanitizerUtils.cleanPlainText(cleanedProgram);
            }
        }
        return null;
    }

    private String extractSession(List<ParsedSemesterDto> semesters) {
        Integer minYear = null;
        for (ParsedSemesterDto s : semesters) {
            if (s.getAcademicYear() != null && s.getAcademicYear() >= 1990 && s.getAcademicYear() <= 2100) {
                if (minYear == null || s.getAcademicYear() < minYear) {
                    minYear = s.getAcademicYear();
                }
            }
        }
        return minYear != null ? (minYear - 1) + "-" + minYear : null;
    }

    private void parsePanelHeading(Element headingEl, ParsedSemesterDto semesterDto, String fallbackContext) {
        Element titleEl = headingEl.selectFirst(".panel-title");
        if (titleEl == null) {
            titleEl = headingEl;
        }

        Element badgeEl = titleEl.selectFirst(".badge");
        if (badgeEl == null) {
            badgeEl = headingEl.selectFirst(".badge");
        }

        if (badgeEl != null) {
            String rawStatus = HtmlSanitizerUtils.cleanPlainText(badgeEl.text());
            try {
                semesterDto.setPublicationStatus(PublicationStatus.fromRaw(rawStatus));
            } catch (IllegalArgumentException ex) {
                semesterDto.getPanelErrors().add(fallbackContext + ": " + ex.getMessage());
            }
        } else {
            semesterDto.getPanelErrors().add(fallbackContext + ": Missing publication status badge.");
        }

        Element smallEl = titleEl.selectFirst("small");
        String smallText = smallEl != null ? HtmlSanitizerUtils.cleanPlainText(smallEl.text()) : "";

        Element titleClone = titleEl.clone();
        titleClone.select(".badge").remove();
        titleClone.select("small").remove();
        String mainHeadingText = HtmlSanitizerUtils.cleanPlainText(titleClone.text());

        // Prefer the cleaner <small> element for Level & Semester, falling back to main heading text.
        Matcher levelSemMatcher = LEVEL_SEMESTER_PATTERN.matcher(smallText);
        if (!levelSemMatcher.find()) {
            levelSemMatcher = LEVEL_SEMESTER_PATTERN.matcher(mainHeadingText);
            if (!levelSemMatcher.find()) {
                semesterDto.getPanelErrors().add(
                        fallbackContext + ": Could not extract Level and Semester from heading '" + mainHeadingText + "'."
                );
            }
        }

        if (levelSemMatcher.hasMatch()) {
            semesterDto.setLevelNumber(Integer.parseInt(levelSemMatcher.group(1)));
            semesterDto.setSemesterNumber(parseSemesterNumber(levelSemMatcher.group(2)));
        }

        // Extract Academic Year from main heading text (e.g. ", 2026"), falling back to <small> text.
        Matcher yearMatcher = ACADEMIC_YEAR_PATTERN.matcher(mainHeadingText);
        Integer lastYear = null;
        while (yearMatcher.find()) {
            lastYear = Integer.parseInt(yearMatcher.group(1));
        }
        if (lastYear == null && !smallText.isBlank()) {
            Matcher smallYearMatcher = ACADEMIC_YEAR_PATTERN.matcher(smallText);
            while (smallYearMatcher.find()) {
                lastYear = Integer.parseInt(smallYearMatcher.group(1));
            }
        }
        if (lastYear == null) {
            semesterDto.getPanelErrors().add(
                    fallbackContext + ": Could not extract Academic Year from heading '" + mainHeadingText + "'."
            );
        } else {
            semesterDto.setAcademicYear(lastYear);
        }

        // Extract Program Title cleanly before "Level".
        String[] splitProgram = PROGRAM_SPLIT_PATTERN.split(mainHeadingText, 2);
        String programTitle = splitProgram.length > 0 ? splitProgram[0].replaceAll("[,\\s]+$", "").trim() : "";
        semesterDto.setProgramTitle(programTitle.isBlank() ? mainHeadingText : programTitle);

        if (semesterDto.getLevelNumber() != null && semesterDto.getSemesterNumber() != null) {
            String roman = semesterDto.getSemesterNumber() == 2 ? "II" : "I";
            semesterDto.setDisplayTitle("Level " + semesterDto.getLevelNumber() + " Semester " + roman);
        } else {
            semesterDto.setDisplayTitle(mainHeadingText);
        }
    }

    private void parseCoursesTable(
            Element tableEl,
            ParsedSemesterDto semesterDto,
            Map<String, GradeConfiguration> activeGradeMap,
            String contextLabel
    ) {
        Map<String, Integer> colIdx = resolveColumnIndices(tableEl, semesterDto, contextLabel);

        Elements rows = tableEl.select("tbody tr");
        if (rows.isEmpty()) {
            rows = tableEl.select("tr");
        }
        if (rows.isEmpty()) {
            semesterDto.getPanelErrors().add(contextLabel + ": Course table contains no rows.");
            return;
        }

        int rowNum = 0;
        for (Element row : rows) {
            Elements cells = row.select("td");
            if (cells.isEmpty() && !row.select("th").isEmpty()) {
                continue;
            }
            rowNum++;
            if (cells.size() < 7) {
                semesterDto.getPanelErrors().add(
                        contextLabel + " Row " + rowNum + ": Expected at least 7 columns but found " + cells.size() + "."
                );
                continue;
            }

            ParsedCourseDto courseDto = new ParsedCourseDto();
            String rowPrefix = contextLabel + " Row " + rowNum;

            // Column 0: Serial Number + optional hidden internal record ID (<span class="hidden-copy">).
            parseSerialAndExternalId(cells.get(colIdx.get("serial")), courseDto);

            // Column 1: Course Code
            String courseCode = HtmlSanitizerUtils.cleanPlainText(cells.get(colIdx.get("code")).text());
            courseDto.setCourseCode(courseCode);

            // Column 2: Course Name
            String courseName = HtmlSanitizerUtils.cleanPlainText(cells.get(colIdx.get("name")).text());
            courseDto.setCourseName(courseName);

            // Column 3: Credit
            String rawCredit = HtmlSanitizerUtils.cleanPlainText(cells.get(colIdx.get("credit")).text());
            try {
                courseDto.setCredit(new BigDecimal(rawCredit));
            } catch (NumberFormatException ex) {
                courseDto.getRowErrors().add(rowPrefix + " (" + courseCode + "): Invalid credit value '" + rawCredit + "'.");
            }

            // Column 4: Course Type
            String rawType = HtmlSanitizerUtils.cleanPlainText(cells.get(colIdx.get("type")).text());
            try {
                courseDto.setCourseType(CourseType.fromRaw(rawType));
            } catch (IllegalArgumentException ex) {
                courseDto.getRowErrors().add(rowPrefix + " (" + courseCode + "): " + ex.getMessage());
            }

            // Column 5: Repeat Status
            String rawRepeat = HtmlSanitizerUtils.cleanPlainText(cells.get(colIdx.get("repeat")).text());
            try {
                courseDto.setRepeatStatus(RepeatStatus.fromRaw(rawRepeat));
            } catch (IllegalArgumentException ex) {
                courseDto.getRowErrors().add(rowPrefix + " (" + courseCode + "): " + ex.getMessage());
            }

            // Column 6: LG (Letter Grade) — "-" must become null, never zero.
            String rawLg = HtmlSanitizerUtils.cleanPlainText(cells.get(colIdx.get("lg")).text());
            if (rawLg.isBlank() || "-".equals(rawLg)) {
                courseDto.setLetterGrade(null);
                courseDto.setGradePoint(null);
                courseDto.setPublicationStatus(PublicationStatus.UNPUBLISHED);
            } else {
                String normalizedLg = rawLg.toUpperCase();
                courseDto.setLetterGrade(normalizedLg);
                GradeConfiguration gc = activeGradeMap.get(normalizedLg);
                if (gc != null) {
                    courseDto.setGradePoint(gc.getGradePoint());
                } else {
                    courseDto.getRowErrors().add(
                            rowPrefix + " (" + courseCode + "): Unrecognized letter grade '" + rawLg + "'."
                    );
                }

                if (semesterDto.getPublicationStatus() == PublicationStatus.UNPUBLISHED) {
                    courseDto.getRowErrors().add(
                            rowPrefix + " (" + courseCode + "): Grade '" + rawLg
                                    + "' found inside an Unpublished panel. Please verify in preview."
                    );
                    courseDto.setPublicationStatus(PublicationStatus.UNPUBLISHED);
                } else {
                    courseDto.setPublicationStatus(PublicationStatus.PUBLISHED);
                }
            }

            // Run shared validator on extracted fields (catches invalid course codes, non-positive credits, etc.)
            List<String> validationErrors = courseInputValidator.validateCourseFields(
                    courseDto.getCourseCode(),
                    courseDto.getCourseName(),
                    courseDto.getCredit(),
                    courseDto.getLetterGrade(),
                    courseDto.getPublicationStatus(),
                    activeGradeMap
            );
            for (String err : validationErrors) {
                String fullErr = rowPrefix + ": " + err;
                if (!courseDto.getRowErrors().contains(fullErr)) {
                    courseDto.getRowErrors().add(fullErr);
                }
            }

            semesterDto.getCourses().add(courseDto);
        }
    }

    private Map<String, Integer> resolveColumnIndices(
            Element tableEl,
            ParsedSemesterDto semesterDto,
            String contextLabel
    ) {
        Map<String, Integer> map = new HashMap<>();
        Elements headers = tableEl.select("thead tr th");
        if (headers.isEmpty()) {
            map.put("serial", 0);
            map.put("code", 1);
            map.put("name", 2);
            map.put("credit", 3);
            map.put("type", 4);
            map.put("repeat", 5);
            map.put("lg", 6);
            return map;
        }

        for (int i = 0; i < headers.size(); i++) {
            String header = HtmlSanitizerUtils.cleanPlainText(headers.get(i).text()).toLowerCase();
            switch (header) {
                case "#" -> map.put("serial", i);
                case "course code" -> map.put("code", i);
                case "course name" -> map.put("name", i);
                case "credit" -> map.put("credit", i);
                case "type" -> map.put("type", i);
                case "repeat status" -> map.put("repeat", i);
                case "lg" -> map.put("lg", i);
                default -> {
                    // Ignore unknown extra columns while preserving mapped ones
                }
            }
        }

        List<String> requiredKeys = List.of("serial", "code", "name", "credit", "type", "repeat", "lg");
        for (String key : requiredKeys) {
            if (!map.containsKey(key)) {
                semesterDto.getPanelErrors().add(
                        contextLabel + ": Expected column '" + key + "' not found in table header."
                );
            }
        }
        map.putIfAbsent("serial", 0);
        map.putIfAbsent("code", 1);
        map.putIfAbsent("name", 2);
        map.putIfAbsent("credit", 3);
        map.putIfAbsent("type", 4);
        map.putIfAbsent("repeat", 5);
        map.putIfAbsent("lg", 6);
        return map;
    }

    private void parseSerialAndExternalId(Element firstCell, ParsedCourseDto courseDto) {
        Element clone = firstCell.clone();
        clone.select("style, script").remove();

        Element hiddenEl = clone.selectFirst("span.hidden-copy");
        if (hiddenEl != null) {
            String hiddenText = HtmlSanitizerUtils.cleanPlainText(hiddenEl.text());
            Matcher hiddenMatcher = DIGITS_PATTERN.matcher(hiddenText);
            if (hiddenMatcher.find()) {
                courseDto.setExternalRecordId(hiddenMatcher.group());
            }
            hiddenEl.remove();
        }

        String serialText = HtmlSanitizerUtils.cleanPlainText(clone.text());
        Matcher serialMatcher = DIGITS_PATTERN.matcher(serialText);
        if (serialMatcher.find()) {
            courseDto.setSerialNumber(Integer.parseInt(serialMatcher.group()));
            if (courseDto.getExternalRecordId() == null && serialMatcher.find()) {
                courseDto.setExternalRecordId(serialMatcher.group());
            }
        }
    }

    private Integer parseSemesterNumber(String rawSemester) {
        if (rawSemester == null) {
            return 1;
        }
        String norm = rawSemester.trim().toUpperCase();
        if ("II".equals(norm) || "2".equals(norm) || "2ND".equals(norm) || "SECOND".equals(norm)) {
            return 2;
        }
        return 1;
    }
}
