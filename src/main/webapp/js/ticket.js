(function () {
    'use strict';

    var ACTION_TEXT = {
        SUBMIT: '提交报修', ASSIGN: '派单', REASSIGN: '改派', ACCEPT: '接单',
        COMPLETE: '完工', CONFIRM: '确认关闭', REJECT: '驳回返工', CANCEL: '撤单', URGE: '催办'
    };

    var ticketId = null;
    var me = null;

    function byId(id) { return document.getElementById(id); }
    function text(id, value) { byId(id).textContent = (value === null || value === undefined || value === '') ? '—' : value; }

    function renderDetails(t) {
        byId('detailMessage').hidden = true;
        byId('detail').hidden = false;

        byId('dTitle').textContent = t.title;
        byId('dNo').textContent = t.ticketNo;
        byId('dStatus').textContent = statusText(t.status);
        byId('dStatus').className = 'badge-status status-' + t.status;

        renderStepper(t.status);
        text('dCategory', t.categoryName);
        text('dLocation', t.location);
        text('dBuilding', t.building);
        if (t.assetId) {
            var da = byId('dAsset');
            da.textContent = '';
            var al = document.createElement('a');
            al.href = 'asset.html?id=' + encodeURIComponent(t.assetId);
            al.textContent = (t.assetCode || '') + ' ' + (t.assetName || '');
            da.appendChild(al);
        } else {
            text('dAsset', '—');
        }
        text('dPriority', priorityText(t.priority));
        text('dReporter', t.reporterName);
        text('dAssignee', t.assigneeName);
        text('dCreated', t.createdAt);
        text('dDue', t.dueAt ? t.dueAt + (t.overdue ? '（已超时）' : '') : '—');
        text('dPreferred', t.preferredAt);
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
        renderPhotos(t);
    }

    var STEP_ORDER = ['PENDING', 'ASSIGNED', 'IN_PROGRESS', 'COMPLETED', 'CLOSED'];

    function renderStepper(status) {
        var ol = byId('stepper');
        var cancelled = byId('stepperCancelled');
        if (status === 'CANCELLED') {
            ol.hidden = true;
            cancelled.hidden = false;
            return;
        }
        ol.hidden = false;
        cancelled.hidden = true;
        var idx = STEP_ORDER.indexOf(status);
        var items = ol.querySelectorAll('li');
        for (var i = 0; i < items.length; i++) {
            items[i].className = i < idx ? 'done' : (i === idx ? 'current' : '');
        }
    }

    function uploadError(message) {
        var e = byId('uploadError');
        e.textContent = message;
        e.hidden = false;
    }

    function renderPhotos(t) {
        var area = byId('photoArea');
        area.textContent = '';
        var atts = t.attachments || [];
        if (!atts.length) area.textContent = '还没有照片';

        [['BEFORE', '报修照片'], ['AFTER', '完工照片']].forEach(function (g) {
            var list = atts.filter(function (a) { return a.kind === g[0]; });
            if (!list.length) return;
            area.appendChild(el('h3', 'photo-head', g[1] + '（' + list.length + '）'));
            var grid = el('div', 'photo-grid');
            list.forEach(function (a) {
                var cell = document.createElement('div');
                cell.className = 'photo-cell';
                var link = document.createElement('a');
                link.href = a.url;
                link.target = '_blank';
                link.rel = 'noopener';
                var img = document.createElement('img');
                img.className = 'photo-thumb';
                img.src = a.url;
                img.alt = a.originalName || '照片';
                img.loading = 'lazy';
                link.appendChild(img);
                cell.appendChild(link);
                if (a.note) {
                    var note = document.createElement('div');
                    note.className = 'photo-note';
                    note.textContent = '说明：' + a.note;
                    cell.appendChild(note);
                }
                grid.appendChild(cell);
            });
            area.appendChild(grid);
        });

        buildUploadControls(t);
    }

    function buildUploadControls(t) {
        var box = byId('uploadArea');
        box.textContent = '';
        if (!me) return;

        var kind = null;
        if (me.role === 'STUDENT' && t.reporterId === me.id
                && t.status !== 'CLOSED' && t.status !== 'CANCELLED') kind = 'BEFORE';
        if (me.role === 'TECHNICIAN' && t.assigneeId === me.id
                && (t.status === 'IN_PROGRESS' || t.status === 'COMPLETED')) kind = 'AFTER';
        if (!kind) return;

        box.appendChild(el('h3', 'photo-head',
            (kind === 'BEFORE' ? '补充报修照片' : '上传完工照片') + '（最多 5 张，每张 ≤5MB）'));

        var noteInput = document.createElement('input');
        noteInput.type = 'text';
        noteInput.id = 'photoNoteInput';
        noteInput.maxLength = 255;
        noteInput.placeholder = '图片说明（可选）：坏在哪，例如“左起第二盏灯的开关”';
        box.appendChild(noteInput);

        var input = document.createElement('input');
        input.type = 'file';
        input.id = 'photoInput';
        input.accept = 'image/jpeg,image/png,image/webp,image/gif';
        box.appendChild(input);

        var btn = document.createElement('button');
        btn.type = 'button';
        btn.id = 'photoUploadButton';
        btn.className = 'btn btn-outline btn-sm';
        btn.textContent = '上传照片';
        btn.addEventListener('click', async function () {
            byId('uploadError').hidden = true;
            if (!input.files || !input.files[0]) { uploadError('请先选择一张图片'); return; }
            if (input.files[0].size > 5 * 1024 * 1024) { uploadError('图片不能超过 5MB'); return; }
            btn.disabled = true;
            btn.textContent = '上传中…';
            var fd = new FormData();
            fd.append('file', input.files[0]);
            fd.append('kind', kind);
            fd.append('note', noteInput.value.trim());
            try {
                await api.upload('tickets/' + encodeURIComponent(ticketId) + '/attachments', fd);
                var fresh = await api.get('tickets/' + encodeURIComponent(ticketId));
                renderDetails(fresh);
            } catch (err) {
                uploadError(err.message || '上传失败');
            } finally {
                btn.disabled = false;
                btn.textContent = '上传照片';
            }
        });
        box.appendChild(btn);
    }

    function configureBackLink() {
        var a = byId('backLink');
        if (!a || !me) return;
        if (me.role === 'ADMIN') { a.href = 'admin.html'; a.textContent = '← 返回管理看板'; }
        else if (me.role === 'TECHNICIAN') { a.href = 'technician.html'; a.textContent = '← 返回我的任务'; }
        else if (me.role === 'DORM_MANAGER') { a.href = 'admin.html'; a.textContent = '← 返回楼栋看板'; }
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
            var from = e.fromStatus ? (statusText(e.fromStatus)) : null;
            var to = e.toStatus ? (statusText(e.toStatus)) : null;
            var change = e.action === 'URGE' ? ''
                    : (from && to ? '（' + from + ' → ' + to + '）' : (to ? '（→ ' + to + '）' : ''));
            var head = who + ' · ' + act + change;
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

        var hasUrge = !!(me && me.role === 'STUDENT' && t.reporterId === me.id
                && t.status !== 'CLOSED' && t.status !== 'CANCELLED');

        if (!allowed.length && !hasUrge) { card.hidden = true; return; }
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

        if (hasUrge) {
            var b7 = actionBox('催办');
            var urgeNote = actionTextarea(b7, '催办说明（可选，24 小时内只能催一次）', false);
            actionButton(b7, '催办', function () {
                doUrge(urgeNote.value);
            });
        }
    }

    async function doUrge(note) {
        byId('actionError').hidden = true;
        try {
            var updated = await api.postForm('tickets/' + encodeURIComponent(ticketId) + '/urge',
                    { note: note || '' });
            renderDetails(updated);
            window.scrollTo(0, 0);
        } catch (err) {
            actionError(err.message || '催办失败');
        }
    }

    (async function init() {
        try { me = await initHeader(); } catch (err) { return; }
        configureBackLink();

        ticketId = new URLSearchParams(window.location.search).get('id');
        if (!ticketId) {
            byId('detailMessage').textContent = '缺少工单 id';
            return;
        }
        try {
            var t = await api.get('tickets/' + encodeURIComponent(ticketId));
            renderDetails(t);
            var photoErr = new URLSearchParams(window.location.search).get('photoError');
            if (photoErr) uploadError(photoErr);
        } catch (err) {
            byId('detailMessage').textContent = err.message || '加载失败';
        }
    })();
})();
