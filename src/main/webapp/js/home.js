(function () {
    'use strict';
    (async function () {
        try {
            var me = await initHeader();
            document.getElementById('welcome').textContent = '你好，' + me.displayName;
        } catch (err) {
            // 401 时 api.js 已跳登录页
        }
    })();
})();
