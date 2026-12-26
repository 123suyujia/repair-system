package edu.repair.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.List;

/** 操作日志文件（OperationLogFilter 写 / AuditLogService 读）—— 路径只此一处。 */
public final class OperationLog {
    private OperationLog() {}

    public static Path file() {
        return Paths.get(System.getProperty("catalina.base", "."), "logs", "repair-operations.log");
    }

    public static void append(String line) {
        try {
            Path f = file();
            if (f.getParent() != null) Files.createDirectories(f.getParent());
            synchronized (OperationLog.class) {
                Files.writeString(f, line + System.lineSeparator(), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
        } catch (IOException ignore) {
            // 记日志失败不能影响业务
        }
    }

    public static List<String> readLines() {
        try {
            if (!Files.isRegularFile(file())) return List.of();
            return Files.readAllLines(file(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return List.of();
        }
    }
}
