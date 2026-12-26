(function () {
    'use strict';

    var page = 1;
    var size = 10;
    var totalPages = 1;


    function byId(id) { return document.getElementById(id); }

    function fillStats(ov) {
        byId('kpiTotal').textContent = ov.total;
        byId('kpiPending').textContent = ov.byStatus.PENDING || 0;
        byId('kpiActive').textContent = (ov.byStatus.ASSIGNED || 0) + (ov.byStatus.IN_PROGRESS || 0);
        byId('kpiOverdue').textContent = ov.overdue;
        if (ov.overdue > 0) byId('kpiOverdueCard').classList.add('alert');
        byId('kpiMttr').textContent = ov.mttrHours === null ? '—' : ov.mttrHours + ' h';
        byId('kpiSla').textContent = ov.slaMetRate === null ? '—' : (ov.slaMetRate * 100).toFixed(1) + '%';
        byId('kpiSlaSub').textContent = ov.slaEvaluated ? (ov.slaMet + ' / ' + ov.slaEvaluated + ' 单按时') : '暂无已完工单';
        byId('kpiSatisfaction').textContent = ov.satisfactionAvg === null ? '—' : ov.satisfactionAvg + ' / 5';
        byId('kpiSatSub').textContent = ov.satisfactionCount + ' 条评价';
        renderCategories(ov.byCategory || []);
        renderHotspots(ov.highFrequency || []);
        renderTopLocations(ov.topLocations || []);
        renderMonthlyTrend(ov.monthlyTrend || []);
    }

    function renderTopLocations(list) {
        var box = byId('topLocations');
        box.textContent = '';
        if (!list.length) { box.textContent = '暂无数据'; return; }
        var max = 0;
        list.forEach(function (x) { if (x.count > max) max = x.count; });
        list.forEach(function (x) {
            var row = el('div', 'bar-row');
            row.appendChild(el('span', 'bar-name', x.location || '—'));
            var track = el('div', 'bar-track');
            var fill = el('div', 'bar-fill');
            fill.style.width = (max ? Math.round(x.count * 100 / max) : 0) + '%';
            track.appendChild(fill);
            row.appendChild(track);
            row.appendChild(el('span', 'bar-count', String(x.count)));
            box.appendChild(row);
        });
    }

    function renderMonthlyTrend(list) {
        var box = byId('monthlyTrend');
        box.textContent = '';
        if (!list.length) { box.textContent = '暂无数据'; return; }
        var max = 0;
        list.forEach(function (x) { if (x.count > max) max = x.count; });
        list.forEach(function (x) {
            var row = el('div', 'bar-row');
            row.appendChild(el('span', 'bar-name', x.month));
            var track = el('div', 'bar-track');
            var fill = el('div', 'bar-fill');
            fill.style.width = (max ? Math.round(x.count * 100 / max) : 0) + '%';
            track.appendChild(fill);
            row.appendChild(track);
            row.appendChild(el('span', 'bar-count', String(x.count)));
            box.appendChild(row);
        });
    }

    async function loadMaintSummary() {
        try {
            var s = await api.get('maintenance-plans/summary');
            byId('maintSummary').textContent = '已逾期 ' + s.overdue + ' 项 · 7 天内到期 ' + s.dueSoon + ' 项 · 共 ' + s.total + ' 项';
        } catch (err) {
            byId('maintSummary').textContent = err.message || '加载失败';
        }
    }

    function renderCategories(cats) {
        var box = byId('categoryBars');
        box.textContent = '';
        if (!cats.length) { box.textContent = '暂无数据'; return; }
        var max = 0;
        cats.forEach(function (c) { if (c.count > max) max = c.count; });
        cats.forEach(function (c) {
            var row = el('div', 'bar-row');
            row.appendChild(el('span', 'bar-name', c.name || ('分类 ' + c.categoryId)));
            var track = el('div', 'bar-track');
            var fill = el('div', 'bar-fill');
            fill.style.width = (max ? Math.round(c.count * 100 / max) : 0) + '%';
            track.appendChild(fill);
            row.appendChild(track);
            row.appendChild(el('span', 'bar-count', String(c.count)));
            box.appendChild(row);
        });
    }

    function renderHotspots(hots) {
        var box = byId('hotspots');
        box.textContent = '';
        if (!hots.length) {
            box.textContent = '暂无高频故障（7 天内同地点同分类 ≥3 单会提示）';
            return;
        }
        var ul = el('ul', 'hot-list');
        hots.forEach(function (h) {
            var li = document.createElement('li');
            li.appendChild(el('span', null, h.location + ' · ' + (h.categoryName || '') + ' · ' + h.count + ' 单'));
            if (h.latestTicketId) {
                li.appendChild(document.createTextNode(' '));
                var a = el('a', null, '查看最近一张');
                a.href = 'ticket.html?id=' + h.latestTicketId;
                li.appendChild(a);
            }
            ul.appendChild(li);
        });
        box.appendChild(ul);
    }

    async function loadList() {
        var message = byId('listMessage');
        message.hidden = false;
        message.textContent = '加载中…';

        var q = 'tickets?page=' + page + '&size=' + size;
        var status = byId('statusFilter').value;
        var keyword = byId('keywordInput').value.trim();
        if (status) q += '&status=' + encodeURIComponent(status);
        if (keyword) q += '&keyword=' + encodeURIComponent(keyword);
        if (byId('overdueFilter').checked) q += '&overdue=true';

        try {
            var data = await api.get(q);
            totalPages = Math.max(1, data.totalPages || 1);
            var tbody = byId('ticketBody');
            tbody.textContent = '';
            (data.items || []).forEach(function (t) { tbody.appendChild(ticketRow(t, t.assigneeName)); });
            byId('ticketTable').hidden = !(data.items || []).length;
            byId('listEmpty').hidden = (data.items || []).length > 0;
            byId('pageInfo').textContent = '第 ' + (data.page || page) + ' / ' + totalPages + ' 页 · 共 ' + (data.total || 0) + ' 条';
            byId('prevButton').disabled = page <= 1;
            byId('nextButton').disabled = page >= totalPages;
            message.hidden = true;
        } catch (err) {
            message.hidden = false;
            message.textContent = err.message || '加载失败';
        }
    }

    async function loadStats() {
        try {
            var ov = await api.get('stats/overview');
            fillStats(ov);
        } catch (err) {
            byId('categoryBars').textContent = err.message || '统计加载失败';
        }
    }

    (async function init() {
        var me;
        try { me = await initHeader(); } catch (err) { return; }

        if (me.role === 'DORM_MANAGER') {
            byId('pageTitle').textContent = '楼栋看板 · ' + (me.building || '');
            byId('pageSub').textContent = '本楼栋报修 · 数据总览';
            byId('listTitle').textContent = '本楼栋工单';
            byId('exportLink').hidden = true;   // CSV 导出仅 ADMIN
            byId('auditLink').hidden = true;    // 操作日志仅 ADMIN
            byId('maintenanceCard').hidden = true;  // 保养计划仅 ADMIN
        }

        byId('searchButton').addEventListener('click', function () { page = 1; loadList(); });
        byId('exportLink').addEventListener('click', function (ev) {
            ev.preventDefault();
            var q = [];
            var status = byId('statusFilter').value;
            var keyword = byId('keywordInput').value.trim();
            if (status) q.push('status=' + encodeURIComponent(status));
            if (keyword) q.push('keyword=' + encodeURIComponent(keyword));
            if (byId('overdueFilter').checked) q.push('overdue=true');
            window.location.href = 'api/tickets/export' + (q.length ? '?' + q.join('&') : '');
        });
        byId('keywordInput').addEventListener('keydown', function (ev) {
            if (ev.key === 'Enter') { page = 1; loadList(); }
        });
        byId('statusFilter').addEventListener('change', function () { page = 1; loadList(); });
        byId('overdueFilter').addEventListener('change', function () { page = 1; loadList(); });
        byId('prevButton').addEventListener('click', function () { if (page > 1) { page--; loadList(); } });
        byId('nextButton').addEventListener('click', function () { if (page < totalPages) { page++; loadList(); } });

        var jobs = [loadStats(), loadList()];
        if (me.role === 'ADMIN') jobs.push(loadMaintSummary());
        await Promise.all(jobs);
    })();
})();
