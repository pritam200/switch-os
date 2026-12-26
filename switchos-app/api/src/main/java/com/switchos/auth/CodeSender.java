package com.switchos.auth;

public interface CodeSender {

    void send(String email, String code);
}
