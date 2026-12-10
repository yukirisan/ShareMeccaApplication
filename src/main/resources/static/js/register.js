(() => {
    'use strict';

    const password = document.getElementById("password");
    const passwordConfirm = document.getElementById("passwordConfirm");
    const registerForm = document.getElementById("registerForm");
    const passwordError = document.getElementById("passwordError");

    // パスワードの表示・非表示を切り替える
    function bindPasswordToggle(input, button) {
        button.addEventListener("click", function () {
            const showPassword = input.type === "password";
            input.type = showPassword ? "text" : "password";
            button.textContent = showPassword ? "非表示" : "表示";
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