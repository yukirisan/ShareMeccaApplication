// パスワード表示・非表示の切り替え
(function () {
    'use strict';

    function togglePassword(input, button) {
        const visible = input.type === 'password';
        const label = visible ? 'パスワードを隠す' : 'パスワードを表示';
        input.type = visible ? 'text' : 'password';
        button.setAttribute('aria-pressed', String(visible));
        button.setAttribute('aria-label', label);
        button.title = label;
    }

    function initializePasswordToggle() {
        document.querySelectorAll('.toggle-password[aria-controls]').forEach(button => {
            const input = document.getElementById(button.getAttribute('aria-controls'));
            if (input) {
                button.addEventListener('click', () => togglePassword(input, button));
            }
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initializePasswordToggle, { once: true });
    } else {
        initializePasswordToggle();
    }
})();