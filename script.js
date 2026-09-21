
const map = L.map('map', {
    center: [0,0],
    zoom: 2
})//puts leaflet map into map div

L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19,
    attribution: '© OpenStreetMap contributors' //DO NOT REMOVE - we need this otherwise breaks copyright = plagiarism
}).addTo(map);

let userMarker;
let accuracyCircle;
let firstLoad = true;

if ('geolocation' in navigator) {
    navigator.geolocation.watchPosition(
        (pos) => {
            const { latitude: lat, longitude: lng, accuracy } = pos.coords;
            if (!userMarker) {
                userMarker = L.marker([lat, lng])
                    .addTo(map)
                    .bindPopup("You are here");

                accuracyCircle = L.circle([lat, lng], {
                    radius: accuracy,
                    color: '#3388ff',
                    fillOpacity: 0.15
                }).addTo(map);
            } else {
                userMarker.setLatLng([lat, lng]);
                accuracyCircle.setLatLng([lat, lng]);
                accuracyCircle.setRadius(accuracy);
            }

            if (firstLoad) {
                map.setView([lat, lng], 16);
                firstLoad = false;
            }
        },
        (err) => console.error(err.message),
        { enableHighAccuracy: true }
    );
    } else {
        alert("Geolocation is not supported by your browser.");
    }
