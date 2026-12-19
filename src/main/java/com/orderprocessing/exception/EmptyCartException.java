package com.orderprocessing.exception;

import org.springframework.http.HttpStatus;

public class EmptyCartException extends ApiException {
    public EmptyCartException(String message) {
        super(HttpStatus.BAD_REQUEST, "EMPTY_CART", message);
    }
}
