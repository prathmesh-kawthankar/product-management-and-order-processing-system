package com.orderprocessing.exception;

import org.springframework.http.HttpStatus;

public class ProductUnavailableException extends ApiException {
    public ProductUnavailableException(String message) {
        super(HttpStatus.BAD_REQUEST, "PRODUCT_UNAVAILABLE", message);
    }
}
