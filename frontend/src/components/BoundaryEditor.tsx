import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useEffect, useRef, useState } from 'react';

import { Button } from './ui/button';
import { drawBoundary, presetBoundary, validateBoundary, type PresetShape } from '../lib/boundary';
import type { GameBoundary, GeoPoint } from '../types';

const SIZE_MIN = 50;
const SIZE_MAX = 4500;
const SIZE_DEFAULT = 300;
const FALLBACK_CENTER: L.LatLngTuple = [ 53.2745, -9.0490]; // Erye Square coords

// Mode for button selected: preset, custom or null.
type Mode = PresetShape | 'CUSTOM' | null;

const SHAPES: {shape: Mode; label: string }[] = [
    { shape: null, label: 'None' },
    { shape: 'CIRCLE', label: 'Circle' },
    { shape: 'SQUARE', label: 'Square' },
    { shape: 'TRIANGLE', label: 'Triangle'},
    { shape: 'CUSTOM', label: 'Custom' },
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

    // Selected button, slider size and preset centre, from current boundary.
    const [shape, setShape] = useState<Mode>(
        value?.type === 'CIRCLE' ? 'CIRCLE' :
        value?.type === 'POLYGON' ? 'CUSTOM' : null);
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
        if (layerRef.current) {         //shape turns on corner dots
            drawBoundary(layerRef.current, value, shape === 'CUSTOM');
        }
    }, [value, shape]);



    // In custom mode, tapping the screen adds a point.
    useEffect(() => {
        const map = mapRef.current;
        if (!map || shape !== 'CUSTOM' || disabled) return;

        // called on every tap
        // e.latlng gives coords directly.
        // uses points list so far or new list
        // adds new one and passes new boundary up through onChange
        function addPoint(e:L.LeafletMouseEvent) {
            const points = value?.type === 'POLYGON' ? value.points : [];
            onChange({ type: 'POLYGON', points: [...points,
                 { lat: e.latlng.lat, lng: e.latlng.lng }]});
        }

        // Leaflet starts listening
        map.on('click', addPoint);
        // removes old listener
        return () => {
            map.off('click', addPoint);
        };
    }, [shape, value, onChange, disabled]);

    // Undo: Removes last added corner
    function undo() {
        if(value?.type !== 'POLYGON' || value.points.length === 0) return;
        const points = value.points.slice(0,-1);
        onChange(points.length > 0 ? { type: 'POLYGON', points } : null);
    }

    // Clears all points 
    function clear() {
        onChange(null);
    }

    const pointCount = value?.type === 'POLYGON' ? value.points.length : 0;
    const problem = validateBoundary(value);


    function pickShape(next: Mode) {
        setShape(next);
        if (next === null) {
            onChange(null);
            return;
        }
        // Custom starts as empty
        if (next === 'CUSTOM') {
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

    // Slider function
    function changeSize(nextSize: number) {
        setSize(nextSize);
        if (shape && shape !== 'CUSTOM' && center){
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
            
            {/* crosshair */}
            <div className="relative">
                <div ref={containerRef} className="isolate h-60 w-full overflow-hidden rounded-lg md:h-80" />
                    {shape !== 'CUSTOM' && (
                        <div className="pointer-events-none absolute inset-0 z-10 flex items-center justify-center" aria-hidden="true">
                            <svg width="24" height="24" viewBox="0 0 24 24">
                                <path d="M12 2v7M12 15v7M2 12h7M15 12h7" stroke="#403f3d" strokeWidth="2" strokeLinecap="round" />
                            </svg>
                        </div>
                    )}
            </div>

                {shape === 'CUSTOM' && (
                    <div className="flex flex-wrap items-center gap-2">
                        <Button type="button" size="sm" variant="outline" disabled={disabled || pointCount === 0}
                        onClick={undo}>
                            Undo
                        </Button>
                        <Button type="button" size="sm" variant="outline" disabled={disabled || pointCount === 0}
                        onClick={clear}>
                            Clear
                        </Button>
                        <span className="text-sm text-ink-3">{pointCount} / 30 points</span>
                    </div>
                )}

                {shape !== 'CUSTOM' && (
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
                )}
                <p className="text-sm text-ink-3">
                    {shape === 'CUSTOM'
                        ? 'Tap the map to add corners, going around the edge of the play area in order.'
                        : 'Move the map to where you want to play, then pick a shape.'}
                </p>
                {/* error message displayed*/}
                {shape === 'CUSTOM' && pointCount > 0 && problem && (
                    <p className="text-sm text-red-600">{problem}</p>
                )}
        </div>
    );
}
