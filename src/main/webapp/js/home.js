(function () {
    'use strict';
    var ROLE_TEXT = { STUDENT: '学生', TECHNICIAN: '维修工', ADMIN: '管理员' };

    async function init() {
        try {
            var me = await api.get('sessions/current');
            document.getElementById('who').textContent = me.displayName + '（' + me.username + '）';
            document.getElementById('roleBadge').textContent = ROLE_TEXT[me.role] || me.role;
            document.getElementById('welcome').textContent = '你好，' + me.displayName;
        } catch (err) {
            // 401 时 api.js 已跳回登录页
        }
    }

    document.getElementById('logoutButton').addEventListener('click', async function () {
        try {
            await api.del('sessions/current');
        } catch (err) {
            // 已退出会话时也回到登录页
        }
        window.location.href = 'index.html';
    });

    init();
})();
