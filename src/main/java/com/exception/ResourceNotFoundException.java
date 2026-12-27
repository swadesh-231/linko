package com.exception;

public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String resource, String identifier) {
        super("%s not found: %s".formatted(resource, identifier));
    }
}
