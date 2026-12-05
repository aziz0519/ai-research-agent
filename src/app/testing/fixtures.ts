import type {
  PageResponse,
  PostSummary,
  RunCycleResponse,
  StatsResponse,
  TrendDetail,
  TrendSummary,
} from '../core/api/api.models';

export const statsFixture: StatsResponse = {
  totalPosts: 1234,
  postsByPlatform: { REDDIT: 980, HACKERNEWS: 210, PRODUCTHUNT: 44 },
  activeTrends: 7,
  totalTrends: 42,
  lastAnalysisAt: '2026-12-05T10:00:00',
  lastScrapedAtByPlatform: {
    REDDIT: '2026-12-05T10:00:00',
    HACKERNEWS: '2026-12-05T09:30:00',
    PRODUCTHUNT: '2026-12-05T09:00:00',
  },
};

export function trendSummary(overrides: Partial<TrendSummary> = {}): TrendSummary {
  return {
    id: 1,
    topic: 'Open source agent frameworks',
    summary: 'Teams are consolidating around a small set of agent frameworks.',
    category: 'AI',
    mentionCount: 12,
    trendScore: 0.92,
    signalPercent: 92,
    primaryPlatform: 'REDDIT',
    detectedAt: '2026-12-05T09:00:00',
    ...overrides,
  };
}

export const postFixture: PostSummary = {
  id: 11,
  platform: 'REDDIT',
  externalId: 'seed-1',
  title: 'Fixture post',
  url: 'https://example.com/seed-1',
  author: 'analyst',
  score: 420,
  commentCount: 38,
  subReddit: 'programming',
  contentPreview: 'A seeded post about agent frameworks.',
  postedAt: '2026-12-05T08:00:00',
  scrapedAt: '2026-12-05T09:00:00',
};

export const trendDetailFixture: TrendDetail = {
  ...trendSummary(),
  reasoning: 'The reasoning behind this trend is a real cluster of related posts.',
  analysisId: 9,
  relatedPosts: [
    {
      id: 11,
      externalId: 'seed-1',
      platform: 'REDDIT',
      title: 'Fixture post',
      url: 'https://example.com/seed-1',
      author: 'analyst',
      score: 420,
      commentCount: 38,
      subReddit: 'programming',
      postedAt: '2026-12-05T08:00:00',
      scrapedAt: '2026-12-05T09:00:00',
    },
  ],
  unresolvedRelatedIds: ['seed-unresolved'],
};

export function pageResponse<T>(content: T[], overrides: Partial<PageResponse<T>> = {}): PageResponse<T> {
  return {
    content,
    page: 0,
    size: 20,
    totalElements: content.length,
    totalPages: content.length > 0 ? 1 : 0,
    ...overrides,
  };
}

export const runCycleFixture: RunCycleResponse = {
  scrapeResults: { REDDIT: 5, HACKERNEWS: 0, PRODUCTHUNT: 0 },
  analyzedPosts: 5,
  analysisId: 9,
};
