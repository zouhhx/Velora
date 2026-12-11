import { useEffect, useRef } from 'react';
import {
  SLM_MOTION,
  type SlmColors,
  computeSeverePulseAlpha,
  hexWithAlpha,
  prefersReducedMotion,
} from '../theme/tokens';

export interface SevereEdgeGlowProps {
  active: boolean;
  colors: SlmColors;
}

/**
 * 1:1 port of Android SevereEdgeGlow.kt:
 * Full-screen four-edge severe overspeed warning glow + crisp 2.5px border.
 * 100% touch-transparent (`pointer-events: none`), on-demand rAF (0 CPU/GPU when idle).
 */
export function SevereEdgeGlow({ active, colors }: SevereEdgeGlowProps) {
  const canvasRef = useRef<HTMLCanvasElement | null>(null);
  const stateRef = useRef({ active, vis: active ? 1 : 0, red: colors.red });
  const startLoopRef = useRef<(() => void) | null>(null);

  useEffect(() => {
    stateRef.current.active = active;
    stateRef.current.red = colors.red;
    if (prefersReducedMotion()) {
      stateRef.current.vis = active ? 1 : 0;
    }
    startLoopRef.current?.();
  }, [active, colors.red]);

  useEffect(() => {
    let rafId: number | null = null;
    let lastTs = performance.now();

    const drawFrame = (now: number) => {
      rafId = null;
      const dtMs = Math.max(0, Math.min(50, now - lastTs));
      lastTs = now;
      const s = stateRef.current;
      const reduced = prefersReducedMotion();

      if (!reduced) {
        if (s.active && s.vis < 1) {
          s.vis = Math.min(1, s.vis + dtMs / SLM_MOTION.fadeInMs);
        } else if (!s.active && s.vis > 0) {
          s.vis = Math.max(0, s.vis - dtMs / SLM_MOTION.fadeOutMs);
        }
      } else {
        s.vis = s.active ? 1 : 0;
      }

      const canvas = canvasRef.current;
      if (canvas) {
        const w = window.innerWidth;
        const h = window.innerHeight;
        const dpr = Math.min(window.devicePixelRatio || 1, 2);
        const pw = Math.round(w * dpr);
        const ph = Math.round(h * dpr);
        if (canvas.width !== pw || canvas.height !== ph) {
          canvas.width = pw;
          canvas.height = ph;
        }
        const ctx = canvas.getContext('2d');
        if (ctx) {
          ctx.save();
          ctx.scale(dpr, dpr);
          ctx.clearRect(0, 0, w, h);

          if (s.vis > 0.001) {
            const pulse = computeSeverePulseAlpha(now, reduced);
            const bandPx = Math.min(28, Math.min(w, h) * 0.25);
            const strokePx = 2.5;
            const edgeColor = hexWithAlpha(s.red, 0.44 * pulse * s.vis);
            const strokeColor = hexWithAlpha(s.red, 0.72 * pulse * s.vis);
            const transparent = hexWithAlpha(s.red, 0);

            const topGrad = ctx.createLinearGradient(0, 0, 0, bandPx);
            topGrad.addColorStop(0, edgeColor);
            topGrad.addColorStop(1, transparent);
            ctx.fillStyle = topGrad;
            ctx.fillRect(0, 0, w, bandPx);

            const botGrad = ctx.createLinearGradient(0, h - bandPx, 0, h);
            botGrad.addColorStop(0, transparent);
            botGrad.addColorStop(1, edgeColor);
            ctx.fillStyle = botGrad;
            ctx.fillRect(0, h - bandPx, w, bandPx);

            const leftGrad = ctx.createLinearGradient(0, 0, bandPx, 0);
            leftGrad.addColorStop(0, edgeColor);
            leftGrad.addColorStop(1, transparent);
            ctx.fillStyle = leftGrad;
            ctx.fillRect(0, 0, bandPx, h);

            const rightGrad = ctx.createLinearGradient(w - bandPx, 0, w, 0);
            rightGrad.addColorStop(0, transparent);
            rightGrad.addColorStop(1, edgeColor);
            ctx.fillStyle = rightGrad;
            ctx.fillRect(w - bandPx, 0, bandPx, h);

            const inset = strokePx / 2;
            ctx.strokeStyle = strokeColor;
            ctx.lineWidth = strokePx;
            ctx.strokeRect(inset, inset, w - strokePx, h - strokePx);
          }
          ctx.restore();
        }
      }

      // Keep running only while active (pulsing) or still fading out
      const keepRunning = (s.active && !reduced) || (!s.active && s.vis > 0.001) || (s.active && s.vis < 0.999);
      if (keepRunning) {
        rafId = window.requestAnimationFrame(drawFrame);
      }
    };

    const startLoop = () => {
      if (rafId !== null) return;
      lastTs = performance.now();
      rafId = window.requestAnimationFrame(drawFrame);
    };

    startLoopRef.current = startLoop;
    const onResize = () => {
      if (stateRef.current.active || stateRef.current.vis > 0.001) {
        startLoop();
      }
    };
    window.addEventListener('resize', onResize);
    if (stateRef.current.active || stateRef.current.vis > 0.001) {
      startLoop();
    }

    return () => {
      startLoopRef.current = null;
      window.removeEventListener('resize', onResize);
      if (rafId !== null) window.cancelAnimationFrame(rafId);
    };
  }, []);

  return (
    <canvas
      ref={canvasRef}
      aria-hidden="true"
      data-testid="severe-edge-glow"
      data-active={active ? 'true' : 'false'}
      style={{
        position: 'fixed',
        inset: 0,
        width: '100vw',
        height: '100dvh',
        pointerEvents: 'none',
        zIndex: 40,
      }}
    />
  );
}
