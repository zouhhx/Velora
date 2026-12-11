import { useEffect, useRef } from 'react';
import type { OverSpeedState } from '../../domain/models';
import {
  SLM_MOTION,
  SPEED_GAUGE_MAX_KMH,
  SPEED_GAUGE_START_ANGLE_DEG,
  SPEED_GAUGE_SWEEP_ANGLE_DEG,
  type SlmColors,
  computeSearchingBreathAlpha,
  computeSeverePulseAlpha,
  lerpHexColor,
  prefersReducedMotion,
  stepSpring,
} from '../theme/tokens';

export interface SpeedGaugeProps {
  speedKmh: number;
  overSpeed: OverSpeedState;
  hasSpeed: boolean;
  diameter: number;
  colors: SlmColors;
}

/**
 * 1:1 port of Android SpeedGauge.kt (160 km/h full-scale arc, 80 km/h = 180 deg).
 * Runs rAF strictly on demand (active spring, fade, severe pulse, or searching breath),
 * sleeping at 0 CPU/GPU once settled.
 */
export function SpeedGauge({
  speedKmh,
  overSpeed,
  hasSpeed,
  diameter,
  colors,
}: SpeedGaugeProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const numberRef = useRef<HTMLDivElement | null>(null);
  const badgeRef = useRef<HTMLDivElement | null>(null);
  const wakeRef = useRef<(() => void) | null>(null);

  const over = hasSpeed && (overSpeed === 'OVER' || overSpeed === 'SEVERE');
  const severe = hasSpeed && overSpeed === 'SEVERE';
  const compact = diameter < 220;

  const stateRef = useRef({
    targetFrac: hasSpeed ? Math.max(0, Math.min(1, speedKmh / SPEED_GAUGE_MAX_KMH)) : 0,
    frac: hasSpeed ? Math.max(0, Math.min(1, speedKmh / SPEED_GAUGE_MAX_KMH)) : 0,
    fracVel: 0,
    targetOver: over ? 1 : 0,
    overT: over ? 1 : 0,
    severeScale: 1,
    severeScaleVel: 0,
    prevSevere: false,
    hasSpeed,
    severe,
    diameter,
    colors,
  });

  useEffect(() => {
    const s = stateRef.current;
    const reduced = prefersReducedMotion();
    s.targetFrac = hasSpeed ? Math.max(0, Math.min(1, speedKmh / SPEED_GAUGE_MAX_KMH)) : 0;
    s.targetOver = over ? 1 : 0;
    s.hasSpeed = hasSpeed;
    s.diameter = diameter;
    s.colors = colors;
    if (severe && !s.prevSevere && !reduced) {
      s.severeScale = 1.035;
      s.severeScaleVel = 0;
    } else if (!severe) {
      s.severeScale = 1;
      s.severeScaleVel = 0;
    }
    s.prevSevere = severe;
    s.severe = severe;
    if (reduced) {
      s.frac = s.targetFrac;
      s.fracVel = 0;
      s.overT = s.targetOver;
      s.severeScale = 1;
      s.severeScaleVel = 0;
    }
    wakeRef.current?.();
  }, [speedKmh, over, severe, hasSpeed, diameter, colors]);

  useEffect(() => {
    let rafId: number | null = null;
    let lastTs = performance.now();

    const draw = (now: number) => {
      rafId = null;
      const dtSec = Math.max(0, Math.min(0.05, (now - lastTs) / 1000));
      lastTs = now;

      const s = stateRef.current;
      const reduced = prefersReducedMotion();
      let fracSettled = true;
      let scaleSettled = true;
      let overSettled = true;

      if (!reduced) {
        const nextFrac = stepSpring(s.frac, s.fracVel, s.targetFrac, SLM_MOTION.gaugeSpring, dtSec);
        s.frac = nextFrac.value;
        s.fracVel = nextFrac.velocity;
        fracSettled = nextFrac.settled;

        const overStep = dtSec / (SLM_MOTION.fadeInMs / 1000);
        if (s.overT < s.targetOver) {
          s.overT = Math.min(s.targetOver, s.overT + overStep);
        } else if (s.overT > s.targetOver) {
          s.overT = Math.max(s.targetOver, s.overT - overStep);
        }
        overSettled = Math.abs(s.overT - s.targetOver) < 1e-4;

        const nextScale = stepSpring(
          s.severeScale,
          s.severeScaleVel,
          1.0,
          SLM_MOTION.snappySpring,
          dtSec,
        );
        s.severeScale = nextScale.value;
        s.severeScaleVel = nextScale.velocity;
        scaleSettled = nextScale.settled;
      }

      const pulseAlpha = s.severe ? computeSeverePulseAlpha(now, reduced) : 1.0;
      const searchAlpha = !s.hasSpeed ? computeSearchingBreathAlpha(now, reduced) : 1.0;

      if (containerRef.current) {
        containerRef.current.style.transform =
          Math.abs(s.severeScale - 1) > 0.0005 ? `scale(${s.severeScale.toFixed(4)})` : 'none';
      }
      if (numberRef.current) {
        numberRef.current.style.opacity = String(s.hasSpeed ? pulseAlpha : searchAlpha);
      }
      if (badgeRef.current) {
        badgeRef.current.style.opacity = String(pulseAlpha);
      }

      const canvas = canvasRef.current;
      if (canvas) {
        const dpr = Math.min(window.devicePixelRatio || 1, 3);
        const pxSize = Math.round(s.diameter * dpr);
        if (canvas.width !== pxSize || canvas.height !== pxSize) {
          canvas.width = pxSize;
          canvas.height = pxSize;
        }
        const ctx = canvas.getContext('2d');
        if (ctx) {
          ctx.save();
          ctx.scale(dpr, dpr);
          ctx.clearRect(0, 0, s.diameter, s.diameter);

          const stroke = s.diameter * 0.0405;
          const cx = s.diameter / 2;
          const cy = s.diameter / 2;
          const radius = (s.diameter - stroke) / 2;
          const startRad = (SPEED_GAUGE_START_ANGLE_DEG * Math.PI) / 180;
          const fullEndRad =
            ((SPEED_GAUGE_START_ANGLE_DEG + SPEED_GAUGE_SWEEP_ANGLE_DEG) * Math.PI) / 180;

          ctx.beginPath();
          ctx.arc(cx, cy, radius, startRad, fullEndRad, false);
          ctx.strokeStyle = s.colors.gaugeTrack;
          ctx.globalAlpha = s.hasSpeed ? 1.0 : searchAlpha;
          ctx.lineWidth = stroke;
          ctx.lineCap = 'round';
          ctx.stroke();

          if (s.frac > 0.001) {
            const endRad =
              ((SPEED_GAUGE_START_ANGLE_DEG + SPEED_GAUGE_SWEEP_ANGLE_DEG * s.frac) * Math.PI) /
              180;
            const startColor = lerpHexColor(s.colors.accent, s.colors.red, s.overT);
            const endColor = lerpHexColor(s.colors.blue, s.colors.red, s.overT);
            const grad = ctx.createLinearGradient(0, 0, s.diameter, s.diameter);
            grad.addColorStop(0, startColor);
            grad.addColorStop(1, endColor);

            ctx.beginPath();
            ctx.arc(cx, cy, radius, startRad, endRad, false);
            ctx.strokeStyle = grad;
            ctx.globalAlpha = pulseAlpha;
            ctx.lineWidth = stroke;
            ctx.lineCap = 'round';
            ctx.stroke();
          }
          ctx.restore();
        }
      }

      const needsContinuous = !reduced && (s.severe || !s.hasSpeed);
      if (needsContinuous || !fracSettled || !scaleSettled || !overSettled) {
        rafId = window.requestAnimationFrame(draw);
      }
    };

    const wake = () => {
      if (rafId !== null) return;
      lastTs = performance.now();
      rafId = window.requestAnimationFrame(draw);
    };

    wakeRef.current = wake;
    wake();
    return () => {
      wakeRef.current = null;
      if (rafId !== null) window.cancelAnimationFrame(rafId);
    };
  }, []);

  const numberSize = Math.round(diameter * 0.365);
  const numColor = !hasSpeed ? colors.muted : over ? colors.red : colors.text;
  const badgeVisible = hasSpeed && over;

  return (
    <div
      ref={containerRef}
      style={{
        position: 'relative',
        width: `${diameter}px`,
        height: `${diameter}px`,
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        willChange: 'transform',
      }}
    >
      <canvas
        ref={canvasRef}
        style={{
          position: 'absolute',
          inset: 0,
          width: `${diameter}px`,
          height: `${diameter}px`,
          pointerEvents: 'none',
        }}
      />
      <div
        style={{
          position: 'relative',
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
        }}
      >
        <div
          ref={numberRef}
          className="slm-tabular"
          style={{
            fontSize: `${numberSize}px`,
            lineHeight: 0.95,
            fontWeight: 300,
            letterSpacing: '-0.04em',
            color: numColor,
            transition: 'color 240ms cubic-bezier(0.4, 0, 0.2, 1)',
            whiteSpace: 'nowrap',
          }}
        >
          {hasSpeed ? speedKmh : '—'}
        </div>
        <div
          style={{
            marginTop: `${compact ? 6 : 12}px`,
            paddingLeft: '1.5px',
            fontSize: '12px',
            lineHeight: '12px',
            fontWeight: 500,
            letterSpacing: '3px',
            color: colors.muted,
            whiteSpace: 'nowrap',
          }}
        >
          KM/H
        </div>
        <div
          style={{
            marginTop: `${compact ? 10 : 18}px`,
            height: `${compact ? 22 : 27}px`,
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
          }}
        >
          {badgeVisible && (
            <div
              ref={badgeRef}
              className="slm-capsule-enter"
              style={{
                borderRadius: '999px',
                backgroundColor: severe ? colors.red : colors.redDim,
                color: severe ? '#FFFFFF' : colors.red,
                padding: compact ? '4px 11px' : '6px 15px',
                fontSize: `${compact ? 11 : 12}px`,
                lineHeight: 1.2,
                fontWeight: 600,
                whiteSpace: 'nowrap',
                transition: 'background-color 240ms ease, color 240ms ease',
              }}
            >
              {severe ? '超速 · 前方测速' : '超速'}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
