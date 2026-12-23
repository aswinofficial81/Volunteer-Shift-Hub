package edu.sst.volunteershifthub.exception;

public class VolunteerShiftNotFoundException extends RuntimeException {

    public VolunteerShiftNotFoundException(String message) {
        super(message);
    }

    public VolunteerShiftNotFoundException(Long id) {
        super("Volunteer shift not found with id: " + id);
    }
}
