package edu.sst.volunteershifthub.exception;

public class DuplicateOrganizerProfileEmailException extends RuntimeException {
    public DuplicateOrganizerProfileEmailException() {
        super("Contact email already exists");
    }
}
