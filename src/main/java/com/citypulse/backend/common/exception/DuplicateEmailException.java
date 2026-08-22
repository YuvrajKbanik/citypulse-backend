package com.citypulse.backend.common.exception;

public class DuplicateEmailException extends RuntimeException {
    public DuplicateEmailException(String email) {
        super("An account already exists with email: " + email);
    }
}
