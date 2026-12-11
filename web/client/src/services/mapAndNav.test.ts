import { describe, expect, it } from 'vitest';
import { MAP_DEFAULT_ZOOM } from '../ui/components/BaiduMapView';
import { buildMapFeatherMask } from '../ui/components/MapTransitionLayer';
import { buildExternalNavOptions, detectNavPlatform } from './externalNav';

describe('Android-parity map zoom, feather mask, and external nav schemes', () => {
  it('uses a single unified clean-LOD camera zoom across mini-map and expanded map', () => {
    expect(MAP_DEFAULT_ZOOM).toBeCloseTo(17.2, 3);
  });

  it('computes progressive outer feather reveal mask and drops it when fully expanded', () => {
    const portraitCollapsed = buildMapFeatherMask(1, false);
    expect(portraitCollapsed).toContain('rgba(0,0,0,0) 62.000%');
    expect(portraitCollapsed).toContain('rgba(0,0,0,0.5) 67.000%');
    expect(portraitCollapsed).toContain('#000 78.000%');
    expect(portraitCollapsed).toContain('#000 29.600%');
    expect(portraitCollapsed).toContain('rgba(0,0,0,0) 38.000%');

    const portraitMid = buildMapFeatherMask(0.5, false);
    expect(portraitMid).toContain('rgba(0,0,0,0) 31.000%');
    expect(portraitMid).toContain('rgba(0,0,0,0) 69.000%');

    const landscapeCollapsed = buildMapFeatherMask(1, true);
    expect(landscapeCollapsed).toContain('to right');
    expect(landscapeCollapsed).toContain('50.000%');
    expect(landscapeCollapsed).not.toContain('to bottom');

    expect(buildMapFeatherMask(0, false)).toBe('none');
    expect(buildMapFeatherMask(0.0005, false)).toBe('none');
  });

  it('detects iOS, iPadOS desktop UA, Android, and desktop accurately', () => {
    expect(detectNavPlatform('Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X)', 5)).toBe('ios');
    expect(detectNavPlatform('Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7)', 5)).toBe('ios');
    expect(detectNavPlatform('Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7)', 0)).toBe('other');
    expect(detectNavPlatform('Mozilla/5.0 (Linux; Android 14; Pixel 8)', 5)).toBe('android');
  });

  it('builds platform-specific external nav targets with valid coordinate schemes', () => {
    const iosOpts = buildExternalNavOptions('ios', { lat: 32.06, lng: 118.79 });
    expect(iosOpts.map((o) => o.id)).toEqual(['apple', 'amap', 'baidu']);
    expect(iosOpts[0].url).toMatch(/^maps:\/\/\?ll=32\.\d+,118\.\d+$/);
    expect(iosOpts[1].url).toContain('iosamap://');
    expect(iosOpts[2].url).toContain('baidumap://');

    const androidOpts = buildExternalNavOptions('android', { lat: 32.06, lng: 118.79 });
    expect(androidOpts.map((o) => o.id)).toEqual(['system', 'amap', 'baidu']);
    expect(androidOpts[0].url).toBe('geo:32.060000,118.790000');
    expect(androidOpts[1].url).toContain('androidamap://');

    const desktopOpts = buildExternalNavOptions('other', null);
    expect(desktopOpts.every((o) => o.openInNewTab === true)).toBe(true);
  });
});
