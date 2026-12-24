(function () {
    'use strict';

    var STATUS_TEXT = {
        PENDING: '待派单', ASSIGNED: '已派单', IN_PROGRESS: '处理中',
        COMPLETED: '待验收', CLOSED: '已关闭', CANCELLED: '已取消'
    };
    var PRIORITY_TEXT = { LOW: '低', NORMAL: '普通', HIGH: '高', URGENT: '紧急' };
    var ACTION_TEXT = {
        SUBMIT: '提交报修', ASSIGN: '派单', REASSIGN: '改派', ACCEPT: '接单',
        COMPLETE: '完工', CONFIRM: '确认关闭', REJECT: '驳回返工', CANCEL: '撤单', URGE: '催办'
    };

    function byId(id) { return document.getElementById(id); }
    function text(id, value) { byId(id).textContent = (value === null || value === undefined || value === '') ? '—' : value; }

    function renderDetails(t) {
        byId('detailMessage').hidden = true;
        byId('detail').hidden = false;

        byId('dTitle').textContent = t.title;
        byId('dNo').textContent = t.ticketNo;
        byId('dStatus').textContent = STATUS_TEXT[t.status] || t.status;
        byId('dStatus').className = 'badge-status status-' + t.status;

        text('dCategory', t.categoryName);
        text('dLocation', t.location);
        text('dPriority', PRIORITY_TEXT[t.priority] || t.priority);
        text('dReporter', t.reporterName);
        text('dAssignee', t.assigneeName);
        text('dCreated', t.createdAt);
        text('dDue', t.dueAt ? t.dueAt + (t.overdue ? '（已超时）' : '') : '—');
        byId('dDescription').textContent = t.description || '';

        if (t.completionNote) {
            byId('completionCard').hidden = false;
            byId('dCompletionNote').textContent = t.completionNote;
            if (t.rating) {
                var line = byId('dRatingLine');
                line.hidden = false;
                line.textContent = '评价：' + t.rating + ' 星' + (t.ratingComment ? ' — ' + t.ratingComment : '');
            }
        }

        var ol = byId('timeline');
        ol.textContent = '';
        (t.events || []).forEach(function (e) {
            var li = document.createElement('li');
            var who = e.actorName || '系统';
            var act = ACTION_TEXT[e.action] || e.action;
            var from = e.fromStatus ? (STATUS_TEXT[e.fromStatus] || e.fromStatus) : null;
            var to = e.toStatus ? (STATUS_TEXT[e.toStatus] || e.toStatus) : null;
            var head = who + ' · ' + act + (from && to ? '（' + from + ' → ' + to + '）' : (to ? '（→ ' + to + '）' : ''));
            li.appendChild(el('span', null, head));
            if (e.note) li.appendChild(el('div', 'muted', '备注：' + e.note));
            li.appendChild(el('span', 't-time', e.createdAt || ''));
            ol.appendChild(li);
        });
    }

    (async function init() {
        try { await initHeader(); } catch (err) { return; }

        var id = new URLSearchParams(window.location.search).get('id');
        if (!id) {
            byId('detailMessage').textContent = '缺少工单 id';
            return;
        }
        try {
            var t = await api.get('tickets/' + encodeURIComponent(id));
            renderDetails(t);
        } catch (err) {
            byId('detailMessage').textContent = err.message || '加载失败';
        }
    })();
})();
