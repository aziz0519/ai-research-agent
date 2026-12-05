import {
  formatDateTime,
  formatNumber,
  formatPercent,
  formatPlatform,
  formatRelativeTime,
} from './format';

describe('format', () => {
  it('formats counts with thousands separators', () => {
    expect(formatNumber(1234)).toBe('1,234');
  });

  it('formats platform labels and unknown platforms', () => {
    expect(formatPlatform('REDDIT')).toBe('Reddit');
    expect(formatPlatform('HACKERNEWS')).toBe('Hacker News');
    expect(formatPlatform('PRODUCTHUNT')).toBe('Product Hunt');
    expect(formatPlatform(null)).toBe('Unknown');
  });

  it('formats percentages by rounding', () => {
    expect(formatPercent(92.6)).toBe('93%');
  });

  it('formats exact timestamps in local time', () => {
    const formatted = formatDateTime('2026-12-02T08:00:00');
    expect(formatted).toContain('Dec 2, 2026');
    expect(formatted).toContain('8:00');
  });

  it('returns Unknown for missing or invalid timestamps', () => {
    expect(formatDateTime(null)).toBe('Unknown');
    expect(formatDateTime('not-a-date')).toBe('Unknown');
    expect(formatRelativeTime(undefined)).toBe('Unknown');
  });

  it('formats relative times at the spec thresholds', () => {
    const now = new Date('2026-12-05T12:00:00');
    expect(formatRelativeTime('2026-12-05T11:59:40', now)).toBe('now');
    expect(formatRelativeTime('2026-12-05T11:55:00', now)).toBe('5m ago');
    expect(formatRelativeTime('2026-12-05T09:00:00', now)).toBe('3h ago');
    expect(formatRelativeTime('2026-12-03T12:00:00', now)).toBe('2d ago');
  });
});
