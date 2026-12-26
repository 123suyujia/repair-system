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

        tr.appendChild(el('td', null, t.createdAt || '—'));
        return tr;
    }

    async function load() {
        var message = byId('listMessage');
        message.hidden = false;
        message.textContent = '加载中…';

        var q = 'tickets?page=' + page + '&size=' + size;
        var status = byId('statusFilter').value;
        var keyword = byId('keywordInput').value.trim();
        if (status) q += '&status=' + encodeURIComponent(status);
        if (keyword) q += '&keyword=' + encodeURIComponent(keyword);

        try {
            var data = await api.get(q);
            totalPages = Math.max(1, data.totalPages || 1);
            renderRows(data.items || []);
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

    function renderRows(items) {
        var tbody = byId('ticketBody');
        tbody.textContent = '';
        items.forEach(function (t) { tbody.appendChild(makeRow(t)); });

        var hasData = items.length > 0;
        byId('ticketTable').hidden = !hasData;
    }

    (async function init() {
        try { await initHeader(); } catch (err) { return; }

        byId('searchButton').addEventListener('click', function () { page = 1; load(); });
        byId('keywordInput').addEventListener('keydown', function (ev) {
            if (ev.key === 'Enter') { page = 1; load(); }
        });
        byId('statusFilter').addEventListener('change', function () { page = 1; load(); });
        byId('prevButton').addEventListener('click', function () { if (page > 1) { page--; load(); } });
        byId('nextButton').addEventListener('click', function () { if (page < totalPages) { page++; load(); } });

        await load();
    })();
})();
