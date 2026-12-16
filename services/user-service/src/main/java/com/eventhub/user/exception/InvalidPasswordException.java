package com.eventhub.user.exception;

/**
 * Thrown when password verification or confirmation validation fails.
 */
public class InvalidPasswordException extends RuntimeException {

    public InvalidPasswordException(String message) {
        super(message);
    }
}
