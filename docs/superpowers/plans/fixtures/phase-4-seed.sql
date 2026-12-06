-- Phase 4 seed data for local dashboard checks.
-- Load after the schema exists (Flyway or Hibernate) and before opening the dashboard.
INSERT INTO trend_analysis (id, platform, posts_analysis, analyzed_at, raw_analysis)
VALUES (1, 'REDDIT', 3, now(), 'Seed analysis')
ON CONFLICT (id) DO NOTHING;

INSERT INTO scraped_posts (id, platform, external_id, title, url, author, score, comment_count, sub_reddit, content, posted_at, scraped_at)
VALUES
  (1, 'REDDIT', 'seed-1', 'Open source agent frameworks are maturing', 'https://example.com/seed-1', 'analyst', 420, 38, 'MachineLearning', 'A seeded post about agent frameworks.', now() - interval '2 hours', now()),
  (2, 'HACKERNEWS', 'seed-2', 'A practical guide to local model evaluation', 'https://example.com/seed-2', 'hn_user', 210, 19, NULL, 'A seeded post about evaluation.', now() - interval '1 day', now()),
  (3, 'PRODUCTHUNT', 'seed-3', 'New research workflow tool launches', 'https://example.com/seed-3', 'maker', 95, 7, NULL, 'A seeded launch post.', now() - interval '3 days', now())
ON CONFLICT (id) DO NOTHING;

INSERT INTO trend_topics (id, topic, summary, category, mention_count, trend_score, primary_platform, detected_at, reasoning, analysis_id, sample_post_ids)
VALUES
  (1, 'Open source agent frameworks are maturing', 'Teams are consolidating around a small set of agent frameworks.', 'AI', 12, 0.92, 'REDDIT', now() - interval '2 hours', 'The reasoning behind the seeded trend.', 1, 'seed-1,seed-2'),
  (2, 'Local model evaluation is getting practical', 'Evaluation tooling is moving from demos to daily workflows.', 'Tooling', 7, 0.71, 'HACKERNEWS', now() - interval '1 day', 'The reasoning behind the second seeded trend.', 1, 'seed-2'),
  (3, 'Research workflow launches', 'New products are targeting research teams.', 'Product', 3, 0.42, 'PRODUCTHUNT', now() - interval '9 days', 'The reasoning behind the third seeded trend.', 1, 'seed-3')
ON CONFLICT (id) DO NOTHING;

SELECT setval('trend_analysis_id_seq', (SELECT MAX(id) FROM trend_analysis));
SELECT setval('scraped_posts_id_seq', (SELECT MAX(id) FROM scraped_posts));
SELECT setval('trend_topics_id_seq', (SELECT MAX(id) FROM trend_topics));
