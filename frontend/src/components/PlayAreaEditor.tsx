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

function thinStroke(points: GeoPoint[]): GeoPoint[] {
  if (points.length <= STROKE_POINTS_MAX) return points;
  const last = points.length - 1;
  return Array.from({ length: STROKE_POINTS_MAX }, (_, i) => points[Math.round((i * last) / (STROKE_POINTS_MAX - 1))]);
}
// an edge shorter than this on screen gets no + handle, which would sit on top of its corners
const ADD_HANDLE_MIN_EDGE_PX = 80;
// the size handle sits this much further out than the furthest corner, clear of it
const TRANSFORM_HANDLE_GAP = 1.25;

// edit: drag handles; draw: freehand outline; corners: each tap on the map adds a corner
type Tool = 'edit' | 'draw' | 'corners';
type Snapshot = { draft: GameBoundary | null; tool: Tool };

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
// where the size-and-turn handle may sit, as compass bearings in degrees: the first with room on screen
const TRANSFORM_BEARINGS = [90, 270, 0, 180, 45, 135, 225, 315];
// how far inside the map's edge a handle must be to count as on screen
const ON_SCREEN_MARGIN_PX = 28;
// Every handle drags. Leaflet would also pan the map to a handle as it takes focus, even when pressed at
// the screen's edge, which moves it from under the finger; keyboardHandle pans for keyboard focus instead.
const HANDLE = { draggable: true, autoPanOnFocus: false } as const;
// how far a handle keeps from the map's buttons
const CONTROLS_GAP_PX = 8;
// what the map is called for screen readers; corners mode adds what Enter does
const MAP_LABEL = 'Map. Arrow keys move it.';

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

// the size a shape is kept on screen at least, however short the map
const MIN_SHAPE_PX = 150;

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

// one arrow key press on the size handle: grow or shrink by this share, or turn by this much
const SCALE_STEP = 0.05;
const SCALE_STEP_FAR = 0.2;
const TURN_STEP = (5 * Math.PI) / 180;
const TURN_STEP_FAR = (15 * Math.PI) / 180;

// how far one arrow key press moves a handle, and with Shift held
const NUDGE_M = 5;
const NUDGE_FAR_M = 25;
const ARROWS: Record<string, [north: number, east: number]> = {
    ArrowUp: [1, 0],
    ArrowDown: [-1, 0],
    ArrowLeft: [0, -1],
    ArrowRight: [0, 1],
};

// The handle a keyboard user was moving; handles are rebuilt after every change, so focus goes back to it.
type FocusedHandle = { kind: 'corner'; index: number } | { kind: 'move' } | { kind: 'radius' } | { kind: 'transform' };

// A handle is a big transparent touch target (44 px) around a small visible dot, so fingers can grab it.
function handleIcon(kind: 'corner' | 'corner-selected' | 'corner-first' | 'add' | 'move' | 'radius' | 'transform'): L.DivIcon {
    const inner = {
        corner: '<span class="pa-dot"></span>',
        'corner-selected': '<span class="pa-dot pa-dot-selected"></span>',
        'corner-first': '<span class="pa-dot pa-dot-first"></span>',
        add: '<span class="pa-add">+</span>',
        radius: '<span class="pa-dot pa-dot-radius"></span>',
        transform:
            '<span class="pa-transform"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' +
            '<path d="M20 12a8 8 0 1 1-2.3-5.7"/><path d="M20 4v4h-4"/></svg></span>',
        move:
            '<span class="pa-move"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' +
            '<path d="M12 3v18M3 12h18M12 3 9.5 5.5M12 3l2.5 2.5M12 21l-2.5-2.5M12 21l2.5-2.5M3 12l2.5-2.5M3 12l2.5 2.5M21 12l-2.5-2.5M21 12l-2.5 2.5"/></svg></span>',
    }[kind];
    return L.divIcon({ className: 'pa-handle', html: inner, iconSize: [44, 44], iconAnchor: [22, 22] });
}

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
    const meLayerRef = useRef<L.LayerGroup | null>(null);
    const doneRef = useRef<HTMLButtonElement>(null);
    const dialogRef = useRef<HTMLDivElement>(null);
    // what the last press on the map was made with, to tell taps from drags
    const pointerTypeRef = useRef('touch');

    const [draft, setDraft] = useState<GameBoundary | null>(initial);
    const [tool, setTool] = useState<Tool>('edit');
    const [history, setHistory] = useState<Snapshot[]>([]);
    // the corner picked for deleting
    const [selected, setSelected] = useState<number | null>(null);
    // a one-off message, e.g. after a scribble too small to be a play area
    const [notice, setNotice] = useState<string | null>(null);
    // with no area yet the map opens on the host's position, so it starts out looking for it
    const [locating, setLocating] = useState(initial === null);
    // which + handles fit depends on the zoom
    const [zoom, setZoom] = useState<number | null>(null);
    // A handle let go without really moving was a tap; it's put back by drawing everything again.
    const [redraws, redraw] = useReducer((n: number) => n + 1, 0);
    // whether a position fix should centre the map: only until the host starts looking around themselves
    const followRef = useRef(initial === null);

    const corners = draft?.type === 'POLYGON' ? draft.points.length : 0;
    // the server's rules; corners being tapped in aren't a shape until there are three
    const check = usePlayAreaCheck(draft && !(tool === 'corners' && corners < 3) ? draft : null);
    const problem = check.state === 'checked' ? check.problem : null;
    // Done with nothing drawn would remove the area; the lobby's Remove button is for that
    const canFinish = draft !== null && tool !== 'draw' && !(tool === 'corners' && corners < 3) && check.state === 'checked' && !problem;
    const canDeleteCorner = draft?.type === 'POLYGON' && selected !== null && draft.points.length > 3;

    // set just before a keyboard nudge commits, read once the handles are rebuilt
    const refocusRef = useRef<FocusedHandle | null>(null);
    // the handle that has keyboard focus, so it can get it back when the handles are placed again
    const focusedHandleRef = useRef<FocusedHandle | null>(null);
    // a handle is being dragged; placing the handles again then would drop the drag
    const draggingRef = useRef(false);

    // after showWithRoom or a resize: place the handles for the new view, keeping keyboard focus where it was
    function afterFit() {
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
        if (draft?.type !== 'POLYGON' || selected === null || draft.points.length <= 3) return;
        commit({ type: 'POLYGON', points: draft.points.filter((_, i) => i !== selected) });
    }

    function placePreset(shape: PresetShape) {
        const map = mapRef.current;
        if (!map) return;
        const bounds = map.getBounds();
        const middle = bounds.getCenter();
        const wide = metersBetween(toPoint(bounds.getNorthWest()), toPoint(bounds.getNorthEast()));
        const tall = metersBetween(toPoint(bounds.getNorthWest()), toPoint(bounds.getSouthWest()));
        commit(presetAt(shape, toPoint(middle), PRESET_SHARE * Math.min(wide, tall)), 'edit');
    }

    function startCorners() {
        commit({ type: 'POLYGON', points: [] }, 'corners');
    }

    function finishCorners() {
        if (corners < 3) return;
        setTool('edit');
        setSelected(null);
        // e.g. "Corner 4 placed", which is about corners mode
        setNotice(null);
        // corners tapped right at the screen's edge would leave handles under the buttons
        if (mapRef.current && draft) showWithRoom(mapRef.current, draft, afterFit);
    }

    function locate() {
        setLocating(true);
        followRef.current = true;
        mapRef.current?.locate({ enableHighAccuracy: true });
    }

    // the latest handlers, for map and keyboard listeners registered once
    const actions = useRef({ undo, deleteCorner, onCancel, commit, finishCorners, afterFit });
    useEffect(() => {
        actions.current = { undo, deleteCorner, onCancel, commit, finishCorners, afterFit };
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
        meLayerRef.current = L.layerGroup().addTo(map);
        handleLayerRef.current = L.layerGroup().addTo(map);
        mapRef.current = map;

        map.on('zoomend', () => {
            // the zoom places the handles again; a handle with keyboard focus gets it back
            if (document.activeElement?.closest('.pa-handle')) refocusRef.current = focusedHandleRef.current;
            setZoom(map.getZoom());
        });
        // A one-off position request can't be cancelled, and Leaflet's own check that the map still
        // exists passes when React makes a new map in the same container, so the handlers check.
        let removed = false;
        map.on('locationfound', (e: L.LocationEvent) => {
            if (removed) return;
            setLocating(false);
            if (followRef.current) map.setView(e.latlng, Math.max(map.getZoom(), 16));
            followRef.current = false;
            meLayerRef.current?.clearLayers();
            L.circleMarker(e.latlng, {
                radius: 7,
                color: '#fff',
                weight: 3,
                fillColor: token('--color-beacon', '#1a6bdb'),
                fillOpacity: 1,
                interactive: false,
            }).addTo(meLayerRef.current!);
        });
        map.on('locationerror', () => {
            if (removed) return;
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
        map.getContainer().addEventListener('pointerdown', stopFollowing);
        map.getContainer().addEventListener('wheel', stopFollowing, { passive: true });
        // Leaflet makes the map focusable for its arrow keys, but gives it no role or name; as an
        // application, screen readers pass the arrow keys to it rather than reading on
        map.getContainer().setAttribute('role', 'application');
        map.getContainer().setAttribute('aria-roledescription', 'map');
        map.getContainer().setAttribute('aria-label', MAP_LABEL);
        // The map's height changes with the panel below it (a different tool, a message), and Leaflet
        // only measures on its own; out of date, its middle isn't the crosshair's and taps land off.
        // The middle stays put, so a corner just placed at the crosshair stays under it.
        // the handles are placed again too (keeping keyboard focus): which side the size-and-turn one goes
        // on depends on the size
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
            actions.current.afterFit();
        });
        resized.observe(map.getContainer());

        const overflow = document.body.style.overflow;
        document.body.style.overflow = 'hidden';
        // the editor is portalled outside the app, so making the app inert keeps focus and taps in here
        const app = document.getElementById('root');
        app?.setAttribute('inert', '');
        // nothing to finish yet means Done is disabled and can't take focus
        if (doneRef.current && !doneRef.current.disabled) doneRef.current.focus();
        else dialogRef.current?.focus();
        const notePointer = (e: PointerEvent) => {
            pointerTypeRef.current = e.pointerType;
        };
        map.getContainer().addEventListener('pointerdown', notePointer, { capture: true });
        return () => {
            document.body.style.overflow = overflow;
            app?.removeAttribute('inert');
            resized.disconnect();
            removed = true;
            map.stopLocate();
            map.getContainer().removeEventListener('pointerdown', stopFollowing);
            map.getContainer().removeEventListener('wheel', stopFollowing);
            map.getContainer().removeEventListener('pointerdown', notePointer, { capture: true });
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
        const shapeLayer = shapeLayerRef.current;
        const handleLayer = handleLayerRef.current;
        if (!shapeLayer || !handleLayer) return;
        shapeLayer.clearLayers();
        handleLayer.clearLayers();
        // no handle left to be dragging
        draggingRef.current = false;
        if (!draft) return;

        // Keyboard: Tab reaches each handle, the arrow keys nudge it (Shift for further), Enter picks a
        // corner or adds one at a +.
        const refocus = refocusRef.current;
        refocusRef.current = null;
        const keyboardHandle = (marker: L.Marker, label: string, id: FocusedHandle | null, nudge?: (north: number, east: number) => void) => {
            const element = marker.getElement();
            if (!element) return;
            marker.on('dragstart', () => {
                draggingRef.current = true;
            });
            marker.on('dragend', () => {
                draggingRef.current = false;
            });
            element.setAttribute('role', 'button');
            element.setAttribute('aria-label', label);
            // a handle reached with Tab is brought into view (see HANDLE)
            element.addEventListener('focus', () => {
                focusedHandleRef.current = id;
                const map = mapRef.current;
                if (!map) return;
                // Focusing a handle off the edge makes the browser scroll the map's clipped box to show it.
                // Leaflet resets that, but only on the next scroll event, after this handler has measured.
                map.getContainer().scrollTo(0, 0);
                if (element.matches(':focus-visible')) bringIntoView(map, marker.getLatLng());
            });
            element.addEventListener('keydown', e => {
                const arrow = ARROWS[e.key];
                const press = e.key === 'Enter' || e.key === ' ';
                if (!press && !(arrow && id && nudge)) return;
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
            const same = id && refocus?.kind === id.kind && (refocus.kind !== 'corner' || (id.kind === 'corner' && refocus.index === id.index));
            if (same) element.focus({ preventScroll: true });
        };

        // a handle let go within a finger's wobble of where it started was tapped, not dragged
        const tapped = (e: L.LeafletEvent) => (e as L.DragEndEvent).distance < tapSlopPx(pointerTypeRef.current);

        // coloured by the effect below, which follows the server's verdict
        const style: L.PathOptions = { weight: 3, fillOpacity: 0.12, interactive: false };
        const drawing = tool === 'draw';

        if (draft.type === 'CIRCLE') {
            const circle = L.circle(toLatLng(draft.center), { ...style, radius: draft.radiusMeters }).addTo(shapeLayer);
            if (drawing) return;
            const edgeOf = (center: GeoPoint, radius: number) => toLatLng(offsetPoint(center, 0, radius));
            const radiusHandle = L.marker(edgeOf(draft.center, draft.radiusMeters), {
                icon: handleIcon('radius'),
                ...HANDLE,
                title: 'Drag to resize',
            }).addTo(handleLayer);
            const move = L.marker(toLatLng(draft.center), { icon: handleIcon('move'), ...HANDLE, title: 'Drag to move' })
                .addTo(handleLayer);
            // never through the middle; anything else the server judges, and says when it's too small or big
            const radiusTo = (at: GeoPoint) => Math.max(1, Math.round(metersBetween(draft.center, at)));
            keyboardHandle(radiusHandle, 'Circle size: arrow keys make it bigger or smaller', { kind: 'radius' }, (north, east) => {
                actions.current.commit({ ...draft, radiusMeters: Math.max(1, draft.radiusMeters + north + east) });
            });
            keyboardHandle(move, 'Move the circle with the arrow keys', { kind: 'move' }, (north, east) => {
                actions.current.commit({ ...draft, center: offsetPoint(draft.center, north, east) });
            });
            radiusHandle.on('drag', () => circle.setRadius(radiusTo(toPoint(radiusHandle.getLatLng()))));
            radiusHandle.on('dragend', e => {
                if (tapped(e)) return redraw();
                actions.current.commit({ ...draft, radiusMeters: radiusTo(toPoint(radiusHandle.getLatLng())) });
            });
            move.on('drag', () => {
                circle.setLatLng(move.getLatLng());
                radiusHandle.setLatLng(edgeOf(toPoint(move.getLatLng()), draft.radiusMeters));
            });
            move.on('dragend', e => (tapped(e) ? redraw() : actions.current.commit({ ...draft, center: toPoint(move.getLatLng()) })));
            return;
        }

        const points = draft.points;
        const closed = points.length >= 3;
        const outline = closed
            ? L.polygon(points.map(toLatLng), style).addTo(shapeLayer)
            : L.polyline(points.map(toLatLng), { ...style, dashArray: '6 8' }).addTo(shapeLayer);
        if (drawing) return;

        const editing = tool === 'edit' && closed;
        const adders: L.Marker[] = [];
        let move: L.Marker | null = null;
        const hideExtras = () => {
            adders.forEach(m => m.setOpacity(0));
            move?.setOpacity(0);
        };

        points.forEach((p, i) => {
            const kind = i === selected ? 'corner-selected' : tool === 'corners' && i === 0 && closed ? 'corner-first' : 'corner';
            const marker = L.marker(toLatLng(p), {
                icon: handleIcon(kind),
                ...HANDLE,
                title: tool === 'corners' && i === 0 && closed ? 'Tap to finish' : 'Drag to move this corner, tap to pick it',
                zIndexOffset: 1000,
            }).addTo(handleLayer);
            keyboardHandle(
                marker,
                `Corner ${i + 1} of ${points.length}${i === selected ? ', picked' : ''}: arrow keys move it, Enter picks it`,
                { kind: 'corner', index: i },
                (north, east) => actions.current.commit(
                    { type: 'POLYGON', points: points.map((q, j) => (j === i ? offsetPoint(q, north, east) : q)) },
                    tool,
                    true,
                ),
            );
            marker.on('dragstart', hideExtras);
            marker.on('drag', () => {
                const moved = points.map((q, j) => (j === i ? marker.getLatLng() : toLatLng(q)));
                outline.setLatLngs(moved);
            });
            marker.on('dragend', e => {
                if (tapped(e)) {
                    redraw();
                    marker.fire('click');
                    return;
                }
                actions.current.commit({ type: 'POLYGON', points: points.map((q, j) => (j === i ? toPoint(marker.getLatLng()) : q)) });
            });
            marker.on('click', () => {
                // focus comes back to this corner only if the click did something to redraw it
                if (tool === 'corners' && i === 0 && closed) {
                    refocusRef.current = { kind: 'corner', index: i };
                    actions.current.finishCorners();
                } else if (tool === 'edit') {
                    refocusRef.current = { kind: 'corner', index: i };
                    setSelected(current => (current === i ? null : i));
                }
            });
        });

        if (!editing) return;

        // a "+" halfway along each edge: tap it to add a corner there, or drag it to add and place one
        const map = mapRef.current;
        if (map) {
            points.forEach((a, i) => {
                const b = points[(i + 1) % points.length];
                if (map.latLngToContainerPoint(toLatLng(a)).distanceTo(map.latLngToContainerPoint(toLatLng(b))) < ADD_HANDLE_MIN_EDGE_PX) return;
                const middle = L.latLng((a.lat + b.lat) / 2, (a.lng + b.lng) / 2);
                const adder = L.marker(middle, { icon: handleIcon('add'), ...HANDLE, title: 'Add a corner here' })
                    .addTo(handleLayer);
                keyboardHandle(adder, `Add a corner between corners ${i + 1} and ${((i + 1) % points.length) + 1}`, null);
                adders.push(adder);
                const withCorner = (at: L.LatLng) => [...points.slice(0, i + 1), toPoint(at), ...points.slice(i + 1)];
                adder.on('dragstart', hideExtras);
                adder.on('drag', () => outline.setLatLngs(withCorner(adder.getLatLng()).map(toLatLng)));
                adder.on('dragend', e => {
                    if (tapped(e)) adder.fire('click');
                    else actions.current.commit({ type: 'POLYGON', points: withCorner(adder.getLatLng()) });
                });
                adder.on('click', () => {
                    refocusRef.current = { kind: 'corner', index: i + 1 };
                    actions.current.commit({ type: 'POLYGON', points: withCorner(middle) });
                });
            });
        }

        // the whole shape moves with the handle in its middle
        const center = boundaryCenter(draft);
        move = L.marker(toLatLng(center), { icon: handleIcon('move'), ...HANDLE, title: 'Drag to move the play area' })
            .addTo(handleLayer);
        keyboardHandle(move, 'Move the play area with the arrow keys', { kind: 'move' }, (north, east) => {
            actions.current.commit(moveBoundary(draft, offsetPoint(center, north, east)));
        });
        move.on('dragstart', () => {
            adders.forEach(m => m.setOpacity(0));
            handleLayer.eachLayer(layer => {
                if (layer !== move) (layer as L.Marker).setOpacity(0);
            });
        });
        move.on('drag', () => {
            const moved = moveBoundary(draft, toPoint(move!.getLatLng()));
            if (moved.type === 'POLYGON') outline.setLatLngs(moved.points.map(toLatLng));
        });
        move.on('dragend', e => (tapped(e) ? redraw() : actions.current.commit(moveBoundary(draft, toPoint(move!.getLatLng())))));

        // Size and turn: a handle beyond the furthest corner. Dragging it away from the middle makes the
        // shape bigger, towards the middle smaller, and around the middle turns it.
        const reach = boundaryReach(draft) * TRANSFORM_HANDLE_GAP;
        const at = (bearing: number) => transformHandleAt(draft, bearing);
        // on the first side with room on screen, so it isn't off the edge of a phone
        const startBearing = TRANSFORM_BEARINGS.find(bearing => !map || handleFits(map, at(bearing))) ?? TRANSFORM_BEARINGS[0];
        const transformAt = (latlng: L.LatLng) => {
            const { north, east } = offsetBetween(center, toPoint(latlng));
            // how far round from where it started, and how far out
            return { scale: Math.hypot(north, east) / reach, radians: Math.atan2(east, north) - (startBearing * Math.PI) / 180 };
        };
        const transform = L.marker(at(startBearing), {
            icon: handleIcon('transform'),
            ...HANDLE,
            title: 'Drag to resize or turn the play area',
        }).addTo(handleLayer);
        keyboardHandle(
            transform,
            'Size and turn: up and down arrows make the play area bigger or smaller, left and right turn it',
            { kind: 'transform' },
            (north, east) => {
                // a nudge is NUDGE_M, or NUDGE_FAR_M with Shift held
                const far = Math.abs(north + east) > NUDGE_M;
                const scale = north === 0 ? 1 : 1 + Math.sign(north) * (far ? SCALE_STEP_FAR : SCALE_STEP);
                const radians = east === 0 ? 0 : Math.sign(east) * (far ? TURN_STEP_FAR : TURN_STEP);
                actions.current.commit(transformBoundary(draft, scale, radians));
            },
        );
        transform.on('dragstart', () => {
            handleLayer.eachLayer(layer => {
                if (layer !== transform) (layer as L.Marker).setOpacity(0);
            });
        });
        transform.on('drag', () => {
            const { scale, radians } = transformAt(transform.getLatLng());
            const turned = transformBoundary(draft, scale, radians);
            if (turned.type === 'POLYGON') outline.setLatLngs(turned.points.map(toLatLng));
        });
        transform.on('dragend', e => {
            if (tapped(e)) return redraw();
            const { scale, radians } = transformAt(transform.getLatLng());
            actions.current.commit(transformBoundary(draft, scale, radians));
        });
    }, [draft, tool, selected, zoom, redraws]);

    // Red while the server says the shape won't save. Its answer comes after the change it's about, so this
    // restyles the shape in place: rebuilding the handles would take keyboard focus off the one in use.
    useEffect(() => {
        const color = problem ? token('--color-alarm', '#d3261f') : token('--color-course', '#b0207a');
        shapeLayerRef.current?.eachLayer(layer => (layer as L.Path).setStyle({ color, fillColor: color }));
    }, [problem, draft, tool, selected, zoom, redraws]);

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
        let down: { id: number; x: number; y: number } | null = null;
        const addCorner = (at: L.LatLng) => {
            const points = draft?.type === 'POLYGON' ? draft.points : [];
            actions.current.commit({ type: 'POLYGON', points: [...points, toPoint(at)] });
        };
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
            const before = draft?.type === 'POLYGON' ? draft.points.length : 0;
            addCorner(map.getCenter());
            // nothing on screen says so to someone who can't see the map
            setNotice(`Corner ${before + 1} placed.${before + 1 >= 3 ? ' Finish shape is ready, or keep adding corners.' : ''}`);
        };
        const onCancelPointer = () => {
            down = null;
        };
        container.addEventListener('pointerdown', onDown);
        container.addEventListener('pointerup', onUp);
        container.addEventListener('pointercancel', onCancelPointer);
        container.addEventListener('keydown', onKey);
        container.classList.add('pa-corners');
        container.setAttribute('aria-label', 'Map. Arrow keys move it, Enter puts a corner at its middle.');
        container.style.cursor = 'crosshair';
        // two quick taps are two corners, not a zoom
        map.doubleClickZoom.disable();
        return () => {
            map.doubleClickZoom.enable();
            container.removeEventListener('pointerdown', onDown);
            container.removeEventListener('pointerup', onUp);
            container.removeEventListener('pointercancel', onCancelPointer);
            container.removeEventListener('keydown', onKey);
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
                    showWithRoom(map, boundary, () => actions.current.afterFit());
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
        container.addEventListener('pointerdown', onDown);
        container.addEventListener('pointermove', onMove);
        container.addEventListener('pointerup', onUp);
        container.addEventListener('pointercancel', onCancelPointer);
        return () => {
            shaping?.abort();
            container.removeEventListener('pointerdown', onDown);
            container.removeEventListener('pointermove', onMove);
            container.removeEventListener('pointerup', onUp);
            container.removeEventListener('pointercancel', onCancelPointer);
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
                    <ToolButton onClick={startCorners}>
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
