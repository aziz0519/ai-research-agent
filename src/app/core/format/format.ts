import type { Platform } from '../api/api.models';

export const PLATFORM_LABELS: Record<Platform, string> = {
  REDDIT: 'Reddit',
  HACKERNEWS: 'Hacker News',
  PRODUCTHUNT: 'Product Hunt',
};

const numberFormatter = new Intl.NumberFormat('en-US');

const dateTimeFormatter = new Intl.DateTimeFormat('en-US', {
  month: 'short',
  day: 'numeric',
  year: 'numeric',
  hour: 'numeric',
  minute: '2-digit',
});

function parseDate(value: string | null | undefined): Date | null {
  if (value === null || value === undefined) {
    return null;
  }
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? null : date;
}

export function formatPlatform(platform: Platform | null | undefined): string {
  if (platform === null || platform === undefined) {
    return 'Unknown';
  }
  return PLATFORM_LABELS[platform];
}

export function formatNumber(value: number): string {
  return numberFormatter.format(value);
}

export function formatPercent(value: number): string {
  return `${Math.round(value)}%`;
}

export function formatDateTime(value: string | null | undefined): string {
  const date = parseDate(value);
  if (date === null) {
    return 'Unknown';
  }
  return dateTimeFormatter.format(date);
}

export function formatRelativeTime(
  value: string | null | undefined,
  now: Date = new Date(),
): string {
  const date = parseDate(value);
  if (date === null) {
    return 'Unknown';
  }

  const elapsedMs = now.getTime() - date.getTime();
  if (elapsedMs < 60_000) {
    return 'now';
  }

  const minutes = Math.floor(elapsedMs / 60_000);
  if (minutes < 60) {
    return `${minutes}m ago`;
  }

  const hours = Math.floor(elapsedMs / 3_600_000);
  if (hours < 24) {
    return `${hours}h ago`;
  }

  const days = Math.floor(elapsedMs / 86_400_000);
  return `${days}d ago`;
}
