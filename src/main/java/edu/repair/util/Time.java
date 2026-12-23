package edu.repair.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** 统一的时间格式：ISO-8601（java.time）。 */
public final class Time {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Time() {}

    public static String nowText() {
        return LocalDateTime.now().format(FMT);
    }

    public static String text(LocalDateTime t) {
        return t == null ? null : t.format(FMT);
    }
}
