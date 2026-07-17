package com.charlesschwab.gateway;

public class AccountServiceRejectedException extends RuntimeException {
    public AccountServiceRejectedException(String message, Throwable cause) {
        super(message, cause);
    }
}
