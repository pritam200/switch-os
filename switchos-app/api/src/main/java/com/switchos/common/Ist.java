package com.switchos.common;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

public final class Ist {

    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private Ist() {
    }

    public static LocalDate today(Clock clock) {
        return LocalDate.now(clock.withZone(ZONE));
    }
}
