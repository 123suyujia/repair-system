/* 统一的 fetch 封装：同源 Cookie、JSON 解析、401 跳登录、错误归一。 */
(function () {
    'use strict';

    var API_BASE = 'api/';

    async function request(path, options) {
        var opts = options || {};
        var init = {
            method: opts.method || 'GET',
            credentials: 'same-origin',
            headers: {}
        };
        if (opts.form) {
            init.headers['Content-Type'] = 'application/x-www-form-urlencoded;charset=UTF-8';
            init.body = new URLSearchParams(opts.form).toString();
        }

        var res;
        try {
            res = await fetch(API_BASE + path, init);
        } catch (e) {
            throw new Error('网络异常，请检查服务是否启动');
        }

        var payload = null;
        if (res.status !== 204) {
            var text = await res.text();
            try { payload = text ? JSON.parse(text) : null; } catch (e) { payload = null; }
        }

        if (res.status === 401 && opts.redirectOn401 !== false) {
            window.location.href = 'index.html';
            throw new Error('请先登录');
        }

        if (!res.ok) {
            var message = payload && payload.message ? payload.message : ('请求失败（' + res.status + '）');
            var err = new Error(message);
            err.status = res.status;
            err.code = payload && payload.code;
            throw err;
        }
        return payload ? payload.data : null;
    }

    async function upload(path, formData) {
        var res;
        try {
            res = await fetch(API_BASE + path, { method: 'POST', credentials: 'same-origin', body: formData });
        } catch (e) {
            throw new Error('网络异常，请检查服务是否启动');
        }
        var payload = null;
        if (res.status !== 204) {
            var text = await res.text();
            try { payload = text ? JSON.parse(text) : null; } catch (e) { payload = null; }
        }
        if (res.status === 401) {
            window.location.href = 'index.html';
            throw new Error('请先登录');
        }
        if (!res.ok) {
            var message = payload && payload.message ? payload.message : ('上传失败（' + res.status + '）');
            var err = new Error(message);
            err.status = res.status;
            err.code = payload && payload.code;
            throw err;
        }
        return payload ? payload.data : null;
    }

    window.api = {
        request: request,
        upload: upload,
        get: function (path, opts) {
            return request(path, Object.assign({}, opts, { method: 'GET' }));
        },
        postForm: function (path, form, opts) {
            return request(path, Object.assign({}, opts, { method: 'POST', form: form }));
        },
        del: function (path, opts) {
            return request(path, Object.assign({}, opts, { method: 'DELETE' }));
        }
    };
})();
