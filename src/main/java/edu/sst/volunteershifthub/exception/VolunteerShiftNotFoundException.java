package edu.sst.volunteershifthub.exception;

public class VolunteerShiftNotFoundException extends RuntimeException {
    public VolunteerShiftNotFoundException(Long id) {
        super("Volunteer shift " + id + " not found");
    }
}
