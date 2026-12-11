package org.delcom.ifs25056springboot.domain.exception;

/** Basis semua kesalahan yang aman ditampilkan ke pengguna. */
public class DomainException extends RuntimeException {
    public DomainException(String message) {
        super(message);
    }

    public DomainException(String message, Throwable cause) {
        super(message, cause);
    }
}
