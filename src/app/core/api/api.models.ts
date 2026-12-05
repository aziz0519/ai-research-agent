export const PLATFORMS = ['REDDIT', 'HACKERNEWS', 'PRODUCTHUNT'] as const;
export type Platform = (typeof PLATFORMS)[number];
export type Since = 'all' | '24h' | '7d';
export type TrendSort = 'trendScore' | 'detectedAt' | 'mentionCount';
export type PostSort = 'scrapedAt' | 'score' | 'postedAt';
export type Direction = 'asc' | 'desc';

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface TrendSummary {
  id: number;
  topic: string;
  summary: string;
  category: string;
  mentionCount: number;
  trendScore: number;
  signalPercent: number;
  primaryPlatform: Platform | null;
  detectedAt: string;
}

export interface TrendDetail extends TrendSummary {
  reasoning: string;
  analysisId: number | null;
  relatedPosts: RelatedPost[];
  unresolvedRelatedIds: string[];
}

export interface RelatedPost {
  id: number;
  externalId: string;
  platform: Platform;
  title: string;
  url: string;
  author: string;
  score: number;
  commentCount: number;
  subReddit: string;
  postedAt: string;
  scrapedAt: string;
}

export interface PostSummary {
  id: number;
  platform: Platform;
  externalId: string;
  title: string;
  url: string;
  author: string;
  score: number;
  commentCount: number;
  subReddit: string;
  contentPreview: string | null;
  postedAt: string;
  scrapedAt: string;
}

export interface StatsResponse {
  totalPosts: number;
  postsByPlatform: Record<Platform, number>;
  activeTrends: number;
  totalTrends: number;
  lastAnalysisAt: string | null;
  lastScrapedAtByPlatform: Partial<Record<Platform, string>>;
}

export interface RunCycleResponse {
  scrapeResults: Partial<Record<Platform, number>>;
  analyzedPosts: number;
  analysisId: number | null;
}

export interface TrendQuery {
  page?: number;
  size?: number;
  platform?: Platform;
  category?: string;
  since?: Since;
  sort?: TrendSort;
  direction?: Direction;
}

export interface PostQuery {
  page?: number;
  size?: number;
  platform?: Platform;
  since?: Since;
  sort?: PostSort;
  direction?: Direction;
}
