(function () {
    'use strict';

    function byId(id) { return document.getElementById(id); }

    function showError(msg) {
        var box = byId('formError');
        box.textContent = msg;
        box.hidden = false;
    }

    (async function init() {
        try { await initHeader(); } catch (err) { return; }

        var MAX_PHOTOS = 5, MAX_PHOTO_BYTES = 5 * 1024 * 1024;
        var ALLOWED_TYPES = ['image/jpeg', 'image/png', 'image/webp', 'image/gif'];
        var photosInput = byId('photos');
        var photoPreview = byId('photoPreview');
        photosInput.addEventListener('change', function () {
            photoPreview.textContent = '';
            var list = Array.prototype.slice.call(photosInput.files || []);
            list.forEach(function (f) {
                var fig = document.createElement('figure');
                fig.className = 'photo-preview-item';
                var img = document.createElement('img');
                img.className = 'photo-thumb';
                img.alt = f.name;
                var url = URL.createObjectURL(f);
                img.src = url;
                img.onload = function () { URL.revokeObjectURL(url); };
                fig.appendChild(img);
                var cap = document.createElement('figcaption');
                cap.textContent = f.name;
                fig.appendChild(cap);
                photoPreview.appendChild(fig);
            });
        });

        try {
            var cats = await api.get('categories');
            var sel = byId('categoryId');
            cats.forEach(function (c) {
                var opt = document.createElement('option');
                opt.value = String(c.id);
                opt.textContent = c.name;
                sel.appendChild(opt);
            });
        } catch (err) {
            showError('分类加载失败：' + err.message);
        }

        try {
            var blds = await api.get('buildings');
            var bsel = byId('building');
            blds.forEach(function (b) {
                var opt = document.createElement('option');
                opt.value = b;
                opt.textContent = b;
                bsel.appendChild(opt);
            });
        } catch (err) {
            showError('楼栋加载失败：' + err.message);
        }

        var assetList = [];
        try {
            var adata = await api.get('assets?size=50');
            assetList = adata.items || [];
            var asel = byId('assetId');
            assetList.forEach(function (a) {
                var opt = document.createElement('option');
                opt.value = String(a.id);
                opt.textContent = a.code + ' · ' + a.name + '（' + a.building + '）';
                opt.dataset.building = a.building;
                opt.dataset.categoryId = String(a.categoryId);
                opt.dataset.location = a.location;
                asel.appendChild(opt);
            });

            byId('assetId').addEventListener('change', function () {
                var opt = this.options[this.selectedIndex];
                if (!opt || !opt.value) return;
                byId('building').value = opt.dataset.building;
                byId('categoryId').value = opt.dataset.categoryId;
                byId('location').value = opt.dataset.location;
            });

            // 扫码链接：new-ticket.html?asset=AS-0001 → 自动选中该设备并带出信息
            var wantCode = new URLSearchParams(window.location.search).get('asset');
            if (wantCode) {
                var hit = assetList.find(function (a) { return a.code === wantCode; });
                if (hit) {
                    byId('assetId').value = String(hit.id);
                    byId('building').value = hit.building;
                    byId('categoryId').value = String(hit.categoryId);
                    byId('location').value = hit.location;
                }
            }
        } catch (err) {
            showError('资产加载失败：' + err.message);
        }

        byId('ticketForm').addEventListener('submit', async function (ev) {
            ev.preventDefault();
            byId('formError').hidden = true;

            var title = byId('title').value.trim();
            var description = byId('description').value.trim();
            var categoryId = byId('categoryId').value;
            var location = byId('location').value.trim();
            var building = byId('building').value;
            var assetId = byId('assetId').value;
            var preferredAt = byId('preferredAt').value;
            var priority = byId('priority').value;

            if (!title) { showError('请填写标题'); return; }
            if (!categoryId) { showError('请选择分类'); return; }
            if (!location) { showError('请填写地点'); return; }
            if (!building) { showError('请选择楼栋'); return; }
            if (!description) { showError('请填写详细描述'); return; }

            var files = Array.prototype.slice.call(photosInput.files || []);
            if (files.length > MAX_PHOTOS) { showError('现场照片最多 5 张'); return; }
            for (var i = 0; i < files.length; i++) {
                if (files[i].size > MAX_PHOTO_BYTES) { showError('图片不能超过 5MB：' + files[i].name); return; }
                if (ALLOWED_TYPES.indexOf(files[i].type) < 0) {
                    showError('只支持 jpg / png / webp / gif：' + files[i].name);
                    return;
                }
            }

            var btn = byId('submitButton');
            btn.disabled = true;
            btn.textContent = '提交中…';
            try {
                var created = await api.postForm('tickets', {
                    title: title, description: description,
                    categoryId: categoryId, location: location, building: building,
                    assetId: assetId, preferredAt: preferredAt, priority: priority
                });

                // 建单成功后，把现场照片按 BEFORE 逐张上传（失败不丢单，详情页还能补传）
                var failed = [];
                for (var j = 0; j < files.length; j++) {
                    var fd = new FormData();
                    fd.append('file', files[j]);
                    fd.append('kind', 'BEFORE');
                    fd.append('note', byId('photoNote').value.trim());
                    try {
                        await api.upload('tickets/' + encodeURIComponent(created.id) + '/attachments', fd);
                    } catch (e) {
                        failed.push(files[j].name + '：' + (e.message || '上传失败'));
                    }
                }
                var dest = 'ticket.html?id=' + encodeURIComponent(created.id);
                if (failed.length) {
                    dest += '&photoError=' + encodeURIComponent(failed.length + ' 张照片没传上（' + failed[0] + '）。可在详情页继续补传');
                }
                window.location.href = dest;
            } catch (err) {
                showError(err.message || '提交失败，请重试');
            } finally {
                btn.disabled = false;
                btn.textContent = '提交报修';
            }
        });
    })();
})();
