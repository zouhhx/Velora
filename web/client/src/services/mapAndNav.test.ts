import { describe, expect, it } from 'vitest';
import { HOME_MAP_ZOOM, detailMapZoom } from '../ui/components/BaiduMapView';
import { buildMapFeatherMask } from '../ui/components/MapTransitionLayer';
import { buildExternalNavOptions, detectNavPlatform } from './externalNav';

describe('Android-parity map zoom, feather mask, and external nav schemes', () => {
  it('preserves visual map scale between portrait corner (0.38) and expanded detail view', () => {
    expect(HOME_MAP_ZOOM).toBe(18.6);
    expect(detailMapZoom(0.38)).toBeCloseTo(17.204, 3);
    expect(Math.pow(2, HOME_MAP_ZOOM - detailMapZoom(0.38))).toBeCloseTo(1 / 0.38, 4);
    expect(detailMapZoom(1)).toBeCloseTo(18.6, 6);
  });

  it('computes Android DstOut-equivalent feather mask and drops it when fully expanded', () => {
    const portraitCollapsed = buildMapFeatherMask(1, false);
    expect(portraitCollapsed).toContain('rgba(0,0,0,0.0000) 0%');
    expect(portraitCollapsed).toContain('rgba(0,0,0,0.5000) 13%');
    expect(portraitCollapsed).toContain('rgba(0,0,0,0.5000) 90%');

    const landscapeCollapsed = buildMapFeatherMask(1, true);
    expect(landscapeCollapsed).toContain('to right');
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
