package com.orderprocessing.exception;

import org.springframework.http.HttpStatus;

public class DomainAccessDeniedException extends ApiException {
    public DomainAccessDeniedException(String message) {
        super(HttpStatus.FORBIDDEN, "ACCESS_DENIED", message);
    }
}
