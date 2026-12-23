package edu.sst.volunteershifthub.exception;

public class OrganizerProfileNotFoundException extends RuntimeException {

    public OrganizerProfileNotFoundException(String message) {
        super(message);
    }

    public OrganizerProfileNotFoundException(Long id) {
        super("Organizer profile not found with id: " + id);
    }
}
