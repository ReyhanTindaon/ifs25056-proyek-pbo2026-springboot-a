package org.delcom.ifs25056springboot;

import org.delcom.ifs25056springboot.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertSame;

class DomainExceptionTests {
    @Test
    void retainsCause() {
        Throwable cause = new IllegalArgumentException("invalid");
        DomainException exception = new DomainException("operation failed", cause);
        assertSame(cause, exception.getCause());
    }
}
