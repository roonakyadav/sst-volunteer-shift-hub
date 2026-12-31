package edu.sst.volunteershifthub.exception;

import java.util.Map;

public class InvalidRequestException extends RuntimeException {
    private final Map<String, String> errors;

    public InvalidRequestException(Map<String, String> errors) {
        super("Invalid request");
        this.errors = Map.copyOf(errors);
    }

    public Map<String, String> getErrors() { return errors; }
}
