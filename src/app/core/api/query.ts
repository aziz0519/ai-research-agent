import { PLATFORMS, type Platform, type PostSort, type Since, type TrendSort } from './api.models';

export function parsePlatform(value: string | null): Platform | undefined {
  if (value === null) {
    return undefined;
  }
  const normalized = value.trim().toUpperCase();
  return PLATFORMS.find((platform) => platform === normalized);
}

export function parseSince(value: string | null): Since {
  if (value === '24h' || value === '7d') {
    return value;
  }
  return 'all';
}

export function parseTrendSort(value: string | null): TrendSort {
  if (value === 'detectedAt' || value === 'mentionCount') {
    return value;
  }
  return 'trendScore';
}

export function parsePostSort(value: string | null): PostSort {
  if (value === 'score' || value === 'postedAt') {
    return value;
  }
  return 'scrapedAt';
}

export function parsePage(value: string | null): number {
  if (value === null || !/^\d+$/.test(value.trim())) {
    return 0;
  }
  const page = Number(value);
  if (Number.isInteger(page) && page >= 0) {
    return page;
  }
  return 0;
}
