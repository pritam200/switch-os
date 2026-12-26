package com.switchos.worker;

public interface EmailSender {

    void send(String to, String subject, String text);
}
