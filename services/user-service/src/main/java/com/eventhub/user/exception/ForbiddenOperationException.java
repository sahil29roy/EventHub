package com.eventhub.user.exception;

/**
 * Thrown when an authenticated user attempts an unauthorized or prohibited operation.
 */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
