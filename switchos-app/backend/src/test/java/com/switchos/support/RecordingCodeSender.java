package com.switchos.support;

import com.switchos.auth.CodeSender;
import java.util.HashMap;
import java.util.Map;

public final class RecordingCodeSender implements CodeSender {

    private final Map<String, String> lastCode = new HashMap<>();

    @Override
    public synchronized void send(String email, String code) {
        lastCode.put(email, code);
    }

    public synchronized String lastCodeFor(String email) {
        return lastCode.get(email);
    }
}
