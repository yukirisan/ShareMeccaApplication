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
    const fit=(map,points)=>{if(map&&points.length)map.fitBounds(L.latLngBounds(points),{padding:[25,25],maxZoom:15});};
    if(document.getElementById('detail-map')){
        const map=makeMap('detail-map'),points=[];
        document.querySelectorAll('.coordinates li[data-lat]').forEach(row=>{
            const lat=Number(row.dataset.lat),lng=Number(row.dataset.lng);
            if(map&&valid(lat,lng)){points.push([lat,lng]);L.circleMarker([lat,lng],{radius:9}).addTo(map);}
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
                if(a.trim()&&b.trim()&&valid(lat,lng))L.circleMarker([lat,lng],{radius:10,color:'#d7447b',interactive:false}).addTo(previews);
            });
        };
        const addRow=(lat='',lng='')=>{
            const row=document.createElement('div');row.className='coordinate-row';
            for(const [label,name,value,max] of [['緯度','latitudes',lat,90],['経度','longitudes',lng,180]]){
                const wrap=document.createElement('label');wrap.textContent=label;
                const input=document.createElement('input');input.type='number';input.name=name;input.value=value;
                input.min=-max;input.max=max;input.step='0.0000001';wrap.append(input);row.append(wrap);
            }
            const button=document.createElement('button');button.type='button';button.className='remove-coordinate secondary';button.textContent='除去';row.append(button);fields.append(row);return row;
        };
        document.getElementById('add-coordinate').addEventListener('click',()=>addRow());
        fields.addEventListener('click',event=>{if(event.target.closest('.remove-coordinate')){event.target.closest('.coordinate-row').remove();redraw();}});
        fields.addEventListener('input',redraw);
        document.querySelectorAll('input[name="locationIds"]').forEach(input=>{
            const lat=Number(input.dataset.lat),lng=Number(input.dataset.lng);
            if(!map||!valid(lat,lng))return;
            const marker=L.circleMarker([lat,lng],{radius:8,bubblingMouseEvents:false}).addTo(map);
            const paint=()=>marker.setStyle({color:input.checked?'#15703c':'#1769aa',fillOpacity:input.checked?.9:.3});
            input.addEventListener('change',paint);marker.on('click',event=>{
                if(event.originalEvent)L.DomEvent.stopPropagation(event.originalEvent);
                input.checked=!input.checked;paint();
            });paint();if(input.checked)points.push([lat,lng]);
        });
        if(map){fit(map,points);map.on('click',event=>{
            const lat=event.latlng.lat.toFixed(7),lng=event.latlng.wrap().lng.toFixed(7);
            let blank=[...fields.querySelectorAll('.coordinate-row')].find(r=>!r.querySelector('[name="latitudes"]').value&&!r.querySelector('[name="longitudes"]').value);
            if(!blank)blank=addRow();blank.querySelector('[name="latitudes"]').value=lat;blank.querySelector('[name="longitudes"]').value=lng;redraw();
            document.getElementById('map-message').textContent='新しい場所を追加しました。保存すると登録されます。';
        });}else document.getElementById('map-message').textContent='地図を読み込めませんでした。座標欄から入力できます。';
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
            const points=[];
            places.forEach(p=>{
                const lat=Number(p.latitude),lng=Number(p.longitude);if(!valid(lat,lng))return;points.push([lat,lng]);
                const popup=document.createElement('div'),title=document.createElement('strong'),link=document.createElement('a');
                title.textContent=p.title;link.textContent='聖地の詳細を見る';link.href=publicMap.dataset.detailBase+encodeURIComponent(p.id);
                popup.append(title,document.createElement('br'),link);
                L.circleMarker([lat,lng],{radius:8}).addTo(map).bindPopup(popup);
            });fit(map,points);message.textContent=points.length?'ピンをクリックして詳細を確認できます。':'まだ場所が登録されていません。';
        }).catch(error=>{console.error(error);message.textContent='聖地を読み込めませんでした。再読み込みしてください。';});
    }
})();
