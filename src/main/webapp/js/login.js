(function () {
    'use strict';
    var form = document.getElementById('loginForm');
    var errorBox = document.getElementById('loginError');
    var button = document.getElementById('loginButton');

    document.querySelectorAll('.demo-item').forEach(function (item) {
        item.addEventListener('click', function () {
            document.getElementById('username').value = item.getAttribute('data-u');
            document.getElementById('password').value = item.getAttribute('data-p');
            errorBox.hidden = true;
        });
    });

    form.addEventListener('submit', async function (event) {
        event.preventDefault();
        errorBox.hidden = true;
        errorBox.textContent = '';

        var username = document.getElementById('username').value.trim();
        var password = document.getElementById('password').value;
        if (!username || !password) {
            showError('请输入用户名和密码');
            return;
        }

        button.disabled = true;
        button.textContent = '登录中…';
        try {
            var me = await api.postForm('sessions', { username: username, password: password }, { redirectOn401: false });
            var dest = 'home.html';
            if (me && me.role === 'STUDENT') dest = 'student.html';
            else if (me && me.role === 'TECHNICIAN') dest = 'technician.html';
            else if (me && me.role === 'ADMIN') dest = 'admin.html';
            else if (me && me.role === 'DORM_MANAGER') dest = 'admin.html';
            window.location.href = dest;
        } catch (err) {
            showError(err.message || '登录失败，请重试');
        } finally {
            button.disabled = false;
            button.textContent = '登录';
        }
    });

    function showError(message) {
        errorBox.textContent = message;
        errorBox.hidden = false;
    }
})();
