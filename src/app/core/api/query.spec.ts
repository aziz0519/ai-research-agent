import { parsePage, parsePlatform, parsePostSort, parseSince, parseTrendSort } from './query';

describe('query parsing', () => {
  it('parses platforms case-insensitively and rejects unknown values', () => {
    expect(parsePlatform('reddit')).toBe('REDDIT');
    expect(parsePlatform('HACKERNEWS')).toBe('HACKERNEWS');
    expect(parsePlatform('nope')).toBeUndefined();
    expect(parsePlatform(null)).toBeUndefined();
  });

  it('defaults time windows and sorts', () => {
    expect(parseSince('24h')).toBe('24h');
    expect(parseSince('7d')).toBe('7d');
    expect(parseSince('all')).toBe('all');
    expect(parseSince('nope')).toBe('all');
    expect(parseTrendSort('detectedAt')).toBe('detectedAt');
    expect(parseTrendSort('nope')).toBe('trendScore');
    expect(parsePostSort('score')).toBe('score');
    expect(parsePostSort('nope')).toBe('scrapedAt');
  });

  it('parses pages and falls back to zero', () => {
    expect(parsePage('3')).toBe(3);
    expect(parsePage('0')).toBe(0);
    expect(parsePage('-1')).toBe(0);
    expect(parsePage('abc')).toBe(0);
    expect(parsePage(null)).toBe(0);
  });
});
