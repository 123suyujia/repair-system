(function () {
    'use strict';

    var page = 1;
    var size = 50;
    var totalPages = 1;

    function byId(id) { return document.getElementById(id); }

    function makeRow(x) {
        var tr = document.createElement('tr');
        tr.appendChild(el('td', null, x.time || '—'));
        tr.appendChild(el('td', null, x.ip || '—'));
        tr.appendChild(el('td', null, x.method || '—'));
        tr.appendChild(el('td', null, x.uri || '—'));
        tr.appendChild(el('td', null, x.status == null ? '—' : String(x.status)));
        tr.appendChild(el('td', null, x.ms == null ? '—' : x.ms + ' ms'));
        tr.appendChild(el('td', null, x.user || '—'));
        tr.appendChild(el('td', null, x.ua || '—'));
        return tr;
    }

    async function load() {
        var message = byId('listMessage');
        message.hidden = false;
        message.textContent = '加载中…';

        var q = 'audit-logs?page=' + page + '&size=' + size;
        var kw = byId('keywordInput').value.trim();
        if (kw) q += '&keyword=' + encodeURIComponent(kw);

        try {
            var data = await api.get(q);
            totalPages = Math.max(1, data.totalPages || 1);
            var tbody = byId('logBody');
            tbody.textContent = '';
            (data.items || []).forEach(function (x) { tbody.appendChild(makeRow(x)); });
            byId('logTable').hidden = !(data.items || []).length;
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

    (async function init() {
        try { await initHeader(); } catch (err) { return; }

        byId('searchButton').addEventListener('click', function () { page = 1; load(); });
        byId('keywordInput').addEventListener('keydown', function (ev) {
            if (ev.key === 'Enter') { page = 1; load(); }
        });
        byId('prevButton').addEventListener('click', function () { if (page > 1) { page--; load(); } });
        byId('nextButton').addEventListener('click', function () { if (page < totalPages) { page++; load(); } });

        await load();
    })();
})();
