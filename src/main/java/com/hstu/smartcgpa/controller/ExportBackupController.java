package com.hstu.smartcgpa.controller;

import com.hstu.smartcgpa.exception.InvalidFileUploadException;
import com.hstu.smartcgpa.exception.MyInfoParseException;
import com.hstu.smartcgpa.model.StudentProfile;
import com.hstu.smartcgpa.service.ExportBackupService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.charset.StandardCharsets;

@Controller
@RequestMapping("/export")
public class ExportBackupController {

    private final ExportBackupService exportBackupService;

    public ExportBackupController(ExportBackupService exportBackupService) {
        this.exportBackupService = exportBackupService;
    }

    @GetMapping("/csv")
    public ResponseEntity<byte[]> downloadCsv() {
        byte[] csv = exportBackupService.exportCsvForActiveProfile();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("hstu-smart-cgpa-results.csv", StandardCharsets.UTF_8)
                        .build().toString())
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv);
    }

    @GetMapping("/pdf")
    public ResponseEntity<byte[]> downloadPdf() {
        byte[] pdf = exportBackupService.exportPdfForActiveProfile();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("hstu-smart-cgpa-summary.pdf", StandardCharsets.UTF_8)
                        .build().toString())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/json")
    public ResponseEntity<byte[]> downloadJsonBackup() {
        byte[] json = exportBackupService.exportJsonBackupForActiveProfile();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("hstu-smart-cgpa-backup.json", StandardCharsets.UTF_8)
                        .build().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(json);
    }

    @PostMapping("/import-json")
    public String importJsonBackup(
            @RequestParam("backupFile") MultipartFile backupFile,
            @RequestParam(value = "createAsNewProfile", defaultValue = "false") boolean createAsNewProfile,
            RedirectAttributes redirectAttributes
    ) {
        try {
            StudentProfile imported = exportBackupService.importJsonBackup(backupFile, createAsNewProfile);
            redirectAttributes.addFlashAttribute("settingsSuccess",
                    "JSON backup restored cleanly for profile: " + imported.getFullName() + ".");
        } catch (InvalidFileUploadException | MyInfoParseException ex) {
            redirectAttributes.addFlashAttribute("settingsError", ex.getMessage());
        }
        return "redirect:/settings#backupSection";
    }
}
