// ログイン画面のパスワード表示・非表示
(function () {
    'use strict';

    function togglePassword(input, button) {
        const eyeOpen = button.querySelector('.eye-open');
        const eyeClosed = button.querySelector('.eye-closed');

        if (input.type === 'password') {
            input.type = 'text';
            eyeOpen.hidden = false;
            eyeClosed.hidden = true;
            button.setAttribute('aria-label', 'パスワードを隠す');
            button.setAttribute('aria-pressed', 'true');
            button.title = 'パスワードを隠す';
        } else {
            input.type = 'password';
            eyeOpen.hidden = true;
            eyeClosed.hidden = false;
            button.setAttribute('aria-label', 'パスワードを表示');
            button.setAttribute('aria-pressed', 'false');
            button.title = 'パスワードを表示';
        }
    }

    function initializePasswordToggle() {
        const password = document.getElementById('password');
        const toggleButton = document.getElementById('togglePassword');

        if (!password || !toggleButton) {
            return;
        }

        toggleButton.addEventListener('click', function () {
            togglePassword(password, toggleButton);
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initializePasswordToggle, { once: true });
    } else {
        initializePasswordToggle();
    }
})();