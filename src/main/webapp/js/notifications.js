(function () {
    'use strict';

    var TYPE_TEXT = {
        SUBMITTED: '新报修', ASSIGNED: '派单', REASSIGNED: '改派', ACCEPTED: '接单',
        COMPLETED: '完工', CLOSED: '已关闭', REJECTED: '驳回返工', CANCELLED: '撤单'
    };

    function byId(id) { return document.getElementById(id); }

    function updateBell(unread) {
        var badge = byId('bellBadge');
        if (!badge) return;
        if (unread > 0) {
            badge.textContent = unread > 99 ? '99+' : String(unread);
            badge.hidden = false;
        } else {
            badge.hidden = true;
        }
    }

    async function markRead(id) {
        await api.request('notifications/' + id + '/read', { method: 'POST' });
        await load();
    }

    async function load() {
        var msg = byId('notifMessage');
        msg.hidden = false;
        msg.textContent = '加载中…';
        try {
            var data = await api.get('notifications?size=50');
            byId('notifTotal').textContent = data.total;
            byId('notifUnread').textContent = data.unread;
            updateBell(data.unread);

            var list = byId('notifList');
            list.textContent = '';
            var items = data.items || [];
            byId('notifEmpty').hidden = items.length > 0;

            items.forEach(function (n) {
                var li = document.createElement('li');
                li.className = 'notification-item' + (n.read ? '' : ' unread');

                var body = document.createElement('div');
                body.className = 'notif-body';
                body.appendChild(el('div', 'notif-title',
                    (TYPE_TEXT[n.type] || n.type) + (n.ticketNo ? ' · ' + n.ticketNo : '')));
                body.appendChild(el('div', null, n.content));
                body.appendChild(el('div', 'notif-time', n.createdAt || ''));
                li.appendChild(body);

                if (n.ticketId) {
                    var a = el('a', 'btn btn-outline btn-sm', '查看工单');
                    a.href = 'ticket.html?id=' + n.ticketId;
                    li.appendChild(a);
                }
                if (!n.read) {
                    var b = el('button', 'btn btn-outline btn-sm', '标为已读');
                    b.type = 'button';
                    b.addEventListener('click', function () { markRead(n.id); });
                    li.appendChild(b);
                }
                list.appendChild(li);
            });

            msg.hidden = true;
        } catch (err) {
            msg.hidden = false;
            msg.textContent = err.message || '加载失败';
        }
    }

    (async function init() {
        try { await initHeader(); } catch (err) { return; }

        byId('readAllButton').addEventListener('click', async function () {
            try {
                await api.request('notifications/read-all', { method: 'POST' });
                await load();
            } catch (err) {
                byId('notifMessage').textContent = err.message || '操作失败';
            }
        });

        await load();
    })();
})();
