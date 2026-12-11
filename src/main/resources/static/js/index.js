// トップ画面
// ・おすすめの聖地を、「ピックアップ」と「聖地スポットのカード」に出す
// ・新しく登録された聖地を、「マップを作ろう」の箱に出す

const spotList = document.getElementById("slider");
const newSpots = document.getElementById("newSpots");
const isLoggedIn = document.body.dataset.loggedIn === "true";   // ログインしているか


// ===== 1. おすすめの聖地 =====

// 道具：聖地1つ分のカードを作る
function makeSpotCard(place) {
    const card = document.createElement("article");
    card.className = "spot-card";

    // 写真：あれば写真、なければ📍
    if (place.photoUrl) {
        const img = document.createElement("img");
        img.src = place.photoUrl;
        img.alt = "聖地の写真";
        img.className = "spot-photo";
        card.appendChild(img);
    } else {
        const noPhoto = document.createElement("div");
        noPhoto.className = "spot-photo";
        noPhoto.textContent = "📍";
        card.appendChild(noPhoto);
    }

    const body = document.createElement("div");
    body.className = "spot-body";

    // 投稿した人
    if (place.userName) {
        const by = document.createElement("p");
        by.className = "spot-by";
        by.textContent = "投稿：" + place.userName;
        body.appendChild(by);
    }

    // 聖地名（ないときはメモを出す）
    const title = document.createElement("h3");
    title.className = "spot-title";
    title.textContent = place.title || place.comment || "聖地";
    body.appendChild(title);

    // メモ
    if (place.comment) {
        const memo = document.createElement("p");
        memo.className = "spot-memo";
        memo.textContent = place.comment;
        body.appendChild(memo);
    }

    // カードの下：行きたい（ログイン中だけ）・詳細
    const foot = document.createElement("div");
    foot.className = "spot-foot";

    if (isLoggedIn) {
        // 行きたいリストに入れるフォーム（HomeController の POST /wishlist に送る）
        const form = document.createElement("form");
        form.method = "post";
        form.action = "/wishlist";

        const hidden = document.createElement("input");
        hidden.type = "hidden";
        hidden.name = "sacredPlaceId";
        hidden.value = place.id;
        form.appendChild(hidden);

        const wantButton = document.createElement("button");
        wantButton.type = "submit";
        wantButton.className = "want-button";
        wantButton.textContent = "♡ 行きたい";
        form.appendChild(wantButton);

        foot.appendChild(form);
    }

    const detail = document.createElement("a");
    detail.className = "detail-link";
    detail.href = "/mapView?id=" + place.id;
    detail.textContent = "詳細 →";
    foot.appendChild(detail);

    body.appendChild(foot);
    card.appendChild(body);
    return card;
}


// 道具：ヒーローの写真とピックアップに、聖地を出す
function showPickUp(places) {
    const first = places[0];

    // 大きい写真・小さい写真（写真があるときだけ入れかえる）
    if (first.photoUrl) {
        document.getElementById("collageMain").style.backgroundImage = "url('" + first.photoUrl + "')";
    }
    if (places.length > 1 && places[1].photoUrl) {
        document.getElementById("collageSub").style.backgroundImage = "url('" + places[1].photoUrl + "')";
    }

    // ピックアップのカード
    document.getElementById("pickTitle").textContent = first.title || first.comment || "聖地";
    if (first.userName) {
        document.getElementById("pickBy").textContent = "投稿：" + first.userName;
    }
    const pickUp = document.getElementById("pickUp");
    pickUp.href = "/mapView?id=" + first.id;
    pickUp.hidden = false;
}


// おすすめの聖地をもらって、表示する
fetch("/api/homepage/featured")
    .then(function(response) {
        return response.json();
    })
    .then(function(places) {
        spotList.innerHTML = "";   // 「読み込み中…」を消す

        // 1件もないとき
        if (places.length === 0) {
            spotList.innerHTML = '<p class="empty">まだ聖地が登録されていません</p>';
            return;
        }

        showPickUp(places);

        // 最大4件まで、カードを作る
        for (let i = 0; i < places.length && i < 4; i++) {
            spotList.appendChild(makeSpotCard(places[i]));
        }
    })
    .catch(function() {
        spotList.innerHTML = '<p class="empty">読み込めませんでした</p>';
    });


// ===== 2. 新しく登録された聖地（マップを作ろうの箱） =====

// 道具：聖地1つ分のリンクを作る
function makeNewSpot(place) {
    const link = document.createElement("a");
    link.href = "/mapView?id=" + place.id;
    link.textContent = "📍 " + (place.title || "聖地");
    return link;
}

// 登録された聖地を全部もらって、新しい順に3つ出す
fetch("/api/sacred-places")
    .then(function(response) {
        return response.json();
    })
    .then(function(places) {
        const addLink = newSpots.querySelector(".add");   // 「＋ 聖地を追加」はとっておく
        newSpots.innerHTML = "";

        // 1件もないとき
        if (places.length === 0) {
            const none = document.createElement("span");
            none.textContent = "まだ聖地がありません";
            newSpots.appendChild(none);
            newSpots.appendChild(addLink);
            return;
        }

        // id が大きい順（＝新しい順）にならべる
        places.sort(function(a, b) {
            return b.id - a.id;
        });

        // 3つまで出す
        for (let i = 0; i < places.length && i < 3; i++) {
            newSpots.appendChild(makeNewSpot(places[i]));
        }

        newSpots.appendChild(addLink);   // 最後に「＋ 聖地を追加」
    })
    .catch(function() {
        newSpots.firstElementChild.textContent = "読み込めませんでした";
    });