package edu.sst.volunteershifthub.dto;

import java.util.List;

final class RequestText {
    static final String EMAIL_FORMAT = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";

    private RequestText() {}

    static String trim(String text) {
        return text == null ? null : text.strip();
    }

    static List<String> trimEach(List<String> tags) {
        return tags == null ? null : tags.stream().map(RequestText::trim).toList();
    }
}
