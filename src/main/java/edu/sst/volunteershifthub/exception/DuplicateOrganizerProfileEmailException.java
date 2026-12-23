package edu.sst.volunteershifthub.exception;

public class DuplicateOrganizerProfileEmailException extends RuntimeException {

    public DuplicateOrganizerProfileEmailException(String message) {
        super(message);
    }

    public DuplicateOrganizerProfileEmailException(String message, Throwable cause) {
        super(message, cause);
    }
}
