const password = document.getElementById("registeredPassword");
const toggleButton = document.getElementById("toggleRegisteredPassword");

if (password && toggleButton) {
    const eyeIcons = toggleButton.querySelectorAll("svg");

    toggleButton.addEventListener("click", function () {
        const showPassword = password.type === "password";
        password.type = showPassword ? "text" : "password";
        toggleButton.setAttribute("aria-pressed", String(showPassword));
        toggleButton.setAttribute(
            "aria-label",
            showPassword ? "パスワードを隠す" : "パスワードを表示"
        );
        toggleButton.title = showPassword
            ? "パスワードを隠す"
            : "パスワードを表示";
        eyeIcons[0].hidden = showPassword;
        eyeIcons[1].hidden = !showPassword;
    });
}
