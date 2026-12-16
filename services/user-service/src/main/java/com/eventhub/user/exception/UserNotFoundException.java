package com.eventhub.user.exception;

/**
 * Thrown when a requested user account cannot be found.
 */
public class UserNotFoundException extends RuntimeException {

    public UserNotFoundException(String message) {
        super(message);
    }
}
