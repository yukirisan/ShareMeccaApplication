// ログイン画面のパスワード表示・非表示
(() => {
    'use strict';

    function initializePasswordToggle() {
        const password = document.getElementById('password');
        const toggleButton = document.getElementById('togglePassword');

        if (!password || !toggleButton) return;

        toggleButton.addEventListener('click', () => {
            const showPassword = password.type === 'password';
            password.type = showPassword ? 'text' : 'password';
            toggleButton.textContent = showPassword ? '非表示' : '表示';
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initializePasswordToggle, { once: true });
    } else {
        initializePasswordToggle();
    }
})();