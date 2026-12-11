import { useEffect, useMemo, useRef, useState } from 'react';
import {
  type AppearanceMode,
  buildCruiseUiState,
  isCruiseSevereAlertActive,
} from './domain/cruiseUiState';
import { AccelSensorService } from './services/accelSensor';
import { WebCruiseProvider } from './services/cruiseProvider';
import { GeolocationService } from './services/geolocation';
import {
  type WebAppSettings,
  loadSettings,
  resolveDarkTheme,
  saveSettings,
} from './services/settingsStore';
import { WakeLockController } from './services/wakeLock';
import { SevereEdgeGlow } from './ui/components/SevereEdgeGlow';
import { SettingsButton } from './ui/components/SlmControls';
import { AccelScreen } from './ui/screens/AccelScreen';
import { CruiseContent } from './ui/screens/CruiseContent';
import { CruiseDemoScreen } from './ui/screens/CruiseDemoScreen';
import { DataServicesScreen } from './ui/screens/DataServicesScreen';
import { SettingsScreen } from './ui/screens/SettingsScreen';
import { DARK_COLORS, LIGHT_COLORS } from './ui/theme/tokens';

type RouteView = 'cruise' | 'settings' | 'data-services' | 'accel' | 'cruise-demo';

function useSystemDarkTheme(): boolean {
  const [dark, setDark] = useState(() => {
    if (typeof window === 'undefined' || !window.matchMedia) return true;
    return window.matchMedia('(prefers-color-scheme: dark)').matches;
  });

  useEffect(() => {
    if (typeof window === 'undefined' || !window.matchMedia) return;
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const handler = (e: MediaQueryListEvent) => setDark(e.matches);
    mq.addEventListener('change', handler);
    return () => mq.removeEventListener('change', handler);
  }, []);

  return dark;
}

export function App() {
  const [route, setRoute] = useState<RouteView>('cruise');
  const [settings, setSettings] = useState<WebAppSettings>(() => loadSettings());
  const [devUnlocked, setDevUnlocked] = useState(false);

  const systemDark = useSystemDarkTheme();
  const isDark = resolveDarkTheme(settings.appearanceMode, systemDark);
  const colors = isDark ? DARK_COLORS : LIGHT_COLORS;

  useEffect(() => {
    document.documentElement.setAttribute('data-theme', isDark ? 'dark' : 'light');
    let meta = document.querySelector<HTMLMetaElement>('meta[name="theme-color"]');
    if (!meta) {
      meta = document.createElement('meta');
      meta.name = 'theme-color';
      document.head.appendChild(meta);
    }
    meta.content = colors.bg;
  }, [isDark, colors.bg]);

  const geoRef = useRef<GeolocationService | null>(null);
  const cruiseRef = useRef<WebCruiseProvider | null>(null);
  const wakeLockRef = useRef<WakeLockController | null>(null);
  const accelSensorProbeRef = useRef<AccelSensorService | null>(null);

  if (!geoRef.current) geoRef.current = new GeolocationService();
  if (!cruiseRef.current) cruiseRef.current = new WebCruiseProvider();
  if (!wakeLockRef.current) wakeLockRef.current = new WakeLockController();
  if (!accelSensorProbeRef.current) accelSensorProbeRef.current = new AccelSensorService();

  const [geoSnap, setGeoSnap] = useState(() => geoRef.current!.getSnapshot());
  const [cruiseSnap, setCruiseSnap] = useState(() => cruiseRef.current!.getSnapshot());

  useEffect(() => {
    const geo = geoRef.current!;
    const cruise = cruiseRef.current!;
    const unsubGeo = geo.subscribe((snap) => {
      setGeoSnap(snap);
      cruise.updateLocation(snap.sample);
    });
    const unsubCruise = cruise.subscribe(setCruiseSnap);

    cruise.start();
    geo.start(() => {
      cruise.resetSession();
    });

    return () => {
      unsubGeo();
      unsubCruise();
      geo.stop();
      cruise.stop();
    };
  }, []);

  useEffect(() => {
    cruiseRef.current?.setCustomServerAk(settings.customServerAk);
  }, [settings.customServerAk]);

  useEffect(() => {
    const wl = wakeLockRef.current!;
    wl.setEnabled(settings.keepScreenOn);
    return () => wl.dispose();
  }, [settings.keepScreenOn]);

  const updateSettings = (patch: Partial<WebAppSettings>) => {
    setSettings((prev) => {
      const next = { ...prev, ...patch };
      saveSettings(next);
      return next;
    });
  };

  const handleToggleAccelAssist = async (desired: boolean) => {
    if (!desired) {
      updateSettings({ accelAssistEnabled: false });
      return;
    }
    const granted = await accelSensorProbeRef.current!.requestPermission();
    updateSettings({ accelAssistEnabled: granted });
  };

  const cruiseState = useMemo(
    () =>
      buildCruiseUiState({
        road: cruiseSnap.road,
        gps: geoSnap.sample,
        status: geoSnap.status,
        settings,
        serviceStatus: cruiseSnap.serviceStatus,
      }),
    [cruiseSnap.road, cruiseSnap.serviceStatus, geoSnap.sample, geoSnap.status, settings],
  );

  if (route === 'settings') {
    return (
      <SettingsScreen
        settings={settings}
        serviceStatus={cruiseSnap.serviceStatus}
        serverDefaultAkConfigured={cruiseSnap.serverDefaultAkConfigured}
        devUnlocked={devUnlocked}
        colors={colors}
        onThreshold={(thresholdPct) => updateSettings({ thresholdPct })}
        onKeepScreenOn={(keepScreenOn) => updateSettings({ keepScreenOn })}
        onAppearanceMode={(appearanceMode: AppearanceMode) => updateSettings({ appearanceMode })}
        onAccelVoiceId={(accelVoiceId) => updateSettings({ accelVoiceId })}
        onToggleAccelAssist={(enabled) => void handleToggleAccelAssist(enabled)}
        onOpenAccel={() => setRoute('accel')}
        onOpenDataServices={() => setRoute('data-services')}
        onUnlockDev={() => setDevUnlocked(true)}
        onOpenCruiseDemo={() => setRoute('cruise-demo')}
        onClose={() => setRoute('cruise')}
      />
    );
  }

  if (route === 'data-services') {
    return (
      <DataServicesScreen
        customServerAk={settings.customServerAk}
        serverDefaultAkConfigured={cruiseSnap.serverDefaultAkConfigured}
        serviceStatus={cruiseSnap.serviceStatus}
        colors={colors}
        onSaveCustomAk={(customServerAk) => updateSettings({ customServerAk })}
        onResetCustomAk={() => updateSettings({ customServerAk: '' })}
        onBack={() => setRoute('settings')}
      />
    );
  }

  if (route === 'accel') {
    return (
      <AccelScreen
        gpsSample={geoSnap.sample}
        locationPermission={geoSnap.permission}
        voiceEnabled={settings.accelVoiceEnabled}
        voiceId={settings.accelVoiceId}
        assistEnabled={settings.accelAssistEnabled}
        devUnlocked={devUnlocked}
        colors={colors}
        onToggleVoice={(accelVoiceEnabled) => updateSettings({ accelVoiceEnabled })}
        onBack={() => setRoute('settings')}
      />
    );
  }

  if (route === 'cruise-demo') {
    return (
      <CruiseDemoScreen
        thresholdPct={settings.thresholdPct}
        colors={colors}
        onExit={() => setRoute('cruise')}
      />
    );
  }

  const severeActive = cruiseState.showSpeed && isCruiseSevereAlertActive(cruiseState);

  return (
    <main
      style={{
        position: 'relative',
        width: '100%',
        height: '100%',
        backgroundColor: colors.bg,
        overflow: 'hidden',
      }}
    >
      <CruiseContent state={cruiseState} colors={colors} />

      <div
        style={{
          position: 'fixed',
          top: 'calc(env(safe-area-inset-top, 0px) + 12px)',
          right: 'calc(env(safe-area-inset-right, 0px) + 16px)',
          zIndex: 30,
        }}
      >
        <SettingsButton onClick={() => setRoute('settings')} colors={colors} />
      </div>

      {geoSnap.permission === 'denied' && (
        <div
          style={{
            position: 'fixed',
            left: 0,
            right: 0,
            bottom: 'calc(env(safe-area-inset-bottom, 0px) + 16px)',
            display: 'flex',
            justifyContent: 'center',
            zIndex: 35,
            pointerEvents: 'none',
          }}
        >
          <div
            className="slm-floating-card-strong slm-capsule-enter"
            style={{
              borderRadius: '999px',
              padding: '8px 10px 8px 16px',
              display: 'inline-flex',
              alignItems: 'center',
              gap: '12px',
              pointerEvents: 'auto',
            }}
          >
            <span style={{ fontSize: '13px', fontWeight: 500, color: colors.text, whiteSpace: 'nowrap' }}>
              需要位置权限
            </span>
            <button
              type="button"
              onClick={() => geoRef.current?.requestRetry()}
              className="slm-pressable"
              style={{
                border: 'none',
                borderRadius: '999px',
                backgroundColor: colors.accentDim,
                color: colors.accent,
                padding: '6px 12px',
                fontSize: '12px',
                fontWeight: 600,
                whiteSpace: 'nowrap',
              }}
            >
              重试
            </button>
          </div>
        </div>
      )}

      <SevereEdgeGlow active={severeActive} colors={colors} />
    </main>
  );
}
