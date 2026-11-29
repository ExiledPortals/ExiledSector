import { useComputedColorScheme } from '@mantine/core';
import { useEffect, useMemo, useRef, useState, type MouseEvent as ReactMouseEvent, type PointerEvent as ReactPointerEvent } from 'react';
import { useStaticImages } from '../../../api/images.ts';
import { useNodeRadii } from '../../../api/nodeRadii.ts';
import { curveKey, findCurve, setCurveControl, snapCurveToStraightIfClose } from '../model/connectors.ts';
import {
  angleDegrees,
  computeAlignmentSnap,
  detachNodeFromAnchor,
  findSnapAnchor,
  normalizeDegrees,
  ORBIT_CARDINAL_ANGLES,
  resyncNodesOnAnchor,
  setAnchorShape,
  snapAngleToTargets,
  snapNodeToAnchor,
  type Point,
} from '../model/geometry.ts';
import {
  ANCHOR_RECTANGLE_ASPECT,
  ANCHOR_SHAPES,
  anchorById,
  nodeById,
  tierOf,
  typeById,
  type ConnectorCurve,
  type TreeDocument,
} from '../model/types.ts';
import { decorationById, dragDecorationHandle } from '../model/decorations.ts';
import { brokenNodeIds } from '../model/validation.ts';
import type { DocumentRecipe } from '../state/treeActions.ts';
import { useTreeEditor, useTreeState, useTreeVocabulary } from '../state/treeEditorContext.ts';
import { EMPTY_SELECTION, type HandleKind, type Selection, type SelectionKind } from '../state/treeStore.ts';
import { useSceneryLoop } from '../scenery/useSceneryLoop.ts';
import { CanvasOverlays } from './CanvasOverlays.tsx';
import { DecorationHandleLayer, DecorationLayer } from './DecorationLayers.tsx';
import classes from './TreeCanvas.module.css';
import {
  AnchorHandleLayer,
  AnchorRingLayer,
  EdgeLayer,
  IconClipDefinitions,
  LabelLayer,
  NodeLayer,
  SocketRadiusLayer,
} from './TreeLayers.tsx';

interface StartPosition {
  id: string;
  x: number;
  y: number;
}

interface PressedObject {
  kind: SelectionKind;
  id: string;
}

interface MoveDrag {
  kind: 'move';
  startWorld: Point;
  startClientX: number;
  startClientY: number;
  nodes: StartPosition[];
  anchors: StartPosition[];
  decorations: StartPosition[];
  curves: ConnectorCurve[];
  moved: boolean;
  selectOnRelease: PressedObject | null;
}

type DocumentEditor = (recipe: DocumentRecipe) => void;

type DragState =
  | { kind: 'pan'; startClientX: number; startClientY: number; startPanX: number; startPanY: number; panned: boolean }
  | { kind: 'marquee'; startClientX: number; startClientY: number }
  | { kind: 'curve'; a: string; b: string }
  | { kind: HandleKind; id: string }
  | { kind: 'decorationHandle'; id: string; handle: string }
  | { kind: 'toggleSelected'; pressed: PressedObject }
  | MoveDrag;

const MOVE_THRESHOLD_PIXELS = 3;

function isPrecise(event: PointerEvent): boolean {
  return event.ctrlKey || event.metaKey;
}

const MODE_CLASSES: Record<string, string | undefined> = {
  add: classes.modeAdd,
  addAnchor: classes.modeAddAnchor,
  addDecoration: classes.modeAddDecoration,
};

function positionsOf(items: { id: string; x: number; y: number }[], ids: string[]): StartPosition[] {
  return ids.flatMap((id) => {
    const item = items.find((candidate) => candidate.id === id);
    return item ? [{ id, x: item.x, y: item.y }] : [];
  });
}

function matchingNodeIds(document: TreeDocument, search: string): Set<string> | null {
  const needle = search.trim().toLowerCase();
  if (!needle) {
    return null;
  }
  const matches = new Set<string>();
  for (const node of document.nodes) {
    const type = typeById(document, node.type);
    const name = type ? type.name : node.type;
    const tagText = [...(node.tags ?? []), ...(type?.tags ?? [])].join(' ').toLowerCase();
    if (node.id.toLowerCase().includes(needle) || (name || '').toLowerCase().includes(needle) || tagText.includes(needle)) {
      matches.add(node.id);
    }
  }
  return matches;
}

function applyMove(editDocument: DocumentEditor, drag: MoveDrag, world: Point, event: PointerEvent): void {
  const deltaX = world.x - drag.startWorld.x;
  const deltaY = world.y - drag.startWorld.y;
  if (Math.hypot(event.clientX - drag.startClientX, event.clientY - drag.startClientY) >= MOVE_THRESHOLD_PIXELS) {
    drag.moved = true;
  }
  if (!drag.moved) {
    return;
  }
  editDocument((document) => {
    for (const start of drag.curves) {
      const curve = findCurve(document, start.a, start.b);
      if (curve) {
        curve.controlX = Math.round(start.controlX + deltaX);
        curve.controlY = Math.round(start.controlY + deltaY);
      }
    }
    const singleNode = drag.nodes.length === 1 && drag.anchors.length === 0 && drag.decorations.length === 0;
    if (singleNode) {
      const start = drag.nodes[0];
      const node = nodeById(document, start.id);
      if (!node) {
        return;
      }
      const tentativeX = start.x + deltaX;
      const tentativeY = start.y + deltaY;
      const precise = isPrecise(event);
      const anchor = precise ? null : findSnapAnchor(document, node, tentativeX, tentativeY);
      if (anchor) {
        snapNodeToAnchor(document, node, anchor, tentativeX, tentativeY);
        return;
      }
      if (node.orbitAnchorId) {
        detachNodeFromAnchor(node);
      }
      const aligned = precise ? null : computeAlignmentSnap(document, node, tentativeX, tentativeY);
      node.x = Math.round(aligned ? aligned.x : tentativeX);
      node.y = Math.round(aligned ? aligned.y : tentativeY);
      return;
    }
    const shift = (target: { x: number; y: number } | undefined, start: StartPosition) => {
      if (target) {
        target.x = Math.round(start.x + deltaX);
        target.y = Math.round(start.y + deltaY);
      }
    };
    drag.nodes.forEach((start) => shift(nodeById(document, start.id), start));
    drag.decorations.forEach((start) => shift(decorationById(document, start.id), start));
    for (const start of drag.anchors) {
      const anchor = anchorById(document, start.id);
      shift(anchor, start);
      if (anchor) {
        resyncNodesOnAnchor(document, anchor);
      }
    }
  });
}

function applyDecorationHandleDrag(editDocument: DocumentEditor, id: string, handle: string, world: Point): void {
  editDocument((document) => {
    const decoration = decorationById(document, id);
    if (decoration) {
      dragDecorationHandle(decoration, handle, world);
    }
  });
}

function applyAnchorHandleDrag(editDocument: DocumentEditor, kind: HandleKind, id: string, world: Point, precise: boolean): void {
  editDocument((document) => {
    const anchor = anchorById(document, id);
    if (!anchor) {
      return;
    }
    if (kind === 'anchorResize') {
      anchor.radius = Math.max(10, Math.round(Math.hypot(world.x - anchor.x, world.y - anchor.y)));
    } else {
      const rawRotation = angleDegrees(anchor.x, anchor.y, world.x, world.y) + 90;
      const rotation = precise ? rawRotation : snapAngleToTargets(rawRotation, ORBIT_CARDINAL_ANGLES);
      anchor.rotation = Math.round(normalizeDegrees(rotation) * 10) / 10;
    }
    resyncNodesOnAnchor(document, anchor);
  });
}

function cycleAnchorShape(editDocument: DocumentEditor, anchorId: string): void {
  editDocument((document) => {
    const anchor = anchorById(document, anchorId);
    if (!anchor) {
      return;
    }
    const nextShape = ANCHOR_SHAPES[(ANCHOR_SHAPES.indexOf(anchor.shape ?? 'circle') + 1) % ANCHOR_SHAPES.length];
    setAnchorShape(anchor, nextShape);
    if (nextShape === 'rectangle') {
      anchor.aspectRatio = ANCHOR_RECTANGLE_ASPECT;
    }
    resyncNodesOnAnchor(document, anchor);
  });
}

interface TreeCanvasProps {
  onRequestAddNode: (x: number, y: number) => void;
}

export function TreeCanvas({ onRequestAddNode }: TreeCanvasProps) {
  const frameRef = useRef<HTMLDivElement>(null);
  const svgRef = useRef<SVGSVGElement>(null);
  const behindTreeCanvasRef = useRef<HTMLCanvasElement>(null);
  const overTreeCanvasRef = useRef<HTMLCanvasElement>(null);
  const dragRef = useRef<DragState | null>(null);
  const measuredRef = useRef(false);
  const { store, actions } = useTreeEditor();
  const { editDocument, setSelection, selectOnly, toggleSelected, clearSelection } = actions;
  const staticImages = useStaticImages();
  const vocabulary = useTreeVocabulary();
  const nodeRadii = useNodeRadii(vocabulary.data?.radiusSizes);
  const [hoveredNodeId, setHoveredNodeId] = useState<string | null>(null);

  const document = useTreeState((state) => state.document);
  const view = useTreeState((state) => state.view);
  const canvasSize = useTreeState((state) => state.canvasSize);
  const mode = useTreeState((state) => state.mode);
  const selection = useTreeState((state) => state.selection);
  const showLabels = useTreeState((state) => state.showLabels);
  const showScenery = useTreeState((state) => state.showScenery);
  const darkScheme = useComputedColorScheme('dark') === 'dark';
  const sceneryEnabled = showScenery && darkScheme;
  const sceneryPainted = useSceneryLoop(store, { frameRef, behindTreeCanvasRef, overTreeCanvasRef }, sceneryEnabled);
  const search = useTreeState((state) => state.search);
  const activeDrag = useTreeState((state) => state.activeDrag);
  const fitRequested = useTreeState((state) => state.fitRequested);

  const matchIds = useMemo(() => matchingNodeIds(document, search), [document, search]);
  const brokenIds = useMemo(() => brokenNodeIds(document), [document]);
  const hoveredSocket = useMemo(() => {
    const node = hoveredNodeId ? nodeById(document, hoveredNodeId) : undefined;
    return node && tierOf(typeById(document, node.type)) === 'SOCKET' ? node : null;
  }, [document, hoveredNodeId]);

  useEffect(() => {
    const frame = frameRef.current;
    if (!frame) {
      return;
    }
    const observer = new ResizeObserver(() => {
      store.setState({ canvasSize: { width: frame.clientWidth, height: frame.clientHeight } });
      measuredRef.current = true;
      if (store.getState().fitRequested) {
        actions.fitToScreen();
        store.setState({ fitRequested: false });
      }
    });
    observer.observe(frame);
    const zoomWithWheel = (event: WheelEvent) => {
      event.preventDefault();
      const rect = frame.getBoundingClientRect();
      actions.zoomAtPoint(event.deltaY < 0 ? 1.1 : 0.9, event.clientX - rect.left, event.clientY - rect.top);
    };
    frame.addEventListener('wheel', zoomWithWheel, { passive: false });
    return () => {
      observer.disconnect();
      frame.removeEventListener('wheel', zoomWithWheel);
    };
  }, [store, actions]);

  useEffect(() => {
    if (fitRequested && measuredRef.current) {
      actions.fitToScreen();
      store.setState({ fitRequested: false });
    }
  }, [fitRequested, store, actions]);

  useEffect(() => {
    const screenToWorld = (clientX: number, clientY: number): Point => {
      const rect = frameRef.current?.getBoundingClientRect();
      const { view: currentView } = store.getState();
      const left = rect?.left ?? 0;
      const top = rect?.top ?? 0;
      const centerX = (rect?.width ?? 0) / 2 + currentView.panX;
      const centerY = (rect?.height ?? 0) / 2 + currentView.panY;
      return { x: (clientX - left - centerX) / currentView.zoom, y: (clientY - top - centerY) / currentView.zoom };
    };

    const onPointerMove = (event: PointerEvent) => {
      const drag = dragRef.current;
      if (!drag || drag.kind === 'toggleSelected') {
        return;
      }
      if (drag.kind === 'marquee') {
        const rect = frameRef.current?.getBoundingClientRect();
        store.setState({
          activeDrag: {
            kind: 'marquee',
            startX: drag.startClientX - (rect?.left ?? 0),
            startY: drag.startClientY - (rect?.top ?? 0),
            currentX: event.clientX - (rect?.left ?? 0),
            currentY: event.clientY - (rect?.top ?? 0),
          },
        });
        return;
      }
      if (drag.kind === 'pan') {
        if (Math.hypot(event.clientX - drag.startClientX, event.clientY - drag.startClientY) >= MOVE_THRESHOLD_PIXELS) {
          drag.panned = true;
        }
        store.setState((state) => ({
          view: { ...state.view, panX: drag.startPanX + (event.clientX - drag.startClientX), panY: drag.startPanY + (event.clientY - drag.startClientY) },
        }));
        return;
      }
      const world = screenToWorld(event.clientX, event.clientY);
      if (drag.kind === 'curve') {
        editDocument((draft) => setCurveControl(draft, drag.a, drag.b, Math.round(world.x), Math.round(world.y)));
      } else if (drag.kind === 'move') {
        applyMove(editDocument, drag, world, event);
      } else if (drag.kind === 'decorationHandle') {
        applyDecorationHandleDrag(editDocument, drag.id, drag.handle, world);
      } else {
        applyAnchorHandleDrag(editDocument, drag.kind, drag.id, world, isPrecise(event));
      }
    };

    const finishMarquee = (drag: { startClientX: number; startClientY: number }, event: PointerEvent) => {
      const start = screenToWorld(drag.startClientX, drag.startClientY);
      const end = screenToWorld(event.clientX, event.clientY);
      const inside = (item: { x: number; y: number }) =>
        item.x >= Math.min(start.x, end.x) && item.x <= Math.max(start.x, end.x) && item.y >= Math.min(start.y, end.y) && item.y <= Math.max(start.y, end.y);
      const current = store.getState().document;
      setSelection({
        nodes: current.nodes.filter(inside).map((node) => node.id),
        anchors: current.anchors.filter(inside).map((anchor) => anchor.id),
        decorations: current.decorations.filter(inside).map((decoration) => decoration.id),
      });
    };

    const onPointerUp = (event: PointerEvent) => {
      const drag = dragRef.current;
      dragRef.current = null;
      if (!drag) {
        return;
      }
      const released = event.type === 'pointerup';
      if (drag.kind === 'marquee') {
        finishMarquee(drag, event);
      } else if (drag.kind === 'curve' && !isPrecise(event)) {
        editDocument((draft) => snapCurveToStraightIfClose(draft, drag.a, drag.b));
      } else if (drag.kind === 'pan' && !drag.panned && released) {
        clearSelection();
      } else if (drag.kind === 'toggleSelected' && released) {
        toggleSelected(drag.pressed.kind, drag.pressed.id);
      } else if (drag.kind === 'move' && drag.selectOnRelease && !drag.moved && released) {
        selectOnly(drag.selectOnRelease.kind, drag.selectOnRelease.id);
      }
      store.setState({ activeDrag: null });
    };

    window.addEventListener('pointermove', onPointerMove);
    window.addEventListener('pointerup', onPointerUp);
    window.addEventListener('pointercancel', onPointerUp);
    return () => {
      window.removeEventListener('pointermove', onPointerMove);
      window.removeEventListener('pointerup', onPointerUp);
      window.removeEventListener('pointercancel', onPointerUp);
    };
  }, [store, editDocument, setSelection, selectOnly, toggleSelected, clearSelection]);

  const worldPoint = (clientX: number, clientY: number): Point => {
    const rect = frameRef.current?.getBoundingClientRect();
    const centerX = (rect?.width ?? 0) / 2 + view.panX;
    const centerY = (rect?.height ?? 0) / 2 + view.panY;
    return { x: (clientX - (rect?.left ?? 0) - centerX) / view.zoom, y: (clientY - (rect?.top ?? 0) - centerY) / view.zoom };
  };

  const beginDrag = (drag: DragState, event: ReactPointerEvent) => {
    dragRef.current = drag;
    svgRef.current?.setPointerCapture(event.pointerId);
  };

  const beginMove = (event: ReactPointerEvent, moving: Selection, selectOnRelease: PressedObject | null) => {
    const currentDocument = store.getState().document;
    const nodeIds = new Set(moving.nodes);
    beginDrag(
      {
        kind: 'move',
        startWorld: worldPoint(event.clientX, event.clientY),
        startClientX: event.clientX,
        startClientY: event.clientY,
        nodes: positionsOf(currentDocument.nodes, moving.nodes),
        anchors: positionsOf(currentDocument.anchors, moving.anchors),
        decorations: positionsOf(currentDocument.decorations, moving.decorations),
        curves: currentDocument.curves.filter((curve) => nodeIds.has(curve.a) || nodeIds.has(curve.b)).map((curve) => ({ ...curve })),
        moved: false,
        selectOnRelease,
      },
      event,
    );
    store.setState({ activeDrag: { kind: 'move', anchorIds: moving.anchors, decorationIds: moving.decorations } });
  };

  const pressSelectable = (kind: SelectionKind, id: string, event: ReactPointerEvent) => {
    const pressed = { kind, id };
    if (event.shiftKey) {
      beginDrag({ kind: 'toggleSelected', pressed }, event);
      return;
    }
    const selection = store.getState().selection;
    if (selection[kind].includes(id)) {
      beginMove(event, selection, null);
    } else {
      beginMove(event, { ...EMPTY_SELECTION, [kind]: [id] }, pressed);
    }
  };

  const pressHandle = (kind: HandleKind, id: string, event: ReactPointerEvent) => {
    beginDrag({ kind, id }, event);
    store.setState({ activeDrag: { kind, id } });
  };

  const pressBackground = (event: ReactPointerEvent) => {
    const world = worldPoint(event.clientX, event.clientY);
    const x = Math.round(world.x);
    const y = Math.round(world.y);
    if (mode === 'add') {
      onRequestAddNode(x, y);
    } else if (mode === 'addAnchor') {
      actions.addAnchorAt(x, y);
    } else if (mode === 'addDecoration') {
      actions.addDecorationAt(store.getState().pendingDecorationKind, x, y, vocabulary.data, staticImages.data?.[0] ?? null);
    } else if (event.shiftKey) {
      beginDrag({ kind: 'marquee', startClientX: event.clientX, startClientY: event.clientY }, event);
    } else {
      beginDrag({ kind: 'pan', startClientX: event.clientX, startClientY: event.clientY, startPanX: view.panX, startPanY: view.panY, panned: false }, event);
    }
  };

  const onPointerDown = (event: ReactPointerEvent<SVGSVGElement>) => {
    if (event.button === 2) {
      return;
    }
    const target = event.target as SVGElement;
    const data = target.dataset;
    if (data.nodeId) {
      if (mode === 'add') {
        return;
      }
      const selectedNodes = store.getState().selection.nodes;
      if ((event.ctrlKey || event.metaKey) && selectedNodes.length === 1 && selectedNodes[0] !== data.nodeId) {
        actions.toggleLink(selectedNodes[0], data.nodeId);
        return;
      }
      pressSelectable('nodes', data.nodeId, event);
    } else if (data.curveA && data.curveB) {
      beginDrag({ kind: 'curve', a: data.curveA, b: data.curveB }, event);
      store.setState({ activeDrag: { kind: 'curve', key: curveKey(data.curveA, data.curveB) } });
    } else if (data.anchorId) {
      pressSelectable('anchors', data.anchorId, event);
    } else if (data.decorationId) {
      pressSelectable('decorations', data.decorationId, event);
    } else if (data.decorationHandle && data.decorationHandleOf) {
      const drag = { kind: 'decorationHandle' as const, id: data.decorationHandleOf, handle: data.decorationHandle };
      beginDrag(drag, event);
      store.setState({ activeDrag: drag });
    } else if (data.anchorResize) {
      pressHandle('anchorResize', data.anchorResize, event);
    } else if (data.anchorRotate) {
      pressHandle('anchorRotate', data.anchorRotate, event);
    } else if (!data.anchorShapeCycle && target === svgRef.current) {
      pressBackground(event);
    }
  };

  const onPointerOver = (event: ReactPointerEvent<SVGSVGElement>) => {
    if (!dragRef.current) {
      setHoveredNodeId((event.target as SVGElement).dataset.nodeId ?? null);
    }
  };

  const onClick = (event: ReactMouseEvent<SVGSVGElement>) => {
    const anchorId = (event.target as SVGElement).dataset.anchorShapeCycle;
    if (anchorId) {
      cycleAnchorShape(editDocument, anchorId);
    }
  };

  const showAnchorHandles = mode === 'select' || mode === 'addAnchor';
  const showDecorationHandles = mode === 'select' || mode === 'addDecoration';
  const rootTransform = `translate(${canvasSize.width / 2 + view.panX},${canvasSize.height / 2 + view.panY}) scale(${view.zoom})`;
  const handleScale = 1 / Math.max(view.zoom, 1);
  const marquee = activeDrag?.kind === 'marquee' ? activeDrag : null;

  return (
    <div ref={frameRef} className={`${classes.canvasFrame} ${MODE_CLASSES[mode] ?? ''}`}>
      {sceneryEnabled ? <canvas ref={behindTreeCanvasRef} className={classes.sceneryBehindTree} aria-hidden /> : null}
      <svg ref={svgRef} className={classes.stage} onPointerDown={onPointerDown} onPointerOver={onPointerOver} onPointerLeave={() => setHoveredNodeId(null)} onClick={onClick} onContextMenu={(event) => event.preventDefault()}>
        <IconClipDefinitions />
        <g transform={rootTransform}>
          <DecorationLayer decorations={document.decorations} selectedIds={selection.decorations} sceneryPainted={sceneryPainted} />
          <AnchorRingLayer anchors={document.anchors} selectedIds={selection.anchors} />
          <EdgeLayer
            nodes={document.nodes}
            curves={document.curves}
            hiddenConnectors={document.hiddenConnectors}
            showCurveHandles={mode === 'select'}
            activeCurveKey={activeDrag?.kind === 'curve' ? activeDrag.key : null}
            handleScale={handleScale}
          />
          {hoveredSocket && nodeRadii.data ? (
            <SocketRadiusLayer socket={hoveredSocket} nodes={document.nodes} types={document.types} radii={nodeRadii.data} zoom={view.zoom} />
          ) : null}
          <NodeLayer nodes={document.nodes} types={document.types} selectedIds={selection.nodes} matchIds={matchIds} brokenIds={brokenIds} />
          {showLabels ? <LabelLayer nodes={document.nodes} types={document.types} matchIds={matchIds} /> : null}
          {showAnchorHandles ? <AnchorHandleLayer items={document.anchors} selectedIds={selection.anchors} activeDrag={activeDrag} handleScale={handleScale} /> : null}
          {showDecorationHandles ? <DecorationHandleLayer decorations={document.decorations} selectedIds={selection.decorations} activeDrag={activeDrag} handleScale={handleScale} /> : null}
        </g>
        {marquee ? (
          <rect
            className={classes.marquee}
            x={Math.min(marquee.startX, marquee.currentX)}
            y={Math.min(marquee.startY, marquee.currentY)}
            width={Math.abs(marquee.currentX - marquee.startX)}
            height={Math.abs(marquee.currentY - marquee.startY)}
          />
        ) : null}
      </svg>
      {sceneryEnabled ? <canvas ref={overTreeCanvasRef} className={classes.sceneryOverTree} aria-hidden /> : null}
      <CanvasOverlays />
    </div>
  );
}
