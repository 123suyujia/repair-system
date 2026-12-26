package edu.repair.model;

import java.time.LocalDateTime;

/** attachment 表的一行（内部用，含 storedName 不对外暴露）。 */
public record Attachment(long id, long ticketId, String kind, String originalName, String storedName,
                         String contentType, long sizeBytes, long uploaderId, LocalDateTime createdAt) {
}
