import { useEffect, useMemo, useRef, useState } from 'react';
import type { CruiseUiState } from '../../domain/cruiseUiState';
import { type GpsSample, gpsHasPosition } from '../../domain/models';
import {
  buildExternalNavOptions,
  detectNavPlatform,
  launchExternalNav,
} from '../../services/externalNav';
import { CruiseContent } from '../screens/CruiseContent';
import {
  SLM_MOTION,
  type SlmColors,
  prefersReducedMotion,
  stepSpring,
} from '../theme/tokens';
import { BaiduMapView } from './BaiduMapView';
import { MiniLimitSign } from './LimitSign';
import { SettingsButton, SlmDialog } from './SlmControls';
import { TrafficLightCapsule } from './TrafficLightCapsule';

export interface MapTransitionLayerProps {
  cruiseState: CruiseUiState;
  gpsSample: GpsSample;
  browserMapAk: string;
  darkMap: boolean;
  trafficEnabled: boolean;
  mapExpanded: boolean;
  colors: SlmColors;
  onExpandMap: () => void;
  onCollapseMap: () => void;
  onToggleTraffic: () => void;
  onOpenSettings: () => void;
}

/**
 * Computes progressive CSS mask-image on the full-viewport outer wrapper so the
 * top-right feathered mini-map smoothly unveils to full screen while the inner
 * BMapGL canvas stays 100%x100% (scale 1.0) at all times.
 *
 * At fadeAlpha = 1 (collapsed portrait):
 *   visible right corner x in [62%..100%] (feathered 62%->78%), y in [0%..38%] (feathered 29.6%->38%).
 * At fadeAlpha = 0 (expanded): returns 'none' (zero mask compositing cost).
 */
export function buildMapFeatherMask(fadeAlpha: number, landscape: boolean): string {
  const a = Math.max(0, Math.min(1, fadeAlpha));
  if (a <= 0.001) return 'none';
  if (landscape) {
    const hStart = (50 * a).toFixed(3);
    const hMid = (56.5 * a).toFixed(3);
    const hEnd = (71 * a).toFixed(3);
    return `linear-gradient(to right, rgba(0,0,0,0) 0%, rgba(0,0,0,0) ${hStart}%, rgba(0,0,0,0.5) ${hMid}%, #000 ${hEnd}%, #000 100%)`;
  }
  const hStart = (62 * a).toFixed(3);
  const hMid = (67 * a).toFixed(3);
  const hEnd = (78 * a).toFixed(3);
  const vStart = (100 - 70.4 * a).toFixed(3);
  const vMid = (100 - 65.8 * a).toFixed(3);
  const vEnd = (100 - 62 * a).toFixed(3);
  const horiz = `linear-gradient(to right, rgba(0,0,0,0) 0%, rgba(0,0,0,0) ${hStart}%, rgba(0,0,0,0.5) ${hMid}%, #000 ${hEnd}%, #000 100%)`;
  const vert = `linear-gradient(to bottom, #000 0%, #000 ${vStart}%, rgba(0,0,0,0.5) ${vMid}%, rgba(0,0,0,0) ${vEnd}%, rgba(0,0,0,0) 100%)`;
  return `${horiz}, ${vert}`;
}

export function MapTransitionLayer({
  cruiseState,
  gpsSample,
  browserMapAk,
  darkMap,
  trafficEnabled,
  mapExpanded,
  colors,
  onExpandMap,
  onCollapseMap,
  onToggleTraffic,
  onOpenSettings,
}: MapTransitionLayerProps) {
  const hostRef = useRef<HTMLDivElement | null>(null);
  const maskLayerRef = useRef<HTMLDivElement | null>(null);
  const mapLayerRef = useRef<HTMLDivElement | null>(null);
  const cruiseLayerRef = useRef<HTMLDivElement | null>(null);
  const wakeRef = useRef<(() => void) | null>(null);

  const [viewport, setViewport] = useState(() => ({
    width: typeof window !== 'undefined' ? window.innerWidth : 390,
    height: typeof window !== 'undefined' ? window.innerHeight : 844,
  }));
  const [mapSettled, setMapSettled] = useState(false);
  const [recenterKey, setRecenterKey] = useState(0);
  const [showNavPicker, setShowNavPicker] = useState(false);

  useEffect(() => {
    const el = hostRef.current;
    if (!el) return;
    const sync = () => {
      const rect = el.getBoundingClientRect();
      if (rect.width > 0 && rect.height > 0) {
        setViewport({ width: rect.width, height: rect.height });
      }
    };
    sync();
    if (typeof ResizeObserver !== 'undefined') {
      const ro = new ResizeObserver(sync);
      ro.observe(el);
      return () => ro.disconnect();
    }
    window.addEventListener('resize', sync);
    return () => window.removeEventListener('resize', sync);
  }, []);

  const landscape = viewport.width > viewport.height;

  const animRef = useRef({
    progress: mapExpanded ? 1 : 0,
    progressVel: 0,
    targetProgress: mapExpanded ? 1 : 0,
    pressScale: 1,
    pressVel: 0,
    targetPress: 1,
    landscape,
  });

  useEffect(() => {
    const a = animRef.current;
    a.targetProgress = mapExpanded ? 1 : 0;
    a.landscape = landscape;
    if (!mapExpanded) {
      setMapSettled(false);
      setShowNavPicker(false);
    }
    if (prefersReducedMotion()) {
      a.progress = a.targetProgress;
      a.progressVel = 0;
      a.pressScale = 1;
      a.pressVel = 0;
      setMapSettled(mapExpanded);
    }
    wakeRef.current?.();
  }, [mapExpanded, landscape]);

  useEffect(() => {
    let rafId: number | null = null;
    let lastTs = performance.now();

    const applyVisuals = () => {
      const a = animRef.current;
      const p = Math.max(0, Math.min(1, a.progress));
      const fadeAlpha = 1 - p;
      const press = p < 0.05 ? a.pressScale : 1;

      const maskEl = maskLayerRef.current;
      if (maskEl) {
        const mask = buildMapFeatherMask(fadeAlpha, a.landscape);
        maskEl.style.maskImage = mask;
        maskEl.style.webkitMaskImage = mask;
        if (mask === 'none') {
          maskEl.style.maskComposite = '';
          (maskEl.style as CSSStyleDeclaration & { webkitMaskComposite?: string }).webkitMaskComposite = '';
        } else if (!a.landscape) {
          maskEl.style.maskComposite = 'intersect';
          (maskEl.style as CSSStyleDeclaration & { webkitMaskComposite?: string }).webkitMaskComposite = 'source-in';
        }
        maskEl.style.transformOrigin = a.landscape ? '100% 50%' : '100% 0%';
        maskEl.style.transform =
          Math.abs(press - 1) > 0.0005 ? `scale(${press.toFixed(4)})` : 'none';
      }

      // Inner map stays 100%x100% (scale 1.0) at all times; pure GPU translate3d glides
      // the blue location dot from top-right corner (81%, 19%) to center (50%, 50%).
      const mapEl = mapLayerRef.current;
      if (mapEl) {
        if (fadeAlpha <= 0.0005) {
          mapEl.style.transform = 'none';
        } else if (a.landscape) {
          const tx = 25 * fadeAlpha;
          mapEl.style.transform = `translate3d(${tx.toFixed(3)}%, 0, 0)`;
        } else {
          const tx = 31 * fadeAlpha;
          const ty = -31 * fadeAlpha;
          mapEl.style.transform = `translate3d(${tx.toFixed(3)}%, ${ty.toFixed(3)}%, 0)`;
        }
      }

      const cruiseEl = cruiseLayerRef.current;
      if (cruiseEl) {
        const cruiseAlpha = Math.max(0, Math.min(1, 1 - p * 1.15));
        const cruiseScale = 1 - 0.02 * p;
        cruiseEl.style.opacity = cruiseAlpha.toFixed(4);
        cruiseEl.style.transform = `scale(${cruiseScale.toFixed(4)})`;
        cruiseEl.style.visibility = cruiseAlpha > 0.002 ? 'visible' : 'hidden';
      }
    };

    const tick = (now: number) => {
      rafId = null;
      const dtSec = Math.max(0, Math.min(0.05, (now - lastTs) / 1000));
      lastTs = now;
      const a = animRef.current;
      const reduced = prefersReducedMotion();

      let pSettled = true;
      let pressSettled = true;

      if (!reduced) {
        const nextP = stepSpring(
          a.progress,
          a.progressVel,
          a.targetProgress,
          SLM_MOTION.mapTransitionSpring,
          dtSec,
        );
        a.progress = nextP.value;
        a.progressVel = nextP.velocity;
        pSettled = nextP.settled;

        const nextPress = stepSpring(
          a.pressScale,
          a.pressVel,
          a.targetPress,
          SLM_MOTION.pressSpring,
          dtSec,
        );
        a.pressScale = nextPress.value;
        a.pressVel = nextPress.velocity;
        pressSettled = nextPress.settled;
      }

      applyVisuals();

      if (pSettled && a.targetProgress === 1) {
        setMapSettled(true);
      }

      if (!pSettled || !pressSettled) {
        rafId = window.requestAnimationFrame(tick);
      }
    };

    const wake = () => {
      if (rafId !== null) return;
      lastTs = performance.now();
      rafId = window.requestAnimationFrame(tick);
    };

    wakeRef.current = wake;
    applyVisuals();
    wake();

    return () => {
      wakeRef.current = null;
      if (rafId !== null) window.cancelAnimationFrame(rafId);
    };
  }, []);

  const setCornerPressed = (pressed: boolean) => {
    if (mapExpanded || prefersReducedMotion()) return;
    animRef.current.targetPress = pressed ? 0.985 : 1;
    wakeRef.current?.();
  };

  const hasPosition = gpsHasPosition(gpsSample);

  const navPlatform = useMemo(() => detectNavPlatform(), []);
  const navOptions = useMemo(
    () =>
      buildExternalNavOptions(
        navPlatform,
        hasPosition ? { lat: gpsSample.latitude, lng: gpsSample.longitude } : null,
      ),
    [navPlatform, hasPosition, gpsSample.latitude, gpsSample.longitude],
  );

  const over = cruiseState.showSpeed && (cruiseState.overSpeed === 'OVER' || cruiseState.overSpeed === 'SEVERE');
  const hasValidLimit = cruiseState.limit !== null && cruiseState.limit > 0;

  return (
    <div
      ref={hostRef}
      style={{
        position: 'relative',
        width: '100%',
        height: '100%',
        backgroundColor: colors.bg,
        overflow: 'hidden',
      }}
    >
      {/* Outer feathered reveal wrapper + inner 100%x100% persistent map layer (zero CSS scale) */}
      <div
        ref={maskLayerRef}
        style={{
          position: 'absolute',
          inset: 0,
          overflow: 'hidden',
          willChange: 'transform',
          pointerEvents: mapExpanded ? 'auto' : 'none',
          zIndex: 1,
        }}
      >
        <div
          ref={mapLayerRef}
          style={{
            position: 'absolute',
            inset: 0,
            willChange: 'transform',
          }}
        >
          <BaiduMapView
            ak={browserMapAk}
            latitude={gpsSample.latitude}
            longitude={gpsSample.longitude}
            hasPosition={hasPosition}
            follow={cruiseState.showCruiseData}
            accuracyM={gpsSample.accuracyM}
            expanded={mapExpanded}
            interactive={mapSettled}
            landscape={landscape}
            darkMap={darkMap}
            trafficEnabled={trafficEnabled}
            recenterKey={recenterKey}
            colors={colors}
          />
        </div>
      </div>

      {/* Home Cruise Layer + top-right borderless map hit-box */}
      <div
        ref={cruiseLayerRef}
        style={{
          position: 'absolute',
          inset: 0,
          zIndex: 10,
          pointerEvents: mapExpanded ? 'none' : 'auto',
          willChange: 'transform, opacity',
        }}
      >
        {landscape ? (
          <div style={{ display: 'flex', width: '100%', height: '100%' }}>
            <div style={{ width: '50%', height: '100%' }}>
              <CruiseContent state={cruiseState} colors={colors} />
            </div>
            <div style={{ width: '50%', height: '100%' }} />
          </div>
        ) : (
          <CruiseContent state={cruiseState} colors={colors} />
        )}

        {/* Tap corner map to expand (matches Android CruiseLayer 44%x36% portrait / 50%x100% landscape) */}
        <button
          type="button"
          aria-label="展开地图"
          onPointerDown={() => setCornerPressed(true)}
          onPointerUp={() => setCornerPressed(false)}
          onPointerCancel={() => setCornerPressed(false)}
          onPointerLeave={() => setCornerPressed(false)}
          onClick={() => {
            setCornerPressed(false);
            onExpandMap();
          }}
          style={{
            position: 'absolute',
            top: landscape ? 0 : 'env(safe-area-inset-top, 0px)',
            right: 0,
            width: landscape ? '50%' : '44%',
            height: landscape ? '100%' : '36%',
            border: 'none',
            background: 'transparent',
            padding: 0,
            margin: 0,
            cursor: 'pointer',
            zIndex: 15,
            WebkitTapHighlightColor: 'transparent',
          }}
        />
      </div>

      {/* Expanded Map Chrome (1:1 port of Android MapScreen.kt MapChrome with 「去导航」) */}
      <div
        aria-hidden={!mapExpanded}
        style={{
          position: 'absolute',
          inset: 0,
          zIndex: 25,
          opacity: mapExpanded ? 1 : 0,
          transition: mapExpanded
            ? `opacity ${SLM_MOTION.mapFadeInMs}ms cubic-bezier(0.22, 1, 0.36, 1)`
            : `opacity ${SLM_MOTION.mapFadeOutMs}ms ease-out`,
          pointerEvents: 'none',
        }}
      >
        {/* Top toolbar + optional compact traffic light */}
        <div
          style={{
            position: 'absolute',
            top: 'calc(env(safe-area-inset-top, 0px) + 14px)',
            left: 'calc(env(safe-area-inset-left, 0px) + 16px)',
            right: 'calc(env(safe-area-inset-right, 0px) + 16px)',
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'center',
            gap: '8px',
          }}
        >
          <div
            style={{
              width: '100%',
              display: 'flex',
              alignItems: 'center',
              gap: '10px',
              pointerEvents: mapExpanded ? 'auto' : 'none',
            }}
          >
            <CollapseButton onClick={onCollapseMap} colors={colors} />
            <div style={{ flex: 1 }} />
            <button
              type="button"
              onClick={() => setShowNavPicker(true)}
              className="slm-floating-card-strong slm-pressable"
              style={{
                height: '44px',
                borderRadius: '999px',
                padding: '0 16px',
                display: 'inline-flex',
                alignItems: 'center',
                gap: '7px',
                color: colors.text,
                fontSize: '13px',
                lineHeight: '18px',
                fontWeight: 600,
                whiteSpace: 'nowrap',
              }}
            >
              <NavArrowGlyph color={colors.accent} />
              <span>去导航</span>
            </button>
            <SettingsButton onClick={onOpenSettings} colors={colors} />
          </div>

          <div style={{ pointerEvents: 'none' }}>
            <TrafficLightCapsule info={cruiseState.trafficLight} compact fromTop colors={colors} />
          </div>
        </div>

        {/* Bottom-left speed (+ limit) card; tapping collapses map back to cruise */}
        {(cruiseState.showSpeed || hasValidLimit) && (
          <button
            type="button"
            aria-label="返回巡航仪表盘"
            onClick={onCollapseMap}
            className="slm-floating-card-strong slm-pressable"
            style={{
              position: 'absolute',
              left: 'calc(env(safe-area-inset-left, 0px) + 16px)',
              bottom: 'calc(env(safe-area-inset-bottom, 0px) + 18px)',
              borderRadius: '20px',
              padding: '12px 18px',
              display: 'inline-flex',
              alignItems: 'center',
              gap: '14px',
              pointerEvents: mapExpanded ? 'auto' : 'none',
              textAlign: 'left',
            }}
          >
            {cruiseState.showSpeed && (
              <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-start' }}>
                <span
                  className="slm-tabular"
                  style={{
                    fontSize: '36px',
                    lineHeight: 0.95,
                    fontWeight: 300,
                    letterSpacing: '-0.04em',
                    color: over ? colors.red : colors.text,
                    whiteSpace: 'nowrap',
                  }}
                >
                  {cruiseState.speedKmh}
                </span>
                <span
                  style={{
                    marginTop: '3px',
                    paddingLeft: '0.75px',
                    fontSize: '11px',
                    lineHeight: '14px',
                    fontWeight: 500,
                    letterSpacing: '1.5px',
                    color: colors.muted,
                    whiteSpace: 'nowrap',
                  }}
                >
                  KM/H
                </span>
              </div>
            )}
            {hasValidLimit && <MiniLimitSign limit={cruiseState.limit} size={46} colors={colors} />}
          </button>
        )}

        {/* Bottom-right utility stack: traffic toggle + one-tap recenter */}
        <div
          style={{
            position: 'absolute',
            right: 'calc(env(safe-area-inset-right, 0px) + 16px)',
            bottom: 'calc(env(safe-area-inset-bottom, 0px) + 18px)',
            display: 'flex',
            flexDirection: 'column',
            alignItems: 'center',
            gap: '10px',
            pointerEvents: mapExpanded ? 'auto' : 'none',
          }}
        >
          <TrafficToggleButton enabled={trafficEnabled} onClick={onToggleTraffic} colors={colors} />
          <LocateButton onClick={() => setRecenterKey((k) => k + 1)} colors={colors} />
        </div>
      </div>

      {/* Minimalist External Navigation Chooser */}
      {showNavPicker && (
        <SlmDialog
          title="去导航"
          onDismiss={() => setShowNavPicker(false)}
          confirmLabel=""
          dismissLabel="取消"
          hideConfirm
          colors={colors}
          onConfirm={() => setShowNavPicker(false)}
        >
          <div style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
            {navOptions.map((opt) => (
              <button
                key={opt.id}
                type="button"
                onClick={() => {
                  setShowNavPicker(false);
                  launchExternalNav(opt);
                }}
                className="slm-pressable"
                style={{
                  width: '100%',
                  minHeight: '46px',
                  borderRadius: '14px',
                  border: `0.5px solid ${colors.hairlineStrong}`,
                  backgroundColor: colors.surface2,
                  color: colors.text,
                  fontSize: '15px',
                  fontWeight: 500,
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  padding: '0 14px',
                }}
              >
                <span>{opt.label}</span>
                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" aria-hidden="true">
                  <path
                    d="M9 6L15 12L9 18"
                    stroke={colors.muted}
                    strokeWidth="2"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                  />
                </svg>
              </button>
            ))}
          </div>
        </SlmDialog>
      )}
    </div>
  );
}

function CollapseButton({ onClick, colors }: { onClick: () => void; colors: SlmColors }) {
  return (
    <button
      type="button"
      aria-label="收起地图"
      onClick={onClick}
      className="slm-floating-card-strong slm-pressable"
      style={{
        width: '44px',
        height: '44px',
        borderRadius: '50%',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: 0,
        color: colors.text,
        flexShrink: 0,
      }}
    >
      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <path
          d="M15 5L8.5 12L15 19"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>
    </button>
  );
}

function NavArrowGlyph({ color }: { color: string }) {
  return (
    <svg width="15" height="15" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M3 11.2L20.5 3.5L12.8 21L10.7 13.3L3 11.2Z"
        stroke={color}
        strokeWidth="2"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}

function TrafficToggleButton({
  enabled,
  onClick,
  colors,
}: {
  enabled: boolean;
  onClick: () => void;
  colors: SlmColors;
}) {
  const housing = enabled ? colors.accent : colors.muted;
  const mutedDot = colors.text === '#FFFFFF' ? 'rgba(152,152,157,0.72)' : 'rgba(110,110,115,0.72)';
  return (
    <button
      type="button"
      role="switch"
      aria-checked={enabled}
      aria-label="实时路况"
      onClick={onClick}
      className="slm-floating-card-strong slm-pressable"
      style={{
        width: '48px',
        height: '48px',
        borderRadius: '50%',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: 0,
        backgroundColor: enabled ? colors.accentDim : undefined,
        border: enabled ? `1px solid ${colors.accent}` : `0.5px solid ${colors.hairlineStrong}`,
        transition: 'border-color 240ms ease, background-color 240ms ease',
      }}
    >
      <svg width="20" height="20" viewBox="0 0 20 20" fill="none" aria-hidden="true">
        <rect
          x="4.8"
          y="1"
          width="10.4"
          height="18"
          rx="4.4"
          stroke={housing}
          strokeWidth="1.8"
        />
        <circle cx="10" cy="5.5" r="2.1" fill={enabled ? colors.red : mutedDot} />
        <circle cx="10" cy="10" r="2.1" fill={enabled ? colors.amber : mutedDot} />
        <circle cx="10" cy="14.5" r="2.1" fill={enabled ? colors.green : mutedDot} />
      </svg>
    </button>
  );
}

function LocateButton({ onClick, colors }: { onClick: () => void; colors: SlmColors }) {
  return (
    <button
      type="button"
      aria-label="回到当前位置"
      onClick={onClick}
      className="slm-floating-card-strong slm-pressable"
      style={{
        width: '48px',
        height: '48px',
        borderRadius: '50%',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        padding: 0,
        color: colors.accent,
      }}
    >
      <svg width="22" height="22" viewBox="0 0 24 24" fill="none" aria-hidden="true">
        <circle cx="12" cy="12" r="4.6" stroke="currentColor" strokeWidth="2" />
        <circle cx="12" cy="12" r="1.3" fill="currentColor" />
        <line x1="12" y1="2.2" x2="12" y2="5.6" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
        <line x1="12" y1="18.4" x2="12" y2="21.8" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
        <line x1="2.2" y1="12" x2="5.6" y2="12" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
        <line x1="18.4" y1="12" x2="21.8" y2="12" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
      </svg>
    </button>
  );
}
