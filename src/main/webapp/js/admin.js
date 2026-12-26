(function () {
    'use strict';

    var page = 1;
    var size = 10;
    var totalPages = 1;

    var STATUS_TEXT = {
        PENDING: '待派单', ASSIGNED: '已派单', IN_PROGRESS: '处理中',
        COMPLETED: '待验收', CLOSED: '已关闭', CANCELLED: '已取消'
    };
    var PRIORITY_TEXT = { LOW: '低', NORMAL: '普通', HIGH: '高', URGENT: '紧急' };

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

    function makeRow(t) {
        var tr = document.createElement('tr');

        var tdNo = document.createElement('td');
        tdNo.appendChild(el('span', 'ticket-no', t.ticketNo));
        tr.appendChild(tdNo);

        var tdTitle = document.createElement('td');
        var a = el('a', null, t.title);
        a.href = 'ticket.html?id=' + encodeURIComponent(t.id);
        tdTitle.appendChild(a);
        tr.appendChild(tdTitle);

        tr.appendChild(el('td', null, t.categoryName || '—'));
        tr.appendChild(el('td', null, t.location || '—'));

        var tdPri = document.createElement('td');
        tdPri.appendChild(el('span', 'priority-' + t.priority, PRIORITY_TEXT[t.priority] || t.priority));
        tr.appendChild(tdPri);

        var tdStatus = document.createElement('td');
        tdStatus.appendChild(el('span', 'badge-status status-' + t.status, STATUS_TEXT[t.status] || t.status));
        if (t.overdue) tdStatus.appendChild(el('span', 'badge-status badge-overdue', '已超时'));
        tr.appendChild(tdStatus);

        tr.appendChild(el('td', null, t.assigneeName || '—'));
        tr.appendChild(el('td', null, t.createdAt || '—'));
        return tr;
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
            (data.items || []).forEach(function (t) { tbody.appendChild(makeRow(t)); });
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
        try { await initHeader(); } catch (err) { return; }

        byId('searchButton').addEventListener('click', function () { page = 1; loadList(); });
        byId('keywordInput').addEventListener('keydown', function (ev) {
            if (ev.key === 'Enter') { page = 1; loadList(); }
        });
        byId('statusFilter').addEventListener('change', function () { page = 1; loadList(); });
        byId('overdueFilter').addEventListener('change', function () { page = 1; loadList(); });
        byId('prevButton').addEventListener('click', function () { if (page > 1) { page--; loadList(); } });
        byId('nextButton').addEventListener('click', function () { if (page < totalPages) { page++; loadList(); } });

        await Promise.all([loadStats(), loadList()]);
    })();
})();
