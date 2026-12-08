package com.hstu.smartcgpa.exception;

import com.hstu.smartcgpa.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.util.List;

@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public Object handleNotFound(ResourceNotFoundException ex, HttpServletRequest request, Model model) {
        if (isApiRequest(request)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(ApiErrorResponse.of(404, "Not Found", ex.getMessage(), List.of()));
        }
        model.addAttribute("errorTitle", "Resource Not Found");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error";
    }

    @ExceptionHandler({InvalidFileUploadException.class, DuplicateImportException.class})
    public Object handleUploadConflict(RuntimeException ex, HttpServletRequest request, Model model) {
        HttpStatus status = ex instanceof DuplicateImportException ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
        if (isApiRequest(request)) {
            return ResponseEntity.status(status)
                    .body(ApiErrorResponse.of(status.value(), status.getReasonPhrase(), ex.getMessage(), List.of()));
        }
        model.addAttribute("errorTitle", status == HttpStatus.CONFLICT ? "Duplicate Import" : "Invalid Upload");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error";
    }

    @ExceptionHandler(MyInfoParseException.class)
    public Object handleParseException(MyInfoParseException ex, HttpServletRequest request, Model model) {
        if (isApiRequest(request)) {
            return ResponseEntity.badRequest()
                    .body(ApiErrorResponse.of(400, "Parse Error", ex.getMessage(), ex.getParseErrors()));
        }
        model.addAttribute("errorTitle", "Result Parsing Failed");
        model.addAttribute("errorMessage", ex.getMessage());
        model.addAttribute("errorDetails", ex.getParseErrors());
        return "error";
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public Object handleMaxSize(MaxUploadSizeExceededException ex, HttpServletRequest request, Model model) {
        String msg = "Uploaded file exceeds the 10 MB maximum allowed size.";
        if (isApiRequest(request)) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                    .body(ApiErrorResponse.of(413, "Payload Too Large", msg, List.of()));
        }
        model.addAttribute("errorTitle", "File Too Large");
        model.addAttribute("errorMessage", msg);
        return "error";
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Object handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request, Model model) {
        List<String> details = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .toList();
        if (isApiRequest(request)) {
            return ResponseEntity.badRequest()
                    .body(ApiErrorResponse.of(400, "Validation Failed", "Please check the submitted fields.", details));
        }
        model.addAttribute("errorTitle", "Validation Error");
        model.addAttribute("errorMessage", "Please check the submitted fields.");
        model.addAttribute("errorDetails", details);
        return "error";
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public Object handleBadArgument(IllegalArgumentException ex, HttpServletRequest request, Model model) {
        if (isApiRequest(request)) {
            return ResponseEntity.badRequest()
                    .body(ApiErrorResponse.of(400, "Bad Request", ex.getMessage(), List.of()));
        }
        model.addAttribute("errorTitle", "Invalid Input");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error";
    }

    private boolean isApiRequest(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String accept = request.getHeader("Accept");
        return (uri != null && uri.startsWith("/api/"))
                || (accept != null && accept.contains("application/json"));
    }
}
