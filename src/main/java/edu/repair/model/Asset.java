package edu.repair.model;

import java.time.LocalDateTime;

/** 设备 / 资产台账（asset 表一行）。 */
public record Asset(long id, String code, String name, int categoryId, String building, String location,
                    String status, String note, LocalDateTime createdAt) {
}
