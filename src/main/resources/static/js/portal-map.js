(() => {
    'use strict';
    const valid=(lat,lng)=>Number.isFinite(lat)&&Number.isFinite(lng)&&Math.abs(lat)<=90&&Math.abs(lng)<=180;
    const makeMap=(id)=>{
        if(typeof L==='undefined')return null;
        const map=L.map(id).setView([36.2,138.2],5);
        L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png',{
            maxZoom:19,attribution:'&copy; OpenStreetMap contributors'
        }).addTo(map);return map;
    };
    const pinIcon=(color)=>L.divIcon({
        className:'map-pin-icon',
        html:`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 42" width="32" height="42" aria-hidden="true"><path d="M16 1C7.7 1 1 7.7 1 16c0 11.2 15 25 15 25s15-13.8 15-25C31 7.7 24.3 1 16 1z" fill="${color}" stroke="#fff" stroke-width="2"/><circle cx="16" cy="16" r="5" fill="#fff"/></svg>`,
        iconSize:[32,42],
        iconAnchor:[16,42],
        popupAnchor:[0,-38]
    });
    const fit=(map,points)=>{if(map&&points.length)map.fitBounds(L.latLngBounds(points),{padding:[25,25],maxZoom:15});};
    if(document.getElementById('detail-map')){
        const map=makeMap('detail-map'),points=[];
        document.querySelectorAll('.coordinates li[data-lat]').forEach(row=>{
            const lat=Number(row.dataset.lat),lng=Number(row.dataset.lng);
            if(map&&valid(lat,lng)){points.push([lat,lng]);L.marker([lat,lng],{icon:pinIcon('#1769aa')}).addTo(map);}
        });fit(map,points);
        if(!map)document.getElementById('detail-map').textContent='地図を読み込めません。下の座標とGoogleマップへのリンクをご利用ください。';
    }
    const fields=document.getElementById('new-coordinates');
    if(fields){
        const map=makeMap('location-map'),points=[];
        const previews=map?L.layerGroup().addTo(map):null;
        const redraw=()=>{
            if(!previews)return;previews.clearLayers();
            fields.querySelectorAll('.coordinate-row').forEach(row=>{
                const a=row.querySelector('[name="latitudes"]').value,b=row.querySelector('[name="longitudes"]').value;
                const lat=Number(a),lng=Number(b);
                if(a.trim()&&b.trim()&&valid(lat,lng)){
                    const marker=L.marker([lat,lng],{
                        icon:pinIcon('#d7447b'),
                        draggable:true,
                        bubblingMouseEvents:false,
                        title:'ドラッグして位置を調整'
                    }).addTo(previews);
                    marker.on('dragend',()=>{
                        const position=marker.getLatLng();
                        row.querySelector('[name="latitudes"]').value=position.lat.toFixed(7);
                        row.querySelector('[name="longitudes"]').value=position.lng.toFixed(7);
                        redraw();
                        document.getElementById('map-message').textContent='ピンの位置を調整しました。保存すると反映されます。';
                    });
                }
            });
        };
        const addRow=(lat='',lng='')=>{
            const row=document.createElement('div');row.className='coordinate-row';
            for(const [label,name,value,max] of [['緯度','latitudes',lat,90],['経度','longitudes',lng,180]]){
                const wrap=document.createElement('label');wrap.textContent=label;
                const input=document.createElement('input');input.type='number';input.name=name;input.value=value;
                input.min=-max;input.max=max;input.step='0.0000001';wrap.append(input);row.append(wrap);
            }
            const selection = document.createElement('input');
            selection.type = 'checkbox';
            selection.className = 'coordinate-selection';
            selection.checked = true;
            selection.setAttribute('aria-label', 'この座標を聖地の位置に含める');
            row.append(selection);
            fields.append(row);
            return row;
        };
        document.getElementById('add-coordinate').addEventListener('click',()=>addRow());
        fields.addEventListener('change', event => {
            if (event.target.matches('.coordinate-selection') && !event.target.checked) {
                event.target.closest('.coordinate-row').remove();
                document.getElementById('add-coordinate').focus();
                redraw();
            }
        });
        fields.addEventListener('input',redraw);
        document.querySelectorAll('input[name="locationIds"]').forEach(input=>{
            const lat=Number(input.dataset.lat),lng=Number(input.dataset.lng);
            if(!map||!valid(lat,lng))return;
            const marker = L.marker([lat, lng], {
                icon: pinIcon(input.checked ? '#15703c' : '#1769aa'),
                bubblingMouseEvents: false
            }).addTo(map);
            const row = input.closest('.check-option');
            const updateSelection = () => {
                row.hidden = !input.checked;
                marker.setIcon(pinIcon(input.checked ? '#15703c' : '#1769aa'));
            };
            input.addEventListener('change', () => {
                updateSelection();
                if (!input.checked) document.getElementById('location-map').focus();
            });
            marker.on('click', event => {
                if (event.originalEvent) L.DomEvent.stopPropagation(event.originalEvent);
                input.checked = !input.checked;
                updateSelection();
            });
            updateSelection();
            if (input.checked) points.push([lat, lng]);
        });
        const addressInput=document.getElementById('address-input');
        const postalCodeInput=document.getElementById('postal-code-input');
        const addressButton=document.getElementById('address-search-button');
        const addressMessage=document.getElementById('address-message');
        const searchAddress=async()=>{
            const address=addressInput.value.trim();
            const postalCode=postalCodeInput.value.trim();
            if(!address&&!postalCode){
                addressMessage.textContent='住所・施設名または郵便番号を入力してください。';
                addressInput.focus();
                return;
            }
            addressButton.disabled=true;
            addressButton.textContent='検索中...';
            addressMessage.textContent='場所を検索しています。';
            try{
                const params=new URLSearchParams({q:address,postalCode});
                const response=await fetch(`/api/geocode?${params}`,{
                    headers:{Accept:'application/json'},
                    credentials:'same-origin'
                });
                if(!response.ok)throw Error('geocoding failed');
                const results=await response.json();
                if(!results.found){
                    addressMessage.textContent=results.message||'場所が見つかりませんでした。';
                    return;
                }
                const lat=Number(results.latitude),lng=Number(results.longitude);
                if(!valid(lat,lng)){
                    addressMessage.textContent='有効な位置を取得できませんでした。';
                    return;
                }
                const latText=lat.toFixed(7),lngText=lng.toFixed(7);
                let blank=[...fields.querySelectorAll('.coordinate-row')].find(row=>{
                    const latValue=row.querySelector('[name="latitudes"]').value;
                    const lngValue=row.querySelector('[name="longitudes"]').value;
                    return !latValue.trim()&&!lngValue.trim();
                });
                if(!blank)blank=addRow();
                blank.querySelector('[name="latitudes"]').value=latText;
                blank.querySelector('[name="longitudes"]').value=lngText;
                redraw();
                if(map){
                    map.setView([lat,lng],18);
                    addressMessage.textContent=`検索結果を反映しました。ピンをドラッグして位置を調整できます：${results.displayName||address||postalCode}`;
                }else{
                    addressMessage.textContent='座標欄に反映しました。地図を表示できない場合はこの座標を保存できます。';
                }
            }catch(error){
                console.error(error);
                addressMessage.textContent='住所を検索できませんでした。しばらく待ってから再試行してください。';
            }finally{
                addressButton.disabled=false;
                addressButton.textContent='場所を検索';
            }
        };
        if(addressInput&&postalCodeInput&&addressButton&&addressMessage){
            addressButton.addEventListener('click',searchAddress);
            const submitSearchOnEnter=event=>{
                if(event.key==='Enter'){
                    event.preventDefault();
                    searchAddress();
                }
            };
            addressInput.addEventListener('keydown',submitSearchOnEnter);
            postalCodeInput.addEventListener('keydown',submitSearchOnEnter);
        }
        if(map){fit(map,points);map.on('click',event=>{
            const lat=event.latlng.lat.toFixed(7),lng=event.latlng.wrap().lng.toFixed(7);
            let blank=[...fields.querySelectorAll('.coordinate-row')].find(r=>!r.querySelector('[name="latitudes"]').value&&!r.querySelector('[name="longitudes"]').value);
            if(!blank)blank=addRow();blank.querySelector('[name="latitudes"]').value=lat;blank.querySelector('[name="longitudes"]').value=lng;redraw();
            document.getElementById('map-message').textContent='新しい場所を追加しました。保存すると登録されます。';
        });}else document.getElementById('map-message').textContent='地図を読み込めませんでした。一覧から場所を選ぶか、座標欄に入力できます。';
        redraw();
    }
    const publicMap=document.getElementById('public-map');
    if(publicMap){
        const map=makeMap('public-map'),message=document.getElementById('map-message');
        if(!map){message.textContent='地図を読み込めませんでした。キーワード検索をご利用ください。';return;}
        fetch(publicMap.dataset.url,{headers:{Accept:'application/json'}}).then(response=>{
            if(!response.ok)throw Error('API error');return response.json();
        }).then(places=>{
            if(!Array.isArray(places))throw Error('invalid data');
            // 同じ座標の聖地を1つのピンにまとめる。
            const locations = new Map();
            for (const place of places) {
                const latitude = Number(place.latitude);
                const longitude = Number(place.longitude);
                if (!valid(latitude, longitude)) continue;

                const key = `${latitude},${longitude}`;
                if (!locations.has(key)) {
                    locations.set(key, { point: [latitude, longitude], places: [] });
                }
                locations.get(key).places.push(place);
            }

            const points = [];
            for (const location of locations.values()) {
                points.push(location.point);
                const popup = document.createElement('div');
                const sharedLocation = location.places.length > 1;
                if (sharedLocation) {
                    const heading = document.createElement('h2');
                    heading.className = 'place-map-popup__heading';
                    heading.textContent = `この地点の聖地（${location.places.length}件）`;
                    popup.append(heading);
                }

                const list = document.createElement('ul');
                list.className = 'place-map-popup__list';
                for (const place of location.places) {
                    const item = document.createElement('li');
                    const link = document.createElement('a');
                    link.className = 'place-map-popup__link';
                    link.textContent = place.title;
                    link.href = publicMap.dataset.detailBase + encodeURIComponent(place.id);
                    item.append(link);
                    list.append(item);
                }
                popup.append(list);
                const markerOptions = sharedLocation
                    ? { radius: 10, color: '#2f6757', fillOpacity: 0.65 }
                    : { radius: 8 };
                L.circleMarker(location.point, markerOptions).addTo(map)
                    .bindPopup(popup, { className: 'place-map-popup', maxHeight: 240, minWidth: 0 });
            }
            fit(map, points);
            message.textContent = points.length
                ? 'ピンをクリックして聖地を選べます。'
                : 'まだ場所が登録されていません。';
        }).catch(error=>{console.error(error);message.textContent='聖地を読み込めませんでした。再読み込みしてください。';});
    }
})();
