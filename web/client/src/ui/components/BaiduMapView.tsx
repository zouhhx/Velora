import { useEffect, useRef, useState } from 'react';
import { haversineM, wgs84ToBd09 } from '../../domain/coordUtil';
import type { SlmColors } from '../theme/tokens';
import { MapBackdrop } from './MapBackdrop';

// 1:1 port of Android MapScreen.kt zoom continuity constants:
// Portrait corner map renders at zoom 18 downscaled by 0.38 -> detail zoom = 18 + log2(0.38) = 16.604.
// Landscape home is translation-only (scale 1) -> detail zoom = 18.
export const HOME_MAP_ZOOM = 18;

export function detailMapZoom(homeScale: number): number {
  const safeScale = Math.max(0.1, Math.min(2, homeScale));
  return HOME_MAP_ZOOM + Math.log2(safeScale);
}

interface BMapGLPoint {
  lng: number;
  lat: number;
}

interface BMapGLSize {
  width: number;
  height: number;
}

interface BMapGLIcon {
  imageSize?: BMapGLSize;
}

interface BMapGLMarker {
  setPosition(pt: BMapGLPoint): void;
  setIcon(icon: BMapGLIcon): void;
}

interface BMapGLMap {
  centerAndZoom(pt: BMapGLPoint, zoom: number): void;
  panTo(pt: BMapGLPoint, opts?: { noAnimation?: boolean }): void;
  setCenter(pt: BMapGLPoint): void;
  setZoom(zoom: number, opts?: { noAnimation?: boolean }): void;
  setTilt(tilt: number): void;
  setHeading(heading: number): void;
  enableDragging(): void;
  disableDragging(): void;
  enableScrollWheelZoom(): void;
  disableScrollWheelZoom(): void;
  enableDoubleClickZoom(): void;
  disableDoubleClickZoom(): void;
  enablePinchToZoom(): void;
  disablePinchToZoom(): void;
  disableRotateGestures?: () => void;
  disableTiltGestures?: () => void;
  setTrafficOn(): void;
  setTrafficOff(): void;
  setMapStyleV2(opts: { styleId?: string; styleJson?: unknown[] }): void;
  addOverlay(overlay: BMapGLMarker): void;
  addEventListener(event: string, handler: () => void): void;
  removeEventListener(event: string, handler: () => void): void;
  destroy?: () => void;
}

interface BMapGLNamespace {
  Map: new (container: HTMLElement, opts?: Record<string, unknown>) => BMapGLMap;
  Point: new (lng: number, lat: number) => BMapGLPoint;
  Size: new (w: number, h: number) => BMapGLSize;
  Icon: new (
    url: string,
    size: BMapGLSize,
    opts?: { anchor?: BMapGLSize; imageSize?: BMapGLSize },
  ) => BMapGLIcon;
  Marker: new (pt: BMapGLPoint, opts?: { icon?: BMapGLIcon; enableMassClear?: boolean }) => BMapGLMarker;
}

declare global {
  interface Window {
    BMapGL?: BMapGLNamespace;
    __veloraBMapGLReady?: () => void;
  }
}

/**
 * Curated dark anti-glare BMapGL styleJson aligned with Velora DARK_COLORS.
 * Light mode uses Baidu's default daytime vector theme (styleJson: []).
 */
const VELORA_DARK_MAP_STYLE = [
  { featureType: 'background', elementType: 'geometry', stylers: { color: '#0d0e12ff' } },
  { featureType: 'land', elementType: 'geometry', stylers: { color: '#14161bff' } },
  { featureType: 'water', elementType: 'geometry', stylers: { color: '#0f1b2bff' } },
  { featureType: 'green', elementType: 'geometry', stylers: { color: '#15221aff' } },
  { featureType: 'manmade', elementType: 'geometry', stylers: { color: '#171920ff' } },
  { featureType: 'building', elementType: 'geometry', stylers: { color: '#1c1f27ff' } },
  { featureType: 'highway', elementType: 'geometry.fill', stylers: { color: '#2c3240ff' } },
  { featureType: 'highway', elementType: 'geometry.stroke', stylers: { color: '#1e222cff' } },
  { featureType: 'arterial', elementType: 'geometry.fill', stylers: { color: '#242832ff' } },
  { featureType: 'arterial', elementType: 'geometry.stroke', stylers: { color: '#191c24ff' } },
  { featureType: 'local', elementType: 'geometry.fill', stylers: { color: '#1e2129ff' } },
  { featureType: 'local', elementType: 'geometry.stroke', stylers: { color: '#16181eff' } },
  { featureType: 'railway', elementType: 'geometry', stylers: { color: '#222630ff' } },
  { featureType: 'subway', elementType: 'geometry', stylers: { color: '#222630ff' } },
  { featureType: 'districtlabel', elementType: 'labels.text.fill', stylers: { color: '#9a9da8ff' } },
  { featureType: 'districtlabel', elementType: 'labels.text.stroke', stylers: { color: '#0d0e12ff' } },
  { featureType: 'poilabel', elementType: 'labels.text.fill', stylers: { color: '#848894ff' } },
  { featureType: 'poilabel', elementType: 'labels.text.stroke', stylers: { color: '#0d0e12ff' } },
  { featureType: 'road', elementType: 'labels.text.fill', stylers: { color: '#8e929eff' } },
  { featureType: 'road', elementType: 'labels.text.stroke', stylers: { color: '#0d0e12ff' } },
  { featureType: 'administrative', elementType: 'labels.text.fill', stylers: { color: '#8e929eff' } },
];

let loadedAk = '';
let loadPromise: Promise<BMapGLNamespace | null> | null = null;

function loadBMapGL(ak: string): Promise<BMapGLNamespace | null> {
  const cleanAk = ak.trim();
  if (!cleanAk || typeof window === 'undefined' || typeof document === 'undefined') {
    return Promise.resolve(null);
  }
  if (window.BMapGL && loadedAk === cleanAk) {
    return Promise.resolve(window.BMapGL);
  }
  if (loadPromise && loadedAk === cleanAk) {
    return loadPromise;
  }

  loadedAk = cleanAk;
  loadPromise = new Promise<BMapGLNamespace | null>((resolve) => {
    const timeoutId = window.setTimeout(() => {
      resolve(window.BMapGL ?? null);
    }, 10_000);

    window.__veloraBMapGLReady = () => {
      window.clearTimeout(timeoutId);
      resolve(window.BMapGL ?? null);
    };

    const existing = document.getElementById('velora-bmapgl-sdk');
    if (existing) existing.remove();

    const script = document.createElement('script');
    script.id = 'velora-bmapgl-sdk';
    script.async = true;
    script.src = `https://api.map.baidu.com/api?type=webgl&v=1.0&ak=${encodeURIComponent(cleanAk)}&callback=__veloraBMapGLReady`;
    script.onerror = () => {
      window.clearTimeout(timeoutId);
      loadPromise = null;
      loadedAk = '';
      resolve(null);
    };
    document.head.appendChild(script);
  });

  return loadPromise;
}

function buildLocationDotDataUrl(accentColor: string): string {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="36" height="36" viewBox="0 0 36 36">
    <circle cx="18" cy="18" r="18" fill="${accentColor}" fill-opacity="0.20"/>
    <circle cx="18" cy="18" r="9.7" fill="${accentColor}" stroke="#FFFFFF" stroke-width="3.2"/>
  </svg>`;
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
}

export interface BaiduMapViewProps {
  ak: string;
  latitude: number;
  longitude: number;
  hasPosition: boolean;
  follow: boolean;
  accuracyM: number;
  expanded: boolean;
  interactive: boolean;
  homeScale: number;
  landscape: boolean;
  darkMap: boolean;
  trafficEnabled: boolean;
  recenterKey: number;
  colors: SlmColors;
}

export function BaiduMapView({
  ak,
  latitude,
  longitude,
  hasPosition,
  follow,
  accuracyM,
  expanded,
  interactive,
  homeScale,
  landscape,
  darkMap,
  trafficEnabled,
  recenterKey,
  colors,
}: BaiduMapViewProps) {
  const hostRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<BMapGLMap | null>(null);
  const bmapNsRef = useRef<BMapGLNamespace | null>(null);
  const markerRef = useRef<BMapGLMarker | null>(null);
  const initializedPosRef = useRef(false);
  const lastFollowedPosRef = useRef<{ lat: number; lng: number } | null>(null);
  const userDetachedRef = useRef(false);
  const interactiveRef = useRef(interactive);
  interactiveRef.current = interactive;

  const [sdkReady, setSdkReady] = useState(false);
  const [mapRevealed, setMapRevealed] = useState(false);

  const detailZoom = detailMapZoom(homeScale);

  // Load BMapGL script whenever AK is configured
  useEffect(() => {
    let cancelled = false;
    if (!ak.trim()) {
      setSdkReady(false);
      setMapRevealed(false);
      return;
    }
    loadBMapGL(ak).then((ns) => {
      if (cancelled) return;
      bmapNsRef.current = ns;
      setSdkReady(ns !== null);
    });
    return () => {
      cancelled = true;
    };
  }, [ak]);

  // Instantiate BMapGL Map once SDK is ready
  useEffect(() => {
    const container = hostRef.current;
    const BMapGL = bmapNsRef.current;
    if (!sdkReady || !container || !BMapGL) return;

    const map = new BMapGL.Map(container, {
      enableRotate: false,
      enableTilt: false,
    });
    mapRef.current = map;
    initializedPosRef.current = false;
    userDetachedRef.current = false;

    const handleDragStart = () => {
      if (interactiveRef.current) {
        userDetachedRef.current = true;
      }
    };
    map.addEventListener('dragstart', handleDragStart);

    // Seed with a neutral center until real GPS arrives (kept opacity 0 until positioned)
    map.centerAndZoom(new BMapGL.Point(118.7969, 32.0603), HOME_MAP_ZOOM);
    map.setTilt(0);
    map.setHeading(0);
    map.disableDragging();
    map.disableScrollWheelZoom();
    map.disableDoubleClickZoom();
    map.disablePinchToZoom();

    return () => {
      try {
        map.removeEventListener('dragstart', handleDragStart);
        map.destroy?.();
      } catch {
        // Ignore SDK teardown exceptions
      }
      mapRef.current = null;
      markerRef.current = null;
      initializedPosRef.current = false;
      setMapRevealed(false);
    };
  }, [sdkReady]);

  // Sync map theme (light default vs Velora dark styleJson)
  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    try {
      if (darkMap) {
        map.setMapStyleV2({ styleJson: VELORA_DARK_MAP_STYLE });
      } else {
        map.setMapStyleV2({ styleJson: [] });
      }
    } catch {
      // Ignore style apply failure on uninitialized map
    }
  }, [darkMap, sdkReady]);

  // Sync location dot icon color when theme accent changes
  useEffect(() => {
    const BMapGL = bmapNsRef.current;
    const marker = markerRef.current;
    if (!BMapGL || !marker) return;
    const icon = new BMapGL.Icon(buildLocationDotDataUrl(colors.accent), new BMapGL.Size(36, 36), {
      anchor: new BMapGL.Size(18, 18),
      imageSize: new BMapGL.Size(36, 36),
    });
    marker.setIcon(icon);
  }, [colors.accent]);

  // Sync map gesture interactivity
  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    if (interactive) {
      map.enableDragging();
      map.enableScrollWheelZoom();
      map.enableDoubleClickZoom();
      map.enablePinchToZoom();
    } else {
      map.disableDragging();
      map.disableScrollWheelZoom();
      map.disableDoubleClickZoom();
      map.disablePinchToZoom();
    }
  }, [interactive, sdkReady]);

  // Sync zoom level between corner preview (18) and expanded detail (18 + log2(homeScale))
  useEffect(() => {
    const map = mapRef.current;
    if (!map || !initializedPosRef.current) return;
    if (!expanded) {
      userDetachedRef.current = false;
      if (hasPosition) {
        const BMapGL = bmapNsRef.current;
        if (BMapGL) {
          const bd = wgs84ToBd09(latitude, longitude);
          map.panTo(new BMapGL.Point(bd.lng, bd.lat));
        }
      }
      map.setZoom(HOME_MAP_ZOOM);
    } else {
      map.setZoom(detailZoom);
    }
  }, [expanded, detailZoom, sdkReady]);

  // Sync traffic layer (strictly off when collapsed on home screen)
  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    try {
      if (expanded && trafficEnabled) {
        map.setTrafficOn();
      } else {
        map.setTrafficOff();
      }
    } catch {
      // Ignore if tiles not ready yet
    }
  }, [expanded, trafficEnabled, sdkReady]);

  // Update blue location dot & follow GPS with accuracy deadband
  useEffect(() => {
    const map = mapRef.current;
    const BMapGL = bmapNsRef.current;
    if (!map || !BMapGL || !hasPosition) return;

    const bd = wgs84ToBd09(latitude, longitude);
    const pt = new BMapGL.Point(bd.lng, bd.lat);

    if (!markerRef.current) {
      const icon = new BMapGL.Icon(
        buildLocationDotDataUrl(colors.accent),
        new BMapGL.Size(36, 36),
        {
          anchor: new BMapGL.Size(18, 18),
          imageSize: new BMapGL.Size(36, 36),
        },
      );
      const marker = new BMapGL.Marker(pt, { icon, enableMassClear: false });
      map.addOverlay(marker);
      markerRef.current = marker;
    } else {
      markerRef.current.setPosition(pt);
    }

    if (!initializedPosRef.current) {
      initializedPosRef.current = true;
      lastFollowedPosRef.current = { lat: latitude, lng: longitude };
      map.centerAndZoom(pt, expanded ? detailZoom : HOME_MAP_ZOOM);
      setMapRevealed(true);
      return;
    }

    if (follow && !userDetachedRef.current) {
      const prev = lastFollowedPosRef.current;
      const deadbandM = Math.max(4, Math.min(25, (accuracyM || 0) * 0.4));
      if (!prev || haversineM(prev.lat, prev.lng, latitude, longitude) >= deadbandM) {
        lastFollowedPosRef.current = { lat: latitude, lng: longitude };
        map.panTo(pt);
      }
    }
  }, [hasPosition, latitude, longitude, follow, accuracyM, expanded, detailZoom, colors.accent, sdkReady]);

  // Explicit one-tap recenter
  useEffect(() => {
    if (recenterKey === 0) return;
    const map = mapRef.current;
    const BMapGL = bmapNsRef.current;
    if (!map || !BMapGL || !hasPosition) return;
    userDetachedRef.current = false;
    const bd = wgs84ToBd09(latitude, longitude);
    const pt = new BMapGL.Point(bd.lng, bd.lat);
    lastFollowedPosRef.current = { lat: latitude, lng: longitude };
    map.panTo(pt);
    map.setZoom(detailZoom);
  }, [recenterKey]);

  return (
    <div
      style={{
        position: 'absolute',
        inset: 0,
        backgroundColor: colors.mapBg,
        overflow: 'hidden',
      }}
    >
      <MapBackdrop colors={colors} landscape={landscape} />
      <div
        ref={hostRef}
        className="velora-bmap-host"
        style={{
          position: 'absolute',
          inset: 0,
          opacity: mapRevealed ? 1 : 0,
          transition: 'opacity 280ms ease-out',
        }}
      />
    </div>
  );
}
