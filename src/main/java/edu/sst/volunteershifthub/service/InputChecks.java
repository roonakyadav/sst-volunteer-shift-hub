package edu.sst.volunteershifthub.service;

import edu.sst.volunteershifthub.exception.InvalidRequestException;
import jakarta.validation.Validator;
import java.util.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

@Component
final class InputChecks {
    private final Validator validator;

    InputChecks(Validator validator) { this.validator = validator; }

    void body(Object request) {
        if (request == null) {
            throw invalid("body", "is required");
        }
        var errors = new LinkedHashMap<String, String>();
        validator.validate(request).forEach(v -> errors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));
        if (!errors.isEmpty()) {
            throw new InvalidRequestException(errors);
        }
    }

    static Set<String> tags(List<String> values) {
        Set<String> normalized = new LinkedHashSet<>();
        for (String value : values) {
            normalized.add(value.toLowerCase(Locale.ROOT));
        }
        return normalized;
    }

    static Long id(Long value, String field) {
        if (value == null || value <= 0) {
            throw invalid(field, "must be positive");
        }
        return value;
    }

    static String tag(String value) {
        if (value == null || value.isBlank() || value.strip().length() > 40) {
            throw invalid("tag", "must contain 1 to 40 characters after trimming");
        }
        return value.strip();
    }

    static PageRequest page(int page, int size) {
        if (page < 0) {
            throw invalid("page", "must be zero or greater");
        }
        if (size < 1 || size > 100) {
            throw invalid("size", "must be between 1 and 100");
        }
        return PageRequest.of(page, size, Sort.by("id"));
    }

    private static InvalidRequestException invalid(String field, String message) {
        return new InvalidRequestException(Map.of(field, message));
    }
}
