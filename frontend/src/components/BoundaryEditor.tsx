import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useEffect, useRef, useState } from 'react';

import { Button } from './ui/button';
import { drawBoundary, presetBoundary, type PresetShape } from '../lib/boundary';
import type { GameBoundary, GeoPoint } from '../types';

const SIZE_MIN = 50;
const SIZE_MAX = 4500;
const SIZE_DEFAULT = 300;
const FALLBACK_CENTER: L.LatLngTuple = [ 53.2745, -9.0490]; // Erye Square coords

const SHAPES: {shape: PresetShape | null; label: string }[] = [
    { shape: null, label: 'None' },
    { shape: 'CIRCLE', label: 'Circle' },
    { shape: 'SQUARE', label: 'Square' },
    { shape: 'TRIANGLE', label: 'Triangle'},
];

type Props = {
    value: GameBoundary | null;
    onChange: (boundary: GameBoundary | null) => void;
    disabled?: boolean;
}

export function BoundaryEditor({ value, onChange, disabled }: Props) {
    const containerRef = useRef<HTMLDivElement>(null);
    const mapRef = useRef<L.Map | null>(null);
    const layerRef = useRef<L.LayerGroup | null>(null);

    // which preset is active, its size, and where its middle is
    const [shape, setShape] = useState<PresetShape | null>(value?.type === 'CIRCLE' ? 'CIRCLE' : null);
    const [size, setSize] = useState(value?.type === 'CIRCLE' ? value.radiusMeters : SIZE_DEFAULT);
    const [center, setCenter] = useState<GeoPoint | null>(value?.type === 'CIRCLE' ? value.center : null);

    //create the map
    useEffect(() => {
        if (!containerRef.current) return;
        const map = L.map(containerRef.current, { center: FALLBACK_CENTER, zoom: 15, scrollWheelZoom: false });
        // Openstreetmap credit
        L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
            maxZoom: 19,
            attribution: '&copy; OpenStreetMap contributors',
        }).addTo(map);
        const layer = L.layerGroup().addTo(map);
        mapRef.current = map;
        layerRef.current = layer;

        // start on the saved area if there is one, otherwise use hosts location
        const shown = drawBoundary(layer, value);
        if (shown) {
            map.fitBounds(shown.getBounds(), { padding: [20, 20]});
        }
        else map.locate({ setView: true, maxZoom: 16 });

        return () => {
            map.remove();
            mapRef.current = null;
            layerRef.current = null;
        };
    }, []);

    //redraw when boundary changes
    useEffect(() => {
        if (layerRef.current) {
            drawBoundary(layerRef.current, value);
        }
    }, [value]);

    function pickShape(next: PresetShape | null) {
        setShape(next);
        if (next === null) {
            onChange(null);
            return;
        }
        const map = mapRef.current;
        if (!map) return;
        const mid = map.getCenter();
        const nextCenter = { lat:mid.lat, lng:mid.lng};
        setCenter(nextCenter);
        onChange(presetBoundary(next, nextCenter, size));
    }

    function changeSize(nextSize: number) {
        setSize(nextSize);
        if (shape && center){
            onChange(presetBoundary(shape, center, nextSize));
        }
    }


    return (
        <div className="flex flex-col gap-3">
            <span className="text-sm font-bold text-ink">Play area</span>

            <div className="flex flex-wrap gap-2">
                {SHAPES.map(option => (
                    <Button key={option.label}
                        type="button"
                        size="sm"
                        variant={shape === option.shape ? 'default' : 'outline'}
                        disabled={disabled}
                        onClick={() => pickShape(option.shape)}
                    > {option.label}</Button>
                ))}
            </div>
            
            <div ref={containerRef} className="isolate h-60 w-full overflow-hidden rounded-lg md:h-80" />
            
            <label className="flex flex-col gap-1 text-sm text-ink-3">
                <span>
                    Size: <span className="font-mono tabular-nums">{size} m</span> from the middle to the edge
                </span>
                <input
                    type="range"
                    min={SIZE_MIN}
                    max={SIZE_MAX}
                    step={50}
                    value={size}
                    disabled={disabled || shape === null}
                    onChange={e => changeSize(Number(e.target.value))} />
            </label>

            <p className="text-sm text-ink-3"> Move the map to where you want to play, then pick a shape.</p>
        </div>
    );
}
