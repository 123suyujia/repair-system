package edu.repair.dto;

import edu.repair.exception.ApiException;
import edu.repair.state.TicketAction;

import java.util.Locale;

/**
 * 一个状态流转请求的入参。格式校验在这里（400），
 * 业务校验（是否必须写说明、评分范围等）在 TicketService。
 */
public record TransitionRequest(TicketAction action, String note, Long assigneeId,
                                Integer rating, String ratingComment) {

    public static TransitionRequest parse(String action, String note, String assigneeId,
                                          String rating, String ratingComment) {
        if (action == null || action.isBlank()) {
            throw ApiException.badRequest("action 不能为空");
        }
        TicketAction a;
        try {
            a = TicketAction.valueOf(action.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("action 取值非法");
        }
        if (a == TicketAction.SUBMIT) {
            throw ApiException.badRequest("SUBMIT 只能通过创建工单完成");
        }

        Long aid = null;
        if (assigneeId != null && !assigneeId.isBlank()) {
            try {
                aid = Long.parseLong(assigneeId.trim());
                if (aid <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                throw ApiException.badRequest("assigneeId 必须是正整数");
            }
        }

        Integer r = null;
        if (rating != null && !rating.isBlank()) {
            try {
                r = Integer.parseInt(rating.trim());
            } catch (NumberFormatException e) {
                throw ApiException.badRequest("rating 必须是整数");
            }
        }

        return new TransitionRequest(a, note == null ? null : note.trim(), aid, r,
                ratingComment == null ? null : ratingComment.trim());
    }
}
