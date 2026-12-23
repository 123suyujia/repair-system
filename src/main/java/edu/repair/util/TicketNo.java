package edu.repair.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** 报修单号工具：R + 日期 + 4 位序号，例如 R20261223-0001。 */
public final class TicketNo {
    private TicketNo() {}

    public static String todayPrefix() {
        return "R" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
    }

    public static String format(LocalDate date, int seq) {
        return "R" + date.format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + String.format("%04d", seq);
    }
}
