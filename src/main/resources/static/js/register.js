(() => {
    'use strict';

    const password = document.getElementById("password");
    const passwordConfirm = document.getElementById("passwordConfirm");
    const registerForm = document.getElementById("registerForm");
    const passwordError = document.getElementById("passwordError");

    // フォーム送信時にパスワードの一致を確認する
    registerForm.addEventListener("submit", function (event) {
        if (password.value !== passwordConfirm.value) {
            event.preventDefault();
            passwordError.textContent = "パスワードが一致しません。";
            passwordError.classList.add("has-error");
            passwordConfirm.focus();
        } else {
            passwordError.textContent = "";
            passwordError.classList.remove("has-error");
        }
    });
})();