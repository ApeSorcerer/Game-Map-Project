import L from 'leaflet';
import 'leaflet/dist/leaflet.css';
import { useEffect, useId, useReducer, useRef, useState, type ReactNode } from 'react';
import { createPortal } from 'react-dom';

import {
    CircleShapeIcon,
    CloseIcon,
    CrosshairIcon,
    PencilIcon,
    PolygonIcon,
    SquareShapeIcon,
    TrashIcon,
    TriangleShapeIcon,
    UndoIcon,
} from './icons';
import { Button } from './ui/button';
import { errorMessage, playAreaFromStroke } from '../api';
import {
    boundaryCenter,
    boundaryReach,
    describeBoundary,
    metersBetween,
    moveBoundary,
    offsetBetween,
    offsetPoint,
    presetAt,
    type PresetShape,
    transformBoundary,
    wrapBoundary,
} from '../lib/boundary';
import { usePlayAreaCheck } from '../lib/usePlayAreaCheck';
import { cn } from '../lib/utils';
import type { GameBoundary, GeoPoint } from '../types';

const FALLBACK_CENTER: L.LatLngTuple = [53.2745, -9.049]; // Eyre Square
// a new preset fills this share of the smaller side of what's on screen
const PRESET_SHARE = 0.3;
// freehand points closer than this on screen add nothing but work
const STROKE_STEP_PX = 4;
// the most points the server takes for a stroke; a longer one is thinned evenly
const STROKE_POINTS_MAX = 1500;
// an edge shorter than this on screen gets no + handle, which would sit on top of its corners
const ADD_HANDLE_MIN_EDGE_PX = 80;
// the size handle sits this much further out than the furthest corner, clear of it
const TRANSFORM_HANDLE_GAP = 1.25;
// where the size-and-turn handle may sit, as compass bearings in degrees: the first with room on screen
const TRANSFORM_BEARINGS = [90, 270, 0, 180, 45, 135, 225, 315];
// how far inside the map's edge a handle must be to count as on screen
const ON_SCREEN_MARGIN_PX = 28;
// how far a handle keeps from the map's buttons
const CONTROLS_GAP_PX = 8;
// the size a shape is kept on screen at least, however short the map
const MIN_SHAPE_PX = 150;
// what the map is called for screen readers; corners mode adds what Enter does
const MAP_LABEL = 'Map. Arrow keys move it.';

// how far one arrow key press moves a handle, and with Shift held
const NUDGE_M = 5;
const NUDGE_FAR_M = 25;
const ARROWS: Record<string, [north: number, east: number]> = {
    ArrowUp: [1, 0],
    ArrowDown: [-1, 0],
    ArrowLeft: [0, -1],
    ArrowRight: [0, 1],
};
// one arrow key press on the size handle: grow or shrink by this share, or turn by this much
const SCALE_STEP = 0.05;
const SCALE_STEP_FAR = 0.2;
const TURN_STEP = (5 * Math.PI) / 180;
const TURN_STEP_FAR = (15 * Math.PI) / 180;

// edit: drag handles; draw: freehand outline; corners: each tap on the map adds a corner
type Tool = 'edit' | 'draw' | 'corners';
type Snapshot = { draft: GameBoundary | null; tool: Tool };
// Which handle a keyboard user was moving; handles are rebuilt after every change, so focus goes back to it.
type HandleId = 'move' | 'radius' | 'transform' | `corner ${number}`;

type Props = {
    initial: GameBoundary | null;
    onDone: (boundary: GameBoundary | null) => void;
    onCancel: () => void;
};

function token(name: string, fallback: string): string {
    return getComputedStyle(document.documentElement).getPropertyValue(name).trim() || fallback;
}

const toLatLng = (p: GeoPoint): L.LatLngTuple => [p.lat, p.lng];
// longitudes can be past ±180 here, on a copy of the world; commit() moves the whole shape back
const toPoint = (l: L.LatLng): GeoPoint => ({ lat: l.lat, lng: l.lng });

// Leaflet counts a press that moves 3 px as a drag; a finger wobbles more than that on a tap.
// A mouse doesn't, and small drags with it are meant.
const tapSlopPx = (pointerType: string) => (pointerType === 'mouse' ? 3 : 10);

function thinStroke(points: GeoPoint[]): GeoPoint[] {
    if (points.length <= STROKE_POINTS_MAX) return points;
    const last = points.length - 1;
    return Array.from({ length: STROKE_POINTS_MAX }, (_, i) => points[Math.round((i * last) / (STROKE_POINTS_MAX - 1))]);
}

type Box = { left: number; top: number; right: number; bottom: number };

// Where the map's buttons are, in map pixels, with a gap around each: locate at the top left (marked
// data-map-control), zoom and the attribution at the bottom right. Measured, as their size and room vary.
function controlBoxes(map: L.Map): Box[] {
    const container = map.getContainer();
    const origin = container.getBoundingClientRect();
    const buttons = [
        ...container.querySelectorAll('.leaflet-control-zoom, .leaflet-control-attribution'),
        ...(container.parentElement?.querySelectorAll('[data-map-control]') ?? []),
    ];
    return buttons.map(element => {
        const r = element.getBoundingClientRect();
        return {
            left: r.left - origin.left - CONTROLS_GAP_PX,
            top: r.top - origin.top - CONTROLS_GAP_PX,
            right: r.right - origin.left + CONTROLS_GAP_PX,
            bottom: r.bottom - origin.top + CONTROLS_GAP_PX,
        };
    });
}

const inBox = (p: L.Point, box: Box) => p.x > box.left && p.x < box.right && p.y > box.top && p.y < box.bottom;

// the larger side, on screen, of the box around a shape
function shapeSizePx(map: L.Map, boundary: GameBoundary): number {
    const middle = boundaryCenter(boundary);
    const reach = boundaryReach(boundary);
    const a = map.latLngToContainerPoint(toLatLng(offsetPoint(middle, reach, -reach)));
    const b = map.latLngToContainerPoint(toLatLng(offsetPoint(middle, -reach, reach)));
    return Math.max(Math.abs(b.x - a.x), Math.abs(b.y - a.y));
}

// Pans just enough to bring a point inside the map's edges, then, if it's under a button, out from under
// it the shortest way that stays inside. Leaflet's panInside would also round a half-step zoom from
// showWithRoom to a whole one, which can push the rest of the shape off screen.
function bringIntoView(map: L.Map, at: L.LatLng) {
    // A pan still running (an arrow key on the map just before Tab) would carry the handle back off
    // afterwards. Leaflet's public stop() would also round a half-step zoom; its _stop() only halts the pan.
    (map as unknown as { _stop(): void })._stop();
    const size = map.getSize();
    const p = map.latLngToContainerPoint(at);
    const margin = Math.min(ON_SCREEN_MARGIN_PX, size.x / 4, size.y / 4);
    const clamp = (v: number, max: number) => Math.min(max - margin, Math.max(margin, v));
    // where the point should end up
    const to = L.point(clamp(p.x, size.x), clamp(p.y, size.y));
    const box = controlBoxes(map).find(b => inBox(to, b));
    if (box) {
        const ways = [
            L.point(box.left, to.y), L.point(box.right, to.y), L.point(to.x, box.top), L.point(to.x, box.bottom),
        ].filter(q => q.x >= margin && q.x <= size.x - margin && q.y >= margin && q.y <= size.y - margin);
        const nearest = ways.sort((a, b) => a.distanceTo(to) - b.distanceTo(to))[0];
        if (nearest) {
            to.x = nearest.x;
            to.y = nearest.y;
        }
    }
    // panBy moves the view, so the point moves the other way. Not animated: Tab pressed again while a
    // pan is still moving would start the next one from the wrong place.
    if (to.x !== p.x || to.y !== p.y) map.panBy([p.x - to.x, p.y - to.y], { animate: false });
}

// Where the size-and-turn handle goes on a compass bearing: beyond the corner furthest from the middle.
function transformHandleAt(boundary: GameBoundary, bearing: number): L.LatLngTuple {
    const reach = boundaryReach(boundary) * TRANSFORM_HANDLE_GAP;
    const radians = (bearing * Math.PI) / 180;
    return toLatLng(offsetPoint(boundaryCenter(boundary), reach * Math.cos(radians), reach * Math.sin(radians)));
}

// Whether a handle at this point can be grabbed: inside the map's edge and not under its buttons.
// `boxes` can be passed in when checking many points at once, to measure the buttons only once.
function handleFits(map: L.Map, at: L.LatLngTuple, boxes = controlBoxes(map)): boolean {
    const size = map.getSize();
    const p = map.latLngToContainerPoint(at);
    return p.x >= ON_SCREEN_MARGIN_PX && p.y >= ON_SCREEN_MARGIN_PX
        && p.x <= size.x - ON_SCREEN_MARGIN_PX && p.y <= size.y - ON_SCREEN_MARGIN_PX
        && !boxes.some(box => inBox(p, box));
}

// whether every handle of the shape can be grabbed where the map is now
function handlesFit(map: L.Map, boundary: GameBoundary): boolean {
    const middle = boundaryCenter(boundary);
    const handles = boundary.type === 'CIRCLE'
        ? [middle, offsetPoint(middle, 0, boundary.radiusMeters)]
        : [...boundary.points, middle];
    const boxes = controlBoxes(map);
    if (!handles.every(h => handleFits(map, toLatLng(h), boxes))) return false;
    // the size-and-turn handle needs one side with room
    return boundary.type === 'CIRCLE' || TRANSFORM_BEARINGS.some(bearing => handleFits(map, transformHandleAt(boundary, bearing), boxes));
}

// After drawing, a shape traced to the edge of a phone screen has handles off it or under the map's
// buttons. Centre it, and zoom out half a step at a time only as far as that takes; never in. Done
// once the panel below the map has its new height, and with half steps only for this, so the zoom
// buttons still land on whole levels where the map's labels are sharp.
// `done` runs after, every time: the handles were placed for the view before, and need placing again.
function showWithRoom(map: L.Map, boundary: GameBoundary, done: () => void) {
    requestAnimationFrame(() => {
        if (!map.getContainer().isConnected) return;
        map.invalidateSize();
        if (handlesFit(map, boundary)) return done();
        const snap = map.options.zoomSnap;
        map.options.zoomSnap = 0.5;
        const middle = toLatLng(boundaryCenter(boundary));
        let zoom = map.getZoom();
        map.setView(middle, zoom, { animate: false });
        // As far as it takes: an area put together corner by corner close in can be several levels out.
        // But not past where the shape gets too small to work on: on a map too short for every handle
        // to fit, it would otherwise go on out to the whole world.
        while (!handlesFit(map, boundary) && zoom > map.getMinZoom() && shapeSizePx(map, boundary) >= MIN_SHAPE_PX) {
            zoom -= 0.5;
            map.setView(middle, zoom, { animate: false });
        }
        map.options.zoomSnap = snap;
        done();
    });
}

const svg = (paths: string) =>
    `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${paths}</svg>`;

// What each handle shows: a small dot inside a big transparent touch target (44 px), so fingers can grab it.
const HANDLE_HTML = {
    corner: '<span class="pa-dot"></span>',
    'corner-selected': '<span class="pa-dot pa-dot-selected"></span>',
    'corner-first': '<span class="pa-dot pa-dot-first"></span>',
    add: '<span class="pa-add">+</span>',
    radius: '<span class="pa-dot pa-dot-radius"></span>',
    transform: `<span class="pa-transform">${svg('<path d="M20 12a8 8 0 1 1-2.3-5.7"/><path d="M20 4v4h-4"/>')}</span>`,
    move: `<span class="pa-move">${svg('<path d="M12 3v18M3 12h18M12 3 9.5 5.5M12 3l2.5 2.5M12 21l-2.5-2.5M12 21l2.5-2.5M3 12l2.5-2.5M3 12l2.5 2.5M21 12l-2.5-2.5M21 12l-2.5 2.5"/>')}</span>`,
};

/**
 * Full-screen map for drawing the play area: freehand, corner by corner, or from a shape, then
 * reshaped by dragging corners and moved anywhere. Nothing reaches the lobby until Done.
 */
export function PlayAreaEditor({ initial, onDone, onCancel }: Props) {
    const titleId = useId();
    const hintId = useId();
    const containerRef = useRef<HTMLDivElement>(null);
    const mapRef = useRef<L.Map | null>(null);
    const shapeLayerRef = useRef<L.LayerGroup | null>(null);
    const handleLayerRef = useRef<L.LayerGroup | null>(null);
    const doneRef = useRef<HTMLButtonElement>(null);
    const dialogRef = useRef<HTMLDivElement>(null);
    // what the last press on the map was made with, to tell taps from drags
    const pointerTypeRef = useRef('touch');
    // whether a position fix should centre the map: only until the host starts looking around themselves
    const followRef = useRef(initial === null);
    // set just before a change that rebuilds the handles, read once they are rebuilt
    const refocusRef = useRef<HandleId | null>(null);
    // the handle that has keyboard focus, so it can get it back when the handles are placed again
    const focusedHandleRef = useRef<HandleId | null>(null);
    // a handle is being dragged; placing the handles again then would drop the drag
    const draggingRef = useRef(false);

    const [draft, setDraft] = useState<GameBoundary | null>(initial);
    const [tool, setTool] = useState<Tool>('edit');
    const [history, setHistory] = useState<Snapshot[]>([]);
    // the corner picked for deleting
    const [selected, setSelected] = useState<number | null>(null);
    // a one-off message, e.g. after a scribble too small to be a play area
    const [notice, setNotice] = useState<string | null>(null);
    // with no area yet the map opens on the host's position, so it starts out looking for it
    const [locating, setLocating] = useState(initial === null);
    // Draws the shape and its handles again: after a tap on a handle, which is put back where it was,
    // and after the view changes, which changes where the handles fit.
    const [redraws, redraw] = useReducer((n: number) => n + 1, 0);

    const corners = draft?.type === 'POLYGON' ? draft.points.length : 0;
    // the server's rules; corners being tapped in aren't a shape until there are three
    const check = usePlayAreaCheck(draft && !(tool === 'corners' && corners < 3) ? draft : null);
    const problem = check.state === 'checked' ? check.problem : null;
    // Only a shape is ever checked, so Done stays off with nothing drawn, which would remove the area;
    // the lobby's Remove button is for that.
    const canFinish = tool !== 'draw' && check.state === 'checked' && !problem;
    const canDeleteCorner = draft?.type === 'POLYGON' && selected !== null && draft.points.length > 3;

    // after the view changes: place the handles again, keeping keyboard focus where it was
    function redrawKeepingFocus() {
        if (document.activeElement?.closest('.pa-handle')) refocusRef.current = focusedHandleRef.current;
        redraw();
    }

    function commit(next: GameBoundary | null, nextTool: Tool = tool, keepSelection = false) {
        setHistory(h => [...h, { draft, tool }]);
        setDraft(next && wrapBoundary(next));
        setTool(nextTool);
        if (!keepSelection) setSelected(null);
        setNotice(null);
        followRef.current = false;
    }

    function undo() {
        const last = history.at(-1);
        if (!last) return;
        setHistory(h => h.slice(0, -1));
        setDraft(last.draft);
        setTool(last.tool);
        setSelected(null);
        setNotice(null);
    }

    function deleteCorner() {
        if (canDeleteCorner) commit({ type: 'POLYGON', points: draft.points.filter((_, i) => i !== selected) });
    }

    function placePreset(shape: PresetShape) {
        const map = mapRef.current;
        if (!map) return;
        const bounds = map.getBounds();
        const corner = toPoint(bounds.getNorthWest());
        const wide = metersBetween(corner, toPoint(bounds.getNorthEast()));
        const tall = metersBetween(corner, toPoint(bounds.getSouthWest()));
        commit(presetAt(shape, toPoint(bounds.getCenter()), PRESET_SHARE * Math.min(wide, tall)), 'edit');
    }

    // only offered with three corners or more
    function finishCorners() {
        setTool('edit');
        setSelected(null);
        // e.g. "Corner 4 placed", which is about corners mode
        setNotice(null);
        // corners tapped right at the screen's edge would leave handles under the buttons
        if (mapRef.current && draft) showWithRoom(mapRef.current, draft, redrawKeepingFocus);
    }

    function locate() {
        setLocating(true);
        followRef.current = true;
        mapRef.current?.locate({ enableHighAccuracy: true });
    }

    // the latest handlers, for map and keyboard listeners registered once
    const actions = useRef({ undo, deleteCorner, onCancel, commit, finishCorners, redrawKeepingFocus });
    useEffect(() => {
        actions.current = { undo, deleteCorner, onCancel, commit, finishCorners, redrawKeepingFocus };
    });

    // the map, made once; the page behind can't scroll while the editor covers it
    useEffect(() => {
        if (!containerRef.current) return;
        // worldCopyJump brings the view back from Leaflet's sideways copies of the world
        // trackResize off: the ResizeObserver below handles every size change, window ones included,
        // and Leaflet's own window listener would pan under a handle being dragged
        const map = L.map(containerRef.current, { center: FALLBACK_CENTER, zoom: 15, zoomControl: false, worldCopyJump: true, trackResize: false });
        L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
            maxZoom: 19,
            attribution: '&copy; OpenStreetMap contributors',
        }).addTo(map);
        L.control.zoom({ position: 'bottomright' }).addTo(map);
        shapeLayerRef.current = L.layerGroup().addTo(map);
        const meLayer = L.layerGroup().addTo(map);
        handleLayerRef.current = L.layerGroup().addTo(map);
        mapRef.current = map;
        const container = map.getContainer();
        // ends the listeners below when the map goes
        const listeners = new AbortController();
        const { signal } = listeners;

        // which + handles fit depends on the zoom
        map.on('zoomend', () => actions.current.redrawKeepingFocus());
        // A one-off position request can't be cancelled, and Leaflet's own check that the map still
        // exists passes when React makes a new map in the same container, so the handlers check.
        map.on('locationfound', (e: L.LocationEvent) => {
            if (signal.aborted) return;
            setLocating(false);
            if (followRef.current) map.setView(e.latlng, Math.max(map.getZoom(), 16));
            followRef.current = false;
            meLayer.clearLayers();
            L.circleMarker(e.latlng, {
                radius: 7,
                color: '#fff',
                weight: 3,
                fillColor: token('--color-beacon', '#1a6bdb'),
                fillOpacity: 1,
                interactive: false,
            }).addTo(meLayer);
        });
        map.on('locationerror', () => {
            if (signal.aborted) return;
            setLocating(false);
            setNotice("Couldn't find your location. Move the map by hand instead.");
        });

        // open on the saved area, otherwise on the host so they can look around from there
        if (initial) {
            const shape = initial.type === 'CIRCLE'
                ? L.circle(toLatLng(initial.center), { radius: initial.radiusMeters })
                : L.polygon(initial.points.map(toLatLng));
            // a circle has no bounds until it's on a map
            shape.addTo(map);
            // with room around it for the size-and-turn handle, which sits beyond the furthest corner;
            // not animated, since closing mid-animation leaves Leaflet finishing it on a removed map
            map.fitBounds(shape.getBounds().pad((TRANSFORM_HANDLE_GAP - 1) * 1.2), { padding: [32, 32], animate: false });
            shape.remove();
        } else {
            map.locate();
        }
        // a host who has started panning or zooming keeps their view when the position arrives
        const stopFollowing = () => {
            followRef.current = false;
        };
        container.addEventListener('pointerdown', stopFollowing, { signal });
        container.addEventListener('wheel', stopFollowing, { passive: true, signal });
        container.addEventListener('pointerdown', e => {
            pointerTypeRef.current = e.pointerType;
        }, { capture: true, signal });
        // Leaflet makes the map focusable for its arrow keys, but gives it no role or name; as an
        // application, screen readers pass the arrow keys to it rather than reading on
        container.setAttribute('role', 'application');
        container.setAttribute('aria-roledescription', 'map');
        container.setAttribute('aria-label', MAP_LABEL);
        // The map's height changes with the panel below it (a different tool, a message), and Leaflet
        // only measures on its own; out of date, its middle isn't the crosshair's and taps land off.
        // The middle stays put, so a corner just placed at the crosshair stays under it. The handles are
        // placed again too: which side the size-and-turn one goes on depends on the size.
        let lastSize = '';
        const resized = new ResizeObserver(entries => {
            const box = entries[0].contentRect;
            const size = `${Math.round(box.width)}x${Math.round(box.height)}`;
            if (size === lastSize) return;
            lastSize = size;
            // A drag that's under way ends in a commit, which places the handles again anyway. Until then
            // the map's contents stay put, so the dragged handle stays under the finger.
            if (draggingRef.current) {
                map.invalidateSize({ pan: false });
                return;
            }
            map.invalidateSize();
            actions.current.redrawKeepingFocus();
        });
        resized.observe(container);

        const overflow = document.body.style.overflow;
        document.body.style.overflow = 'hidden';
        // the editor is portalled outside the app, so making the app inert keeps focus and taps in here
        const app = document.getElementById('root');
        app?.setAttribute('inert', '');
        // nothing to finish yet means Done is disabled and can't take focus
        if (doneRef.current && !doneRef.current.disabled) doneRef.current.focus();
        else dialogRef.current?.focus();
        return () => {
            listeners.abort();
            document.body.style.overflow = overflow;
            app?.removeAttribute('inert');
            resized.disconnect();
            map.stopLocate();
            mapRef.current = null;
            // Leaflet finishes a zoom animation on a timer, which fails on a removed map; let it finish
            if ((map as unknown as { _animatingZoom?: boolean })._animatingZoom) map.once('zoomend', () => map.remove());
            else map.remove();
        };
        // initial is only where to open the map
        // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    // keyboard: Escape cancels, Ctrl+Z undoes, Delete removes the picked corner
    useEffect(() => {
        function onKey(e: KeyboardEvent) {
            if (e.key === 'Escape') actions.current.onCancel();
            else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'z') {
                e.preventDefault();
                actions.current.undo();
            } else if ((e.key === 'Delete' || e.key === 'Backspace') && !(e.target instanceof HTMLInputElement)) {
                actions.current.deleteCorner();
            }
        }
        window.addEventListener('keydown', onKey);
        return () => window.removeEventListener('keydown', onKey);
    }, []);

    // The shape and its handles. Dragging moves the drawn shape directly; letting go commits it,
    // which redraws everything from the new draft.
    useEffect(() => {
        const map = mapRef.current;
        const shapeLayer = shapeLayerRef.current;
        const handleLayer = handleLayerRef.current;
        if (!map || !shapeLayer || !handleLayer) return;
        shapeLayer.clearLayers();
        handleLayer.clearLayers();
        // no handle left to be dragging
        draggingRef.current = false;
        if (!draft) return;

        // coloured by the effect below, which follows the server's verdict
        const style: L.PathOptions = { weight: 3, fillOpacity: 0.12, interactive: false };
        const closed = draft.type === 'CIRCLE' || draft.points.length >= 3;
        const outline = draft.type === 'CIRCLE'
            ? L.circle(toLatLng(draft.center), { ...style, radius: draft.radiusMeters })
            : closed
                ? L.polygon(draft.points.map(toLatLng), style)
                : L.polyline(draft.points.map(toLatLng), { ...style, dashArray: '6 8' });
        outline.addTo(shapeLayer);
        if (tool === 'draw') return;
        // what a drag shows until it's let go; the shape is always of the same type as the draft
        const preview = (shape: GameBoundary) => shape.type === 'CIRCLE'
            ? (outline as L.Circle).setLatLng(toLatLng(shape.center)).setRadius(shape.radiusMeters)
            : (outline as L.Polyline).setLatLngs(shape.points.map(toLatLng));

        // Keyboard: Tab reaches each handle, the arrow keys nudge it (Shift for further), Enter picks a
        // corner or adds one at a +.
        const refocus = refocusRef.current;
        refocusRef.current = null;
        const addHandle = (
            at: L.LatLngTuple,
            kind: keyof typeof HANDLE_HTML,
            title: string,
            label: string,
            id: HandleId | null,
            nudge?: (north: number, east: number) => void,
        ) => {
            const icon = L.divIcon({ className: 'pa-handle', html: HANDLE_HTML[kind], iconSize: [44, 44], iconAnchor: [22, 22] });
            // Leaflet would also pan the map to a handle as it takes focus, even when pressed at the screen's
            // edge, which moves it from under the finger; the focus listener below pans for keyboard focus instead.
            const marker = L.marker(at, { icon, draggable: true, autoPanOnFocus: false, title }).addTo(handleLayer);
            marker.on('dragstart', () => {
                draggingRef.current = true;
            });
            marker.on('dragend', () => {
                draggingRef.current = false;
            });
            const element = marker.getElement()!;
            element.setAttribute('role', 'button');
            element.setAttribute('aria-label', label);
            // a handle reached with Tab is brought into view
            element.addEventListener('focus', () => {
                focusedHandleRef.current = id;
                // Focusing a handle off the edge makes the browser scroll the map's clipped box to show it.
                // Leaflet resets that, but only on the next scroll event, after this handler has measured.
                map.getContainer().scrollTo(0, 0);
                if (element.matches(':focus-visible')) bringIntoView(map, marker.getLatLng());
            });
            element.addEventListener('keydown', e => {
                const arrow = ARROWS[e.key];
                const press = e.key === 'Enter' || e.key === ' ';
                if (!press && !(arrow && nudge)) return;
                e.preventDefault();
                // the map would pan on the same keys
                e.stopPropagation();
                if (press) {
                    marker.fire('click');
                    return;
                }
                const step = e.shiftKey ? NUDGE_FAR_M : NUDGE_M;
                refocusRef.current = id;
                nudge!(arrow[0] * step, arrow[1] * step);
            });
            if (id && id === refocus) element.focus({ preventScroll: true });
            return marker;
        };

        // Dragging a handle reshapes the drawn shape; letting go commits it. A handle let go within a
        // finger's wobble of where it started was tapped, not dragged.
        const dragShape = (marker: L.Marker, shapeAt: (at: GeoPoint) => GameBoundary, onTap: () => void = redraw) => {
            const shape = () => shapeAt(toPoint(marker.getLatLng()));
            marker.on('drag', () => preview(shape()));
            marker.on('dragend', e => (e.distance < tapSlopPx(pointerTypeRef.current) ? onTap() : actions.current.commit(shape())));
        };

        if (draft.type === 'CIRCLE') {
            const edgeOf = (center: GeoPoint) => toLatLng(offsetPoint(center, 0, draft.radiusMeters));
            const radius = addHandle(
                edgeOf(draft.center), 'radius', 'Drag to resize', 'Circle size: arrow keys make it bigger or smaller', 'radius',
                (north, east) => actions.current.commit({ ...draft, radiusMeters: Math.max(1, draft.radiusMeters + north + east) }),
            );
            const move = addHandle(
                toLatLng(draft.center), 'move', 'Drag to move', 'Move the circle with the arrow keys', 'move',
                (north, east) => actions.current.commit({ ...draft, center: offsetPoint(draft.center, north, east) }),
            );
            // never through the middle; anything else the server judges, and says when it's too small or big
            dragShape(radius, at => ({ ...draft, radiusMeters: Math.max(1, Math.round(metersBetween(draft.center, at))) }));
            dragShape(move, at => ({ ...draft, center: at }));
            move.on('drag', () => radius.setLatLng(edgeOf(toPoint(move.getLatLng()))));
            return;
        }

        const points = draft.points;
        // the + and middle handles, hidden while a corner or a + is dragged
        const extras: L.Marker[] = [];
        const hideExtras = () => extras.forEach(m => m.setOpacity(0));
        const hideAllBut = (keep: L.Marker) => () => handleLayer.eachLayer(layer => {
            if (layer !== keep) (layer as L.Marker).setOpacity(0);
        });

        points.forEach((p, i) => {
            const finishes = tool === 'corners' && i === 0 && closed;
            const corner = addHandle(
                toLatLng(p),
                i === selected ? 'corner-selected' : finishes ? 'corner-first' : 'corner',
                finishes ? 'Tap to finish' : 'Drag to move this corner, tap to pick it',
                `Corner ${i + 1} of ${points.length}${i === selected ? ', picked' : ''}: arrow keys move it, Enter picks it`,
                `corner ${i}`,
                (north, east) => actions.current.commit(
                    { type: 'POLYGON', points: points.map((q, j) => (j === i ? offsetPoint(q, north, east) : q)) },
                    tool,
                    true,
                ),
            );
            // above the + and middle handles
            corner.setZIndexOffset(1000);
            corner.on('dragstart', hideExtras);
            dragShape(corner, at => ({ type: 'POLYGON', points: points.map((q, j) => (j === i ? at : q)) }), () => {
                redraw();
                corner.fire('click');
            });
            corner.on('click', () => {
                // focus comes back to this corner only if the click did something to redraw it
                if (!finishes && tool !== 'edit') return;
                refocusRef.current = `corner ${i}`;
                if (finishes) actions.current.finishCorners();
                else setSelected(current => (current === i ? null : i));
            });
        });

        if (tool !== 'edit' || !closed) return;

        // a "+" halfway along each edge: tap it to add a corner there, or drag it to add and place one
        points.forEach((a, i) => {
            const b = points[(i + 1) % points.length];
            if (map.latLngToContainerPoint(toLatLng(a)).distanceTo(map.latLngToContainerPoint(toLatLng(b))) < ADD_HANDLE_MIN_EDGE_PX) return;
            const middle = { lat: (a.lat + b.lat) / 2, lng: (a.lng + b.lng) / 2 };
            const withCorner = (at: GeoPoint): GameBoundary => ({ type: 'POLYGON', points: [...points.slice(0, i + 1), at, ...points.slice(i + 1)] });
            const adder = addHandle(
                toLatLng(middle), 'add', 'Add a corner here', `Add a corner between corners ${i + 1} and ${((i + 1) % points.length) + 1}`, null,
            );
            extras.push(adder);
            adder.on('dragstart', hideExtras);
            dragShape(adder, withCorner, () => adder.fire('click'));
            adder.on('click', () => {
                refocusRef.current = `corner ${i + 1}`;
                actions.current.commit(withCorner(middle));
            });
        });

        // the whole shape moves with the handle in its middle
        const center = boundaryCenter(draft);
        const move = addHandle(
            toLatLng(center), 'move', 'Drag to move the play area', 'Move the play area with the arrow keys', 'move',
            (north, east) => actions.current.commit(moveBoundary(draft, offsetPoint(center, north, east))),
        );
        extras.push(move);
        move.on('dragstart', hideAllBut(move));
        dragShape(move, at => moveBoundary(draft, at));

        // Size and turn: a handle beyond the furthest corner. Dragging it away from the middle makes the
        // shape bigger, towards the middle smaller, and around the middle turns it.
        const reach = boundaryReach(draft) * TRANSFORM_HANDLE_GAP;
        // on the first side with room on screen, so it isn't off the edge of a phone
        const startBearing = TRANSFORM_BEARINGS.find(bearing => handleFits(map, transformHandleAt(draft, bearing))) ?? TRANSFORM_BEARINGS[0];
        const transform = addHandle(
            transformHandleAt(draft, startBearing),
            'transform',
            'Drag to resize or turn the play area',
            'Size and turn: up and down arrows make the play area bigger or smaller, left and right turn it',
            'transform',
            (north, east) => {
                // a nudge is NUDGE_M, or NUDGE_FAR_M with Shift held
                const far = Math.abs(north + east) > NUDGE_M;
                const scale = north === 0 ? 1 : 1 + Math.sign(north) * (far ? SCALE_STEP_FAR : SCALE_STEP);
                const radians = east === 0 ? 0 : Math.sign(east) * (far ? TURN_STEP_FAR : TURN_STEP);
                actions.current.commit(transformBoundary(draft, scale, radians));
            },
        );
        transform.on('dragstart', hideAllBut(transform));
        dragShape(transform, at => {
            // how far out from the middle, and how far round from where it started
            const { north, east } = offsetBetween(center, at);
            return transformBoundary(draft, Math.hypot(north, east) / reach, Math.atan2(east, north) - (startBearing * Math.PI) / 180);
        });
    }, [draft, tool, selected, redraws]);

    // Red while the server says the shape won't save. Its answer comes after the change it's about, so this
    // restyles the shape in place, after every render so a rebuilt shape is coloured too: rebuilding the
    // handles would take keyboard focus off the one in use.
    useEffect(() => {
        const color = problem ? token('--color-alarm', '#d3261f') : token('--color-course', '#b0207a');
        shapeLayerRef.current?.eachLayer(layer => (layer as L.Path).setStyle({ color, fillColor: color }));
    });

    // A swapped tool panel or a redraw can remove the focused control; focus then goes back to the
    // dialog rather than to the page behind it.
    useEffect(() => {
        if (!document.activeElement || document.activeElement === document.body) dialogRef.current?.focus({ preventScroll: true });
    });

    // Corners: each tap on the map is the next corner. Taps are read from the pointer rather than
    // Leaflet's click, which a finger moving 3 px turns into a tiny pan instead.
    useEffect(() => {
        const map = mapRef.current;
        if (!map || tool !== 'corners') return;
        const container = map.getContainer();
        const points = draft?.type === 'POLYGON' ? draft.points : [];
        const addCorner = (at: L.LatLng) => actions.current.commit({ type: 'POLYGON', points: [...points, toPoint(at)] });
        let down: { id: number; x: number; y: number } | null = null;
        const onDown = (e: PointerEvent) => {
            // a second finger is a pinch
            down = down || !e.isPrimary ? null : { id: e.pointerId, x: e.clientX, y: e.clientY };
        };
        // a press held still as long as the host likes is still a tap; moving is what makes it a pan
        const onUp = (e: PointerEvent) => {
            const start = down;
            down = null;
            if (!start || start.id !== e.pointerId) return;
            if (Math.hypot(e.clientX - start.x, e.clientY - start.y) >= tapSlopPx(e.pointerType)) return;
            if ((e.target as Element).closest('.pa-handle, .leaflet-control')) return;
            addCorner(map.mouseEventToLatLng(e));
        };
        // keyboard: the arrow keys pan the focused map, Enter puts a corner at its middle (the crosshair)
        const onKey = (e: KeyboardEvent) => {
            if (e.target !== container || (e.key !== 'Enter' && e.key !== ' ')) return;
            e.preventDefault();
            addCorner(map.getCenter());
            // nothing on screen says so to someone who can't see the map
            const placed = points.length + 1;
            setNotice(`Corner ${placed} placed.${placed >= 3 ? ' Finish shape is ready, or keep adding corners.' : ''}`);
        };
        const listeners = new AbortController();
        const { signal } = listeners;
        container.addEventListener('pointerdown', onDown, { signal });
        container.addEventListener('pointerup', onUp, { signal });
        container.addEventListener('pointercancel', () => {
            down = null;
        }, { signal });
        container.addEventListener('keydown', onKey, { signal });
        container.classList.add('pa-corners');
        container.setAttribute('aria-label', 'Map. Arrow keys move it, Enter puts a corner at its middle.');
        container.style.cursor = 'crosshair';
        // two quick taps are two corners, not a zoom
        map.doubleClickZoom.disable();
        return () => {
            listeners.abort();
            map.doubleClickZoom.enable();
            container.classList.remove('pa-corners');
            container.setAttribute('aria-label', MAP_LABEL);
            container.style.cursor = '';
        };
    }, [tool, draft]);

    // draw: the map holds still and one finger (or the mouse) traces the outline
    useEffect(() => {
        const map = mapRef.current;
        if (!map || tool !== 'draw') return;
        const container = map.getContainer();
        map.dragging.disable();
        map.touchZoom.disable();
        map.doubleClickZoom.disable();
        map.boxZoom.disable();
        container.style.touchAction = 'none';
        container.style.cursor = 'crosshair';
        const trailLayer = L.layerGroup().addTo(map);
        let stroke: GeoPoint[] = [];
        let lastPixel: L.Point | null = null;
        let trail: L.Polyline | null = null;
        let pointerId: number | null = null;
        // the server is turning the last stroke into a shape; a new stroke or leaving drawing drops it
        let shaping: AbortController | null = null;

        const onDown = (e: PointerEvent) => {
            // a second finger means a pinch, not a line
            if (pointerId !== null) {
                pointerId = null;
                trailLayer.clearLayers();
                return;
            }
            if ((e.target as Element).closest('.leaflet-control')) return;
            // drawing again replaces a stroke still being shaped
            shaping?.abort();
            trailLayer.clearLayers();
            pointerId = e.pointerId;
            container.setPointerCapture(e.pointerId);
            const at = map.mouseEventToLatLng(e);
            stroke = [toPoint(at)];
            lastPixel = map.mouseEventToContainerPoint(e);
            trail = L.polyline([at], { color: token('--color-course', '#b0207a'), weight: 4, interactive: false }).addTo(trailLayer);
        };
        const onMove = (e: PointerEvent) => {
            if (e.pointerId !== pointerId || !trail || !lastPixel) return;
            const pixel = map.mouseEventToContainerPoint(e);
            if (pixel.distanceTo(lastPixel) < STROKE_STEP_PX) return;
            lastPixel = pixel;
            const at = map.mouseEventToLatLng(e);
            stroke.push(toPoint(at));
            trail.addLatLng(at);
        };
        const onUp = (e: PointerEvent) => {
            if (e.pointerId !== pointerId) return;
            pointerId = null;
            const points = thinStroke(stroke);
            stroke = [];
            // the trail stays until the shape replaces it
            const controller = new AbortController();
            shaping = controller;
            setNotice('Making the shape…');
            playAreaFromStroke(points, controller.signal)
                .then(({ boundary, problem }) => {
                    if (controller.signal.aborted) return;
                    trailLayer.clearLayers();
                    if (!boundary) return setNotice(problem ?? 'Draw a loop all the way around the play area.');
                    actions.current.commit(boundary, 'edit');
                    showWithRoom(map, boundary, () => actions.current.redrawKeepingFocus());
                })
                .catch(e => {
                    if (controller.signal.aborted) return;
                    trailLayer.clearLayers();
                    // "Could not reach the server…" when offline, or what the server found wrong with the stroke
                    setNotice(errorMessage(e));
                });
        };
        const onCancelPointer = (e: PointerEvent) => {
            if (e.pointerId !== pointerId) return;
            pointerId = null;
            trailLayer.clearLayers();
        };
        const listeners = new AbortController();
        const { signal } = listeners;
        container.addEventListener('pointerdown', onDown, { signal });
        container.addEventListener('pointermove', onMove, { signal });
        container.addEventListener('pointerup', onUp, { signal });
        container.addEventListener('pointercancel', onCancelPointer, { signal });
        return () => {
            listeners.abort();
            shaping?.abort();
            trailLayer.remove();
            map.dragging.enable();
            map.touchZoom.enable();
            map.doubleClickZoom.enable();
            map.boxZoom.enable();
            container.style.touchAction = '';
            container.style.cursor = '';
        };
    }, [tool]);

    let hint: ReactNode;
    let tools: ReactNode;
    if (tool === 'draw') {
        hint = 'Trace the edge of the play area with one finger, then lift it.';
        tools = (
            <ToolButton onClick={() => { setNotice(null); setTool('edit'); }}>
                <CloseIcon />
                Stop drawing
            </ToolButton>
        );
    } else if (tool === 'corners') {
        hint = corners < 3
            ? `Tap the map to place each corner. ${corners === 0 ? 'Start anywhere.' : `${3 - corners} more to make a shape.`}`
            : `${corners} corners. Keep tapping to add more, or tap the first corner to finish.`;
        tools = (
            <>
                <ToolButton onClick={undo} disabled={history.length === 0}>
                    <UndoIcon />
                    Undo
                </ToolButton>
                <ToolButton onClick={finishCorners} disabled={corners < 3} primary>
                    Finish shape
                </ToolButton>
            </>
        );
    } else if (!draft) {
        hint = 'Move the map to where you will play, then draw the edge or start from a shape.';
        tools = (
            <>
                <div className="grid grid-cols-2 gap-2">
                    <ToolButton onClick={() => { setNotice(null); setTool('draw'); }} primary>
                        <PencilIcon />
                        Draw
                    </ToolButton>
                    <ToolButton onClick={() => commit({ type: 'POLYGON', points: [] }, 'corners')}>
                        <PolygonIcon />
                        Tap corners
                    </ToolButton>
                </div>
                <div className="grid grid-cols-3 gap-2">
                    <ToolButton onClick={() => placePreset('CIRCLE')}>
                        <CircleShapeIcon />
                        Circle
                    </ToolButton>
                    <ToolButton onClick={() => placePreset('SQUARE')}>
                        <SquareShapeIcon />
                        Square
                    </ToolButton>
                    <ToolButton onClick={() => placePreset('TRIANGLE')}>
                        <TriangleShapeIcon />
                        Triangle
                    </ToolButton>
                </div>
                {/* after Start over, the shape that was there is one undo away */}
                {history.length > 0 && (
                    <ToolButton onClick={undo}>
                        <UndoIcon />
                        Undo
                    </ToolButton>
                )}
            </>
        );
    } else {
        hint = draft.type === 'CIRCLE'
            ? 'Drag the middle to move the circle, or the dot on its edge to resize it.'
            : 'Drag a corner to reshape it, a + to add a corner, the middle to move it, or the round arrow to resize and turn it. Tap a corner to pick it.';
        tools = (
            <div className="grid grid-cols-3 gap-2">
                <ToolButton onClick={undo} disabled={history.length === 0}>
                    <UndoIcon />
                    Undo
                </ToolButton>
                <ToolButton onClick={deleteCorner} disabled={!canDeleteCorner} label="Delete the picked corner">
                    <TrashIcon />
                    Delete
                </ToolButton>
                <ToolButton onClick={() => commit(null, 'edit')}>
                    <CloseIcon />
                    Start over
                </ToolButton>
            </div>
        );
    }

    const status = problem
        ?? (check.state === 'unavailable' ? "Couldn't reach the server to check the shape. Trying again…" : notice);

    return createPortal(
        <div
            ref={dialogRef}
            tabIndex={-1}
            role="dialog"
            aria-modal="true"
            aria-labelledby={titleId}
            aria-describedby={hintId}
            className="fixed inset-0 z-50 isolate flex flex-col bg-paper outline-none"
        >
            <header className="flex items-center gap-2 border-b border-rule bg-surface px-2 pt-[max(0.5rem,env(safe-area-inset-top))] pb-2">
                <Button type="button" variant="ghost" size="sm" onClick={onCancel}>
                    Cancel
                </Button>
                <h2 id={titleId} className="min-w-0 flex-1 truncate text-center text-lg font-bold text-ink">
                    Play area
                </h2>
                <Button ref={doneRef} type="button" size="sm" disabled={!canFinish} onClick={() => onDone(draft)}>
                    Done
                </Button>
            </header>

            {/* the map keeps at least 40% of the height; the panel below scrolls instead of squeezing it */}
            <div className="relative min-h-[40%] flex-1">
                <div ref={containerRef} className="play-area-map absolute inset-0" />
                <div aria-hidden="true" className="pa-crosshair" />
                <Button
                    type="button"
                    variant="float"
                    size="icon"
                    // top left, across from the zoom buttons, so the two never overlap on a short landscape map
                    className="absolute top-3 left-3 z-[1000]"
                    data-map-control
                    aria-label="Show my location"
                    loading={locating}
                    onClick={locate}
                >
                    {!locating && <CrosshairIcon />}
                </Button>
            </div>

            <div className="flex min-h-0 shrink flex-col gap-3 overflow-y-auto border-t border-rule bg-surface px-4 pt-3 pb-[max(0.75rem,env(safe-area-inset-bottom))]">
                <div className="mx-auto flex w-full max-w-md flex-col gap-3">
                    {draft && tool === 'edit' && (
                        <p className="text-base font-bold text-ink">{describeBoundary(draft)}</p>
                    )}
                    <p id={hintId} className="text-sm text-ink-2">
                        {hint}
                        <span className="sr-only">
                            {' '}With a keyboard, Tab to a handle on the map and use the arrow keys to move it. Delete removes the picked corner, Ctrl+Z undoes. When tapping corners, Tab to the map, move it with the arrow keys and press Enter to put a corner at its middle.
                        </span>
                    </p>
                    {/* always there, so screen readers are listening before a message arrives */}
                    <p role="status" className={cn('text-sm font-bold', problem ? 'text-alarm-strong' : 'text-ink-2', !status && 'sr-only')}>
                        {status}
                    </p>
                    <div className="flex flex-col gap-2 [&>button]:w-full">{tools}</div>
                </div>
            </div>
        </div>,
        document.body,
    );
}

function ToolButton({ children, onClick, disabled, primary, label }: {
    children: ReactNode;
    onClick: () => void;
    disabled?: boolean;
    primary?: boolean;
    label?: string;
}) {
    return (
        <Button
            type="button"
            size="sm"
            variant={primary ? 'default' : 'secondary'}
            className="h-12 min-w-0 px-2"
            onClick={onClick}
            disabled={disabled}
            aria-label={label}
        >
            {children}
        </Button>
    );
}
