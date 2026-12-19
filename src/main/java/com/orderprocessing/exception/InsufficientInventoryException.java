package com.orderprocessing.exception;

import org.springframework.http.HttpStatus;

public class InsufficientInventoryException extends ApiException {
    public InsufficientInventoryException(String message) {
        super(HttpStatus.BAD_REQUEST, "INSUFFICIENT_INVENTORY", message);
    }
}
