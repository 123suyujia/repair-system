package edu.repair.service;

import edu.repair.dao.AttachmentDao;
import edu.repair.dao.TicketDao;
import edu.repair.dto.AttachmentView;
import edu.repair.dto.SessionUser;
import edu.repair.dto.TicketView;
import edu.repair.exception.ApiException;
import edu.repair.model.Attachment;
import edu.repair.model.Role;
import edu.repair.state.TicketStatus;
import edu.repair.util.Db;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.UUID;

/**
 * 工单照片（BEFORE 报修照片 / AFTER 完工照片）。
 * 上传规则：BEFORE 只能报修人在工单结束前传；AFTER 只能被派维修工在 IN_PROGRESS/COMPLETED 时传；
 * 同类最多 5 张，单张 <=5MB，只收 jpg/png/webp/gif；落盘文件名用 UUID（不信任原始文件名）。
 */
public final class AttachmentService {
    private AttachmentService() {}

    public static final long MAX_BYTES = 5L * 1024 * 1024;
    public static final int MAX_PER_KIND = 5;

    private static String extensionFor(String contentType) {
        return switch (contentType) {
            case "image/jpeg", "image/jpg" -> "jpg";
            case "image/png" -> "png";
            case "image/webp" -> "webp";
            case "image/gif" -> "gif";
            default -> null;
        };
    }

    /** 上传目录：REPAIR_UPLOAD_DIR 环境变量 > $CATALINA_BASE/repair-uploads > ~/.repair-system-uploads */
    public static Path storageDir() {
        String env = System.getenv("REPAIR_UPLOAD_DIR");
        if (env != null && !env.isBlank()) return Paths.get(env.trim());
        String base = System.getProperty("catalina.base");
        if (base != null && !base.isBlank()) return Paths.get(base, "repair-uploads");
        return Paths.get(System.getProperty("user.home"), ".repair-system-uploads");
    }

    public static AttachmentView upload(SessionUser user, long ticketId, String kindParam,
                                        String originalName, String contentType, long size, byte[] bytes,
                                        String noteParam) {
        String kind = kindParam == null ? "" : kindParam.trim().toUpperCase(Locale.ROOT);
        if (!"BEFORE".equals(kind) && !"AFTER".equals(kind)) {
            throw ApiException.badRequest("kind 必须是 BEFORE 或 AFTER");
        }
        if (bytes == null || bytes.length == 0) throw ApiException.badRequest("图片为空");
        if (size > MAX_BYTES || bytes.length > MAX_BYTES) throw ApiException.badRequest("图片不能超过 5MB");
        if (size != bytes.length) throw ApiException.badRequest("图片大小不一致，请重试");

        String ct = contentType == null ? "" : contentType.trim().toLowerCase(Locale.ROOT);
        String ext = extensionFor(ct);
        if (ext == null) throw ApiException.badRequest("只支持 jpg / png / webp / gif 图片");

        String cleanName = cleanOriginalName(originalName);
        String note = noteParam == null ? null : noteParam.trim();
        if (note != null && note.isEmpty()) note = null;
        if (note != null && note.length() > 255) throw ApiException.badRequest("图片说明最多 255 字");
        final String finalNote = note;
        final String finalKind = kind;

        return Db.inTransaction(c -> {
            TicketView t = TicketDao.findById(c, ticketId);
            if (t == null) throw ApiException.notFound("工单不存在");

            if ("BEFORE".equals(finalKind)) {
                if (user.role() != Role.STUDENT || t.reporterId() != user.id()) {
                    throw ApiException.forbidden("只有报修人可以上传报修照片");
                }
                TicketStatus st = TicketStatus.valueOf(t.status());
                if (st == TicketStatus.CLOSED || st == TicketStatus.CANCELLED) {
                    throw ApiException.badRequest("工单已结束，不能再上传报修照片");
                }
            } else {
                if (user.role() != Role.TECHNICIAN || t.assigneeId() == null || t.assigneeId() != user.id()) {
                    throw ApiException.forbidden("只有被派维修工可以上传完工照片");
                }
                TicketStatus st = TicketStatus.valueOf(t.status());
                if (st != TicketStatus.IN_PROGRESS && st != TicketStatus.COMPLETED) {
                    throw ApiException.badRequest("当前状态不能上传完工照片");
                }
            }

            if (AttachmentDao.countByTicketKind(c, ticketId, finalKind) >= MAX_PER_KIND) {
                throw ApiException.badRequest("同一类照片最多 " + MAX_PER_KIND + " 张");
            }

            String storedName = UUID.randomUUID().toString().replace("-", "") + "." + ext;
            Path dir = storageDir();
            try {
                Files.createDirectories(dir);
                Files.write(dir.resolve(storedName), bytes);
            } catch (IOException e) {
                throw new IllegalStateException("保存照片失败", e);
            }

            long id = AttachmentDao.insert(c, ticketId, finalKind, cleanName, storedName,
                    "image/jpeg".equals(ct) ? "image/jpeg" : ct, bytes.length, user.id(), finalNote);

            for (AttachmentView v : AttachmentDao.findByTicket(c, ticketId)) {
                if (v.id() == id) return v;
            }
            throw new IllegalStateException("照片已保存但读取失败");
        });
    }

    /** 下载前鉴权：先看附件，再看所属工单能不能看（与详情同一个 checkCanView）。 */
    public static Download load(SessionUser user, long attachmentId) {
        return Db.inConnection(c -> {
            Attachment a = AttachmentDao.findById(c, attachmentId);
            if (a == null) throw ApiException.notFound("附件不存在");
            TicketView t = TicketDao.findById(c, a.ticketId());
            if (t == null) throw ApiException.notFound("工单不存在");
            TicketService.checkCanView(user, t);

            Path dir = storageDir().toAbsolutePath().normalize();
            Path file = dir.resolve(a.storedName()).normalize();
            if (!file.startsWith(dir)) throw ApiException.notFound("附件不存在");
            if (!Files.isRegularFile(file)) throw ApiException.notFound("附件文件不存在");
            try {
                return new Download(a, Files.readAllBytes(file));
            } catch (IOException e) {
                throw new IllegalStateException("读取照片失败", e);
            }
        });
    }

    /** 下载结果：元数据 + 字节。 */
    public record Download(Attachment attachment, byte[] bytes) {}

    private static String cleanOriginalName(String name) {
        if (name == null) return "photo";
        String n = name.replace('\\', '/');
        int slash = n.lastIndexOf('/');
        if (slash >= 0) n = n.substring(slash + 1);
        n = n.trim();
        if (n.isEmpty()) return "photo";
        if (n.length() > 200) n = n.substring(n.length() - 200);
        return n;
    }
}
