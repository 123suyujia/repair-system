(function () {
    'use strict';

    var page = 1, size = 20, totalPages = 1;
    var me = null;

    function byId(id) { return document.getElementById(id); }

    function dueText(s) {
        if (s === 'OVERDUE') return '已逾期';
        if (s === 'DUE_SOON') return '7 天内到期';
        return '正常';
    }

    function makeRow(p) {
        var tr = document.createElement('tr');

        var tdAsset = document.createElement('td');
        var a = el('a', null, p.assetCode + ' ' + p.assetName);
        a.href = 'asset.html?id=' + encodeURIComponent(p.assetId);
        tdAsset.appendChild(a);
        tr.appendChild(tdAsset);

        tr.appendChild(el('td', null, p.title));
        tr.appendChild(el('td', null, p.cycleDays + ' 天'));
        tr.appendChild(el('td', null, p.lastDoneAt || '—'));
        tr.appendChild(el('td', null, p.nextDueAt || '—'));

        var tdState = document.createElement('td');
        tdState.appendChild(el('span', 'badge-status due-' + p.dueState, dueText(p.dueState)));
        tr.appendChild(tdState);

        var tdOp = document.createElement('td');
        var btn = el('button', 'btn btn-outline btn-sm', '标记完成');
        btn.type = 'button';
        btn.addEventListener('click', async function () {
            btn.disabled = true;
            try {
                await api.postForm('maintenance-plans/' + p.id + '/done', {});
                await Promise.all([load(), loadSummary()]);
            } catch (err) {
                byId('listMessage').hidden = false;
                byId('listMessage').textContent = err.message || '操作失败';
            }
        });
        tdOp.appendChild(btn);
        tr.appendChild(tdOp);
        return tr;
    }

    async function load() {
        var msg = byId('listMessage');
        msg.hidden = false;
        msg.textContent = '加载中…';
        var q = 'maintenance-plans?filter=' + encodeURIComponent(byId('filterSelect').value)
                + '&page=' + page + '&size=' + size;
        try {
            var data = await api.get(q);
            totalPages = Math.max(1, data.totalPages || 1);
            var tbody = byId('planBody');
            tbody.textContent = '';
            (data.items || []).forEach(function (p) { tbody.appendChild(makeRow(p)); });
            byId('planTable').hidden = !(data.items || []).length;
            byId('listEmpty').hidden = (data.items || []).length > 0;
            byId('pageInfo').textContent = '第 ' + (data.page || page) + ' / ' + totalPages + ' 页 · 共 ' + (data.total || 0) + ' 条';
            byId('prevButton').disabled = page <= 1;
            byId('nextButton').disabled = page >= totalPages;
            msg.hidden = true;
        } catch (err) {
            msg.hidden = false;
            msg.textContent = err.message || '加载失败';
        }
    }

    async function loadSummary() {
        try {
            var s = await api.get('maintenance-plans/summary');
            byId('mpOverdue').textContent = s.overdue;
            byId('mpSoon').textContent = s.dueSoon;
            byId('mpTotal').textContent = s.total;
            if (s.overdue > 0) byId('mpOverdueCard').classList.add('alert');
        } catch (err) { /* 影响不大 */ }
    }

    (async function init() {
        try { me = await initHeader(); } catch (err) { return; }

        try {
            var assets = await api.get('assets?size=50');
            var sel = byId('fAssetId');
            (assets.items || []).forEach(function (a) {
                var op = document.createElement('option');
                op.value = String(a.id);
                op.textContent = a.code + ' · ' + a.name + '（' + a.building + '）';
                sel.appendChild(op);
            });
        } catch (err) {
            byId('listMessage').textContent = '资产加载失败：' + err.message;
        }

        byId('searchButton').addEventListener('click', function () { page = 1; load(); });
        byId('filterSelect').addEventListener('change', function () { page = 1; load(); });
        byId('prevButton').addEventListener('click', function () { if (page > 1) { page--; load(); } });
        byId('nextButton').addEventListener('click', function () { if (page < totalPages) { page++; load(); } });
        byId('addPlanButton').addEventListener('click', function () {
            byId('formCard').hidden = false;
            byId('formError').hidden = true;
        });
        byId('cancelButton').addEventListener('click', function () { byId('formCard').hidden = true; });
        byId('planForm').addEventListener('submit', async function (ev) {
            ev.preventDefault();
            byId('formError').hidden = true;
            try {
                await api.postForm('maintenance-plans', {
                    assetId: byId('fAssetId').value,
                    title: byId('fTitle').value.trim(),
                    cycleDays: byId('fCycle').value
                });
                byId('formCard').hidden = true;
                byId('fTitle').value = '';
                await Promise.all([load(), loadSummary()]);
            } catch (err) {
                var box = byId('formError');
                box.textContent = err.message || '保存失败';
                box.hidden = false;
            }
        });

        await Promise.all([load(), loadSummary()]);
    })();
})();
