(function () {
    'use strict';

    var page = 1;
    var size = 10;
    var totalPages = 1;


    function byId(id) { return document.getElementById(id); }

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
        items.forEach(function (t) { tbody.appendChild(ticketRow(t)); });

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
