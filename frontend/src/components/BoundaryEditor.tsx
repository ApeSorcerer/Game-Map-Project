import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useEffect, useId, useRef, useState } from 'react';

import { PencilIcon, ZoneIcon } from './icons';
import { PlayAreaEditor } from './PlayAreaEditor';
import { Button } from './ui/button';
import { describeBoundary, drawBoundary } from '../lib/boundary';
import type { GameBoundary } from '../types';

type Props = {
    value: GameBoundary | null;
    onChange: (boundary: GameBoundary | null) => void;
    disabled?: boolean;
}

/**
 * The play area in the lobby settings: a preview and buttons. Drawing happens in a full-screen
 * editor, since a map inside a scrolling form fights the scroll on a phone.
 */
export function BoundaryEditor({ value, onChange, disabled }: Props) {
    const labelId = useId();
    const summaryId = useId();
    const [editing, setEditing] = useState(false);
    const editButtonRef = useRef<HTMLButtonElement>(null);

    function close() {
        setEditing(false);
        // after the editor has gone and the page is no longer inert
        requestAnimationFrame(() => editButtonRef.current?.focus());
    }

    return (
        <div role="group" aria-labelledby={labelId} aria-describedby={summaryId} className="flex flex-col gap-2">
            <span id={labelId} className="text-base font-bold text-ink-2">Play area</span>

            {value ? (
                <BoundaryPreview boundary={value} onOpen={disabled ? undefined : () => setEditing(true)} />
            ) : (
                <div className="flex h-28 flex-col items-center justify-center gap-1 rounded-control border-2 border-dashed border-rule-strong bg-sunken px-4 text-center">
                    <ZoneIcon className="size-6 text-ink-3" />
                    <span className="text-sm font-bold text-ink-2">No play area</span>
                </div>
            )}

            <p id={summaryId} className="text-sm text-ink-3">
                {value
                    ? `${describeBoundary(value)}.`
                    : 'Players can go anywhere. Draw one to use the storm.'}
            </p>

            <div className="flex flex-wrap gap-2">
                <Button ref={editButtonRef} type="button" variant="secondary" size="sm" disabled={disabled} onClick={() => setEditing(true)}>
                    <PencilIcon />
                    {value ? 'Edit play area' : 'Draw play area'}
                </Button>
                {value && (
                    <Button type="button" variant="ghost" size="sm" disabled={disabled} onClick={() => onChange(null)}>
                        Remove
                    </Button>
                )}
            </div>

            {editing && (
                <PlayAreaEditor
                    initial={value}
                    onCancel={close}
                    onDone={boundary => {
                        onChange(boundary);
                        close();
                    }}
                />
            )}
        </div>
    );
}

// A still map of the area. It doesn't pan or zoom, so scrolling the form over it still scrolls.
function BoundaryPreview({ boundary, onOpen }: { boundary: GameBoundary; onOpen?: () => void }) {
    const containerRef = useRef<HTMLDivElement>(null);
    const mapRef = useRef<L.Map | null>(null);
    const layerRef = useRef<L.LayerGroup | null>(null);

    useEffect(() => {
        if (!containerRef.current) return;
        const map = L.map(containerRef.current, {
            // a map without a view doesn't place layers, and a circle has no bounds until it's placed;
            // the area's own bounds replace this straight away
            center: [0, 0],
            zoom: 2,
            zoomControl: false,
            dragging: false,
            touchZoom: false,
            scrollWheelZoom: false,
            doubleClickZoom: false,
            boxZoom: false,
            keyboard: false,
        });
        L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
            maxZoom: 19,
            attribution: '&copy; OpenStreetMap contributors',
        }).addTo(map);
        layerRef.current = L.layerGroup().addTo(map);
        mapRef.current = map;
        return () => {
            map.remove();
            mapRef.current = null;
            layerRef.current = null;
        };
    }, []);

    useEffect(() => {
        const map = mapRef.current;
        const layer = layerRef.current;
        if (!map || !layer) return;
        const shape = drawBoundary(layer, boundary);
        if (shape) map.fitBounds(shape.getBounds(), { padding: [16, 16], animate: false });
    }, [boundary]);

    return (
        <div
            ref={containerRef}
            onClick={onOpen}
            className="game-map isolate h-44 w-full overflow-hidden rounded-control border border-rule md:h-56"
            style={{ cursor: onOpen ? 'pointer' : undefined }}
        />
    );
}
