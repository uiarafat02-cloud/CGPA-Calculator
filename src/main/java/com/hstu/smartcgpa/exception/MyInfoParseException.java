package com.hstu.smartcgpa.exception;

import java.util.Collections;
import java.util.List;

public class MyInfoParseException extends RuntimeException {

    private final List<String> parseErrors;

    public MyInfoParseException(String message) {
        super(message);
        this.parseErrors = Collections.emptyList();
    }

    public MyInfoParseException(String message, List<String> parseErrors) {
        super(message);
        this.parseErrors = parseErrors == null ? Collections.emptyList() : List.copyOf(parseErrors);
    }

    public List<String> getParseErrors() {
        return parseErrors;
    }
}
