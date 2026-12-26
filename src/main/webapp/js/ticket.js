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

    var ticketId = null;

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

        var cc = byId('completionCard');
        if (t.completionNote) {
            cc.hidden = false;
            byId('dCompletionNote').textContent = t.completionNote;
        } else {
            cc.hidden = true;
        }
        var rl = byId('dRatingLine');
        if (t.rating) {
            rl.hidden = false;
            rl.textContent = '评价：' + t.rating + ' 星' + (t.ratingComment ? ' — ' + t.ratingComment : '');
        } else {
            rl.hidden = true;
        }

        renderTimeline(t);
        renderActions(t);
    }

    function renderTimeline(t) {
        var ol = byId('timeline');
        ol.textContent = '';
        var events = t.events || [];
        if (!events.length) {
            ol.appendChild(el('li', 'muted', '暂无记录'));
            return;
        }
        events.forEach(function (e) {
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

    // ---------- 动态操作区（按 allowedActions 画按钮） ----------

    function actionError(message) {
        var e = byId('actionError');
        e.textContent = message;
        e.hidden = false;
    }

    function actionBox(title) {
        var box = document.createElement('div');
        box.className = 'action-box';
        box.appendChild(el('h3', null, title));
        byId('actionArea').appendChild(box);
        return box;
    }

    function actionTextarea(box, placeholder, required) {
        var ta = document.createElement('textarea');
        ta.placeholder = placeholder;
        if (required) ta.required = true;
        box.appendChild(ta);
        return ta;
    }

    function actionSelect(box, options) {
        var s = document.createElement('select');
        s.className = 'input';
        options.forEach(function (o) {
            var op = document.createElement('option');
            op.value = o.value;
            op.textContent = o.label;
            s.appendChild(op);
        });
        box.appendChild(s);
        return s;
    }

    function actionButton(box, label, handler) {
        var b = document.createElement('button');
        b.type = 'button';
        b.className = 'btn btn-primary btn-sm';
        b.textContent = label;
        b.addEventListener('click', handler);
        box.appendChild(b);
        return b;
    }

    async function doAction(payload) {
        byId('actionError').hidden = true;
        try {
            var updated = await api.postForm('tickets/' + encodeURIComponent(ticketId) + '/transitions', payload);
            renderDetails(updated);
            window.scrollTo(0, 0);
        } catch (err) {
            actionError(err.message || '操作失败');
        }
    }

    function renderActions(t) {
        var allowed = t.allowedActions || [];
        var card = byId('actionCard');
        var area = byId('actionArea');
        area.textContent = '';
        byId('actionError').hidden = true;

        if (!allowed.length) { card.hidden = true; return; }
        card.hidden = false;

        if (allowed.indexOf('ASSIGN') >= 0 || allowed.indexOf('REASSIGN') >= 0) {
            var isRe = allowed.indexOf('REASSIGN') >= 0;
            var box = actionBox(isRe ? '改派维修工' : '派单给维修工');
            var sel = actionSelect(box, [{ value: '', label: '加载维修工…' }]);
            var note = actionTextarea(box, '备注（可选）', false);
            actionButton(box, isRe ? '确认改派' : '确认派单', function () {
                if (!sel.value) { actionError('请选择维修工'); return; }
                doAction({ action: isRe ? 'REASSIGN' : 'ASSIGN', assigneeId: sel.value, note: note.value });
            });
            api.get('users/technicians').then(function (list) {
                sel.textContent = '';
                var opt0 = document.createElement('option');
                opt0.value = '';
                opt0.textContent = '请选择维修工';
                sel.appendChild(opt0);
                list.forEach(function (tech) {
                    if (isRe && tech.id === t.assigneeId) return;
                    var op = document.createElement('option');
                    op.value = String(tech.id);
                    op.textContent = tech.displayName + '（在办 ' + tech.activeCount + ' 单）';
                    sel.appendChild(op);
                });
            }).catch(function (err) {
                sel.textContent = '';
                var o = document.createElement('option');
                o.value = '';
                o.textContent = err.message || '加载维修工失败';
                sel.appendChild(o);
            });
        }

        if (allowed.indexOf('ACCEPT') >= 0) {
            var b2 = actionBox('接单');
            actionButton(b2, '接单并开始处理', function () { doAction({ action: 'ACCEPT' }); });
        }

        if (allowed.indexOf('COMPLETE') >= 0) {
            var b3 = actionBox('完工');
            var note3 = actionTextarea(b3, '处理说明（必填）', true);
            actionButton(b3, '提交完工', function () {
                if (!note3.value.trim()) { actionError('请填写处理说明'); return; }
                doAction({ action: 'COMPLETE', note: note3.value });
            });
        }

        if (allowed.indexOf('CONFIRM') >= 0) {
            var b4 = actionBox('验收通过');
            var rating = actionSelect(b4, [
                { value: '', label: '暂不评分' },
                { value: '5', label: '5 星 非常满意' },
                { value: '4', label: '4 星 满意' },
                { value: '3', label: '3 星 一般' },
                { value: '2', label: '2 星 不太满意' },
                { value: '1', label: '1 星 很不满意' }
            ]);
            var comment = actionTextarea(b4, '评价（可选）', false);
            actionButton(b4, '确认完成', function () {
                var payload = { action: 'CONFIRM' };
                if (rating.value) payload.rating = rating.value;
                if (comment.value.trim()) payload.ratingComment = comment.value;
                doAction(payload);
            });
        }

        if (allowed.indexOf('REJECT') >= 0) {
            var b5 = actionBox('驳回返工');
            var reason = actionTextarea(b5, '驳回原因（必填）', true);
            actionButton(b5, '驳回返工', function () {
                if (!reason.value.trim()) { actionError('请填写驳回原因'); return; }
                doAction({ action: 'REJECT', note: reason.value });
            });
        }

        if (allowed.indexOf('CANCEL') >= 0) {
            var b6 = actionBox('撤单');
            var cancelNote = actionTextarea(b6, '撤单原因（可选）', false);
            actionButton(b6, '确认撤单', function () {
                doAction({ action: 'CANCEL', note: cancelNote.value });
            });
        }
    }

    (async function init() {
        try { await initHeader(); } catch (err) { return; }

        ticketId = new URLSearchParams(window.location.search).get('id');
        if (!ticketId) {
            byId('detailMessage').textContent = '缺少工单 id';
            return;
        }
        try {
            var t = await api.get('tickets/' + encodeURIComponent(ticketId));
            renderDetails(t);
        } catch (err) {
            byId('detailMessage').textContent = err.message || '加载失败';
        }
    })();
})();
