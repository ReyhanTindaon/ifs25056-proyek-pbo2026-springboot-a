package org.delcom.ifs25056springboot.domain.exception;

/** Input tidak memenuhi aturan bisnis. */
public class ValidationException extends DomainException {
    public ValidationException(String message) {
        super(message);
    }
}
