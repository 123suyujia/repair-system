(function () {
    'use strict';

    var page = 1, size = 10, totalPages = 1;
    var me = null, editingId = null;
    var STATUS_TEXT = { NORMAL: '正常', REPAIRING: '维修中', RETIRED: '停用' };

    function byId(id) { return document.getElementById(id); }

    function fillSelect(sel, list, withAll, allText) {
        sel.textContent = '';
        if (withAll) {
            var o = document.createElement('option');
            o.value = '';
            o.textContent = allText;
            sel.appendChild(o);
        }
        list.forEach(function (x) {
            var op = document.createElement('option');
            op.value = String(x.id !== undefined ? x.id : x);
            op.textContent = x.name !== undefined ? x.name : x;
            sel.appendChild(op);
        });
    }

    function makeRow(a) {
        var tr = document.createElement('tr');

        var tdCode = document.createElement('td');
        var link = el('a', null, a.code);
        link.href = 'asset.html?id=' + encodeURIComponent(a.id);
        tdCode.appendChild(link);
        tr.appendChild(tdCode);

        var tdName = document.createElement('td');
        var link2 = el('a', null, a.name);
        link2.href = 'asset.html?id=' + encodeURIComponent(a.id);
        tdName.appendChild(link2);
        tr.appendChild(tdName);

        tr.appendChild(el('td', null, a.categoryName || '—'));
        tr.appendChild(el('td', null, a.building || '—'));
        tr.appendChild(el('td', null, a.location || '—'));
        tr.appendChild(el('td', null, STATUS_TEXT[a.status] || a.status));
        tr.appendChild(el('td', null, String(a.openTicketCount == null ? '—' : a.openTicketCount)));

        var tdOps = document.createElement('td');
        var view = el('a', 'btn btn-outline btn-sm', '查看');
        view.href = 'asset.html?id=' + encodeURIComponent(a.id);
        tdOps.appendChild(view);
        if (me && me.role === 'ADMIN') {
            var edit = el('button', 'btn btn-outline btn-sm', '编辑');
            edit.type = 'button';
            edit.addEventListener('click', function () { openForm(a); });
            tdOps.appendChild(document.createTextNode(' '));
            tdOps.appendChild(edit);
        }
        tr.appendChild(tdOps);
        return tr;
    }

    async function load() {
        var msg = byId('listMessage');
        msg.hidden = false;
        msg.textContent = '加载中…';

        var q = 'assets?page=' + page + '&size=' + size;
        var kw = byId('keywordInput').value.trim();
        var building = byId('buildingFilter').value;
        var status = byId('statusFilter').value;
        if (kw) q += '&keyword=' + encodeURIComponent(kw);
        if (building) q += '&building=' + encodeURIComponent(building);
        if (status) q += '&status=' + encodeURIComponent(status);

        try {
            var data = await api.get(q);
            totalPages = Math.max(1, data.totalPages || 1);
            var tbody = byId('assetBody');
            tbody.textContent = '';
            (data.items || []).forEach(function (a) { tbody.appendChild(makeRow(a)); });
            byId('assetTable').hidden = !(data.items || []).length;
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

    function openForm(a) {
        byId('formCard').hidden = false;
        byId('formError').hidden = true;
        editingId = a ? a.id : null;
        byId('formTitle').textContent = a ? ('编辑资产 ' + a.code) : '新增资产';
        byId('fCode').value = a ? a.code : '';
        byId('fCode').readOnly = !!a;
        byId('fName').value = a ? a.name : '';
        byId('fCategoryId').value = a ? String(a.categoryId) : '';
        byId('fBuilding').value = a ? a.building : '';
        byId('fLocation').value = a ? (a.location || '') : '';
        byId('fStatus').value = a ? a.status : 'NORMAL';
        byId('fNote').value = a ? (a.note || '') : '';
        byId('formCard').scrollIntoView({ behavior: 'smooth' });
    }

    function closeForm() { byId('formCard').hidden = true; editingId = null; }

    async function submitForm(ev) {
        ev.preventDefault();
        byId('formError').hidden = true;
        var payload = {
            code: byId('fCode').value.trim(),
            name: byId('fName').value.trim(),
            categoryId: byId('fCategoryId').value,
            building: byId('fBuilding').value,
            location: byId('fLocation').value.trim(),
            status: byId('fStatus').value,
            note: byId('fNote').value.trim()
        };
        try {
            if (editingId) await api.postForm('assets/' + editingId, payload);
            else await api.postForm('assets', payload);
            closeForm();
            await load();
        } catch (err) {
            var box = byId('formError');
            box.textContent = err.message || '保存失败';
            box.hidden = false;
        }
    }

    (async function init() {
        try { me = await initHeader(); } catch (err) { return; }

        if (me.role !== 'ADMIN') {
            byId('addAssetButton').hidden = true;
        }
        if (me.role === 'DORM_MANAGER') {
            byId('assetsTitle').textContent = '资产台账 · ' + (me.building || '');
            byId('buildingFilter').hidden = true;
        }

        try {
            var cats = await api.get('categories');
            var blds = await api.get('buildings');
            fillSelect(byId('fCategoryId'), cats, false);
            fillSelect(byId('fBuilding'), blds, false);
            fillSelect(byId('buildingFilter'), blds, true, '全部楼栋');
        } catch (err) {
            byId('listMessage').textContent = '基础数据加载失败：' + err.message;
        }

        byId('searchButton').addEventListener('click', function () { page = 1; load(); });
        byId('keywordInput').addEventListener('keydown', function (ev) {
            if (ev.key === 'Enter') { page = 1; load(); }
        });
        byId('buildingFilter').addEventListener('change', function () { page = 1; load(); });
        byId('statusFilter').addEventListener('change', function () { page = 1; load(); });
        byId('prevButton').addEventListener('click', function () { if (page > 1) { page--; load(); } });
        byId('nextButton').addEventListener('click', function () { if (page < totalPages) { page++; load(); } });
        byId('addAssetButton').addEventListener('click', function () { openForm(null); });
        byId('cancelButton').addEventListener('click', closeForm);
        byId('assetForm').addEventListener('submit', submitForm);

        await load();
    })();
})();
