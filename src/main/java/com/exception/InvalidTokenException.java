package com.exception;

public class InvalidTokenException extends RuntimeException {
    public InvalidTokenException(String tokenType, String reason) {
        super("Invalid %s token: %s".formatted(tokenType, reason));
    }
}
