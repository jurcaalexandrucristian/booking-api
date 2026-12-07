package com.booking.api.handler;

public class NotFoundException extends RuntimeException {
    public NotFoundException(String message) {
        super(message);
    }
    
    public static NotFoundException of(String resource, Object id) {
        return new NotFoundException(resource + " " + id + " not found.");
    }
}
