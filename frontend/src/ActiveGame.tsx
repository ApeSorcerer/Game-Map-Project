import L from 'leaflet';
import { useEffect, useRef } from 'react';
import 'leaflet/dist/leaflet.css';

function ActiveGame() {
    const mapRef = useRef<HTMLDivElement>(null);

    useEffect(() => {
        if (!mapRef.current) return;

        const map = L.map(mapRef.current, {
            center: [0, 0],
            zoom: 2
        });

        L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
            maxZoom: 19,
            attribution: '© OpenStreetMap contributors'
        }).addTo(map);

        let userMarker: L.Marker | undefined;
        let accuracyCircle: L.Circle | undefined;
        let firstLoad = true;

        if ('geolocation' in navigator) {
            navigator.geolocation.watchPosition(
                (pos) => {
                    const { latitude: lat, longitude: lng, accuracy } = pos.coords;
                    if (!userMarker || !accuracyCircle) {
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

        return () => {
            map.remove();
        };
    }, []);

    return (
        <div
            ref={mapRef}
            style={{ height: '600px', width: '100%' }}
        />
    );
}

export default ActiveGame;