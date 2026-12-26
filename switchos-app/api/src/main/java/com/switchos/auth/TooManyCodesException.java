package com.switchos.auth;

public class TooManyCodesException extends RuntimeException {

    public TooManyCodesException() {
        super("Too many codes requested; try again in a few minutes");
    }
}
