package edu.sst.volunteershifthub.service;


import java.util.*;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class InputChecks {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private InputChecks() {}

    static String text(String value, String field, int max) {
        if (value == null || value.isBlank() || value.strip().length() > max) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " must be nonblank and at most " + max + " characters");
        }
        return value.strip();
    }

    static String email(String value) {
        String normalized = text(value, "email", 254).toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(normalized).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid email");
        }
        return normalized;
    }

    static Set<String> tags(Set<String> values) {
        if (values == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tag collection is required");
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String value : values) {
            normalized.add(text(value, "tag", 100).toLowerCase(Locale.ROOT));
        }
        return normalized;
    }

    static Long id(Long value) {
        if (value == null || value <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "ID must be positive");
        }
        return value;
    }

    static ResponseStatusException missing(String resource) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, resource + " not found");
    }
}
