package edu.repair.service;

import edu.repair.dao.StatsDao;
import edu.repair.dao.TicketDao;
import edu.repair.dto.SessionUser;
import edu.repair.dto.StatsOverview;
import edu.repair.util.Db;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 看板统计（按角色自动限定范围）。 */
public final class StatsService {
    private StatsService() {}

    public static StatsOverview overview(SessionUser user) {
        TicketDao.Scope scope = switch (user.role()) {
            case STUDENT -> TicketDao.Scope.REPORTER;
            case TECHNICIAN -> TicketDao.Scope.ASSIGNEE;
            case DORM_MANAGER -> TicketDao.Scope.BUILDING;
            case ADMIN -> TicketDao.Scope.ALL;
        };

        return Db.inConnection(c -> {
            StatsDao.Aggregate a = StatsDao.aggregate(c, scope, user.id(), user.building());
            List<StatsOverview.CategoryCount> cats = StatsDao.byCategory(c, scope, user.id(), user.building());
            List<StatsOverview.Hotspot> hots = StatsDao.highFrequency(c, scope, user.id(), user.building());
            List<StatsOverview.LocationCount> tops = StatsDao.topLocations(c, scope, user.id(), user.building());
            List<StatsOverview.MonthCount> trend = StatsDao.monthlyTrend(c, scope, user.id(), user.building());

            Map<String, Long> byStatus = new LinkedHashMap<>();
            byStatus.put("PENDING", a.pending());
            byStatus.put("ASSIGNED", a.assigned());
            byStatus.put("IN_PROGRESS", a.inProgress());
            byStatus.put("COMPLETED", a.completed());
            byStatus.put("CLOSED", a.closed());
            byStatus.put("CANCELLED", a.cancelled());

            Double slaRate = a.slaEvaluated() == 0 ? null
                    : round4((double) a.slaMet() / (double) a.slaEvaluated());

            return new StatsOverview(user.role().name(), a.total(), byStatus, a.overdue(),
                    round2(a.mttrHours()), a.slaEvaluated(), a.slaMet(), slaRate,
                    round2(a.satisfactionAvg()), a.satisfactionCount(), cats, hots, tops, trend);
        });
    }

    private static Double round2(Double v) {
        return v == null ? null : Math.round(v * 100.0) / 100.0;
    }

    private static Double round4(Double v) {
        return v == null ? null : Math.round(v * 10000.0) / 10000.0;
    }
}
