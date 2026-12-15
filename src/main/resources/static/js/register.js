(() => {
    'use strict';

    const password = document.getElementById("password");
    const passwordConfirm = document.getElementById("passwordConfirm");
    const registerForm = document.getElementById("registerForm");
    const passwordError = document.getElementById("passwordError");

    function bindPasswordToggle(input, button) {
        button.addEventListener("click", function () {
            const showPassword = input.type === "password";
            input.type = showPassword ? "text" : "password";
            button.querySelector(".eye-open").hidden = !showPassword;
            button.querySelector(".eye-closed").hidden = showPassword;
            button.setAttribute("aria-label", showPassword ? "パスワードを隠す" : "パスワードを表示");
            button.setAttribute("aria-pressed", String(showPassword));
            button.title = showPassword ? "パスワードを隠す" : "パスワードを表示";
        });
    }

    bindPasswordToggle(
        password,
        document.getElementById("togglePassword")
    );

    bindPasswordToggle(
        passwordConfirm,
        document.getElementById("togglePasswordConfirm")
    );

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