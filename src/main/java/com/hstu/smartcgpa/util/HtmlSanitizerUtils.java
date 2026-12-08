package com.hstu.smartcgpa.util;

import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;

public final class HtmlSanitizerUtils {

    private HtmlSanitizerUtils() {
    }

    /**
     * Strips all HTML tags and scripts from untrusted extracted text so uploaded
     * MyInfo HTML can never execute active content.
     */
    public static String cleanPlainText(String untrustedInput) {
        if (untrustedInput == null) {
            return "";
        }
        String stripped = Jsoup.clean(untrustedInput, Safelist.none());
        return stripped.replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
    }
}
