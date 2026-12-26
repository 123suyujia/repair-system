(function () {
    'use strict';

    var STATUS_TEXT = { NORMAL: '正常', REPAIRING: '维修中', RETIRED: '停用' };
    var TICKET_STATUS_TEXT = {
        PENDING: '待派单', ASSIGNED: '已派单', IN_PROGRESS: '处理中',
        COMPLETED: '待验收', CLOSED: '已关闭', CANCELLED: '已取消'
    };
    var me = null;

    function byId(id) { return document.getElementById(id); }
    function text(id, v) { byId(id).textContent = (v === null || v === undefined || v === '') ? '—' : v; }

    function renderHistory(tickets) {
        var area = byId('historyArea');
        area.textContent = '';
        if (!tickets || !tickets.length) {
            area.textContent = '暂无可见的历史工单';
            return;
        }
        var table = document.createElement('table');
        table.className = 'ticket-table';
        var thead = document.createElement('thead');
        thead.innerHTML = '<tr><th>单号</th><th>标题</th><th>状态</th><th>报修时间</th></tr>';
        table.appendChild(thead);
        var tbody = document.createElement('tbody');
        tickets.forEach(function (t) {
            var tr = document.createElement('tr');
            var td1 = document.createElement('td');
            td1.appendChild(el('span', 'ticket-no', t.ticketNo));
            tr.appendChild(td1);
            var td2 = document.createElement('td');
            var a = el('a', null, t.title);
            a.href = 'ticket.html?id=' + encodeURIComponent(t.id);
            td2.appendChild(a);
            tr.appendChild(td2);
            tr.appendChild(el('td', null, TICKET_STATUS_TEXT[t.status] || t.status));
            tr.appendChild(el('td', null, t.createdAt || '—'));
            tbody.appendChild(tr);
        });
        table.appendChild(tbody);
        area.appendChild(table);
    }

    function render(a) {
        byId('assetMessage').hidden = true;
        byId('assetDetail').hidden = false;

        byId('aName').textContent = a.name;
        byId('aCode').textContent = a.code;
        byId('aStatus').textContent = STATUS_TEXT[a.status] || a.status;

        text('aCategory', a.categoryName);
        text('aBuilding', a.building);
        text('aLocation', a.location);
        text('aOpen', String(a.openTicketCount == null ? 0 : a.openTicketCount));
        text('aNote', a.note);
        text('aCreated', a.createdAt);

        var rl = byId('reportLink');
        rl.href = 'new-ticket.html?asset=' + encodeURIComponent(a.code);
        rl.hidden = !(me && me.role === 'STUDENT');

        // 二维码内容 = index.html?asset=<code>（登录后直达新建报修并预填）
        var base = window.location.href.replace(/asset\.html.*$/, '');
        var qrUrl = base + 'index.html?asset=' + encodeURIComponent(a.code);
        byId('qrUrl').textContent = qrUrl;
        var qrBox = byId('qrcode');
        qrBox.textContent = '';
        try {
            new QRCode(qrBox, { text: qrUrl, width: 170, height: 170, colorDark: '#0f172a', colorLight: '#ffffff' });
        } catch (e) {
            qrBox.textContent = '二维码生成失败：' + e.message;
        }

        renderHistory(a.tickets);
    }

    (async function init() {
        try { me = await initHeader(); } catch (err) { return; }

        var id = new URLSearchParams(window.location.search).get('id');
        if (!id) { byId('assetMessage').textContent = '缺少资产 id'; return; }
        try {
            var a = await api.get('assets/' + encodeURIComponent(id));
            render(a);
        } catch (err) {
            byId('assetMessage').textContent = err.message || '加载失败';
        }
    })();
})();
