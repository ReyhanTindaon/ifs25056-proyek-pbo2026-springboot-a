package org.delcom.ifs25056springboot.domain.exception;

public class EntityNotFoundException extends DomainException {
    public EntityNotFoundException(Object id, String entity) {
        super(entity + " dengan ID " + id + " tidak ditemukan");
    }
}
