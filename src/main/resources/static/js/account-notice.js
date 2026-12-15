(() => {
    const notice = document.querySelector("form[data-account-notice]");
    if (!notice) return;

    const dismiss = async () => {
        if (notice.dataset.accountNotice === "redirect") {
            notice.requestSubmit();
            return;
        }

        notice.hidden = true;
        try {
            await fetch(notice.action, {
                method: "POST",
                body: new URLSearchParams(new FormData(notice)),
                redirect: "manual"
            });
        } catch (error) {
            console.error("完了通知を消去できませんでした。", error);
        }
    };

    const startTimer = () => {
        window.setTimeout(dismiss, 3000);
    };

    if (document.hidden) {
        document.addEventListener("visibilitychange", startTimer, { once: true });
    } else {
        startTimer();
    }
})();
