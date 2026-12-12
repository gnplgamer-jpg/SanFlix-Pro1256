'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const {
  TOPICS,
  detectContentPublishEvent,
  detectAppUpdateEvent,
  buildFcmMessage,
} = require('./publishNotificationEngine');

test('New Movie published triggers exact title, message, topic, and movie deep link', () => {
  const event = detectContentPublishEvent('movies', 'mov_101', null, {
    title: 'Kalki 2898 AD',
    published: true,
    posterUrl: 'https://image.tmdb.org/t/p/w500/kalki.jpg',
  });

  assert.ok(event);
  assert.equal(event.eventKey, 'movie_mov_101');
  assert.equal(event.title, '🎬 New Movie Added!');
  assert.equal(event.message, 'Kalki 2898 AD is now available on SanFlix Pro. Watch Now!');
  assert.equal(event.topic, TOPICS.NEW_MOVIES);
  assert.equal(event.deepLinkType, 'movie');
  assert.equal(event.targetId, 'mov_101');

  const fcm = buildFcmMessage(event);
  assert.equal(fcm.topic, TOPICS.NEW_MOVIES);
  assert.equal(fcm.data.target_id, 'mov_101');
  assert.equal(fcm.data.type, 'movie');
  assert.equal(fcm.data.event_key, 'movie_mov_101');
});

test('New Web Series published triggers exact title, message, topic, and series deep link', () => {
  const event = detectContentPublishEvent('web_series', 'ws_202', null, {
    title: 'Mirzapur',
    published: true,
    seasonsCount: 1,
    episodes: [{ season: 1, number: 1, title: 'Jhandu' }],
  });

  assert.ok(event);
  assert.equal(event.eventKey, 'series_ws_202');
  assert.equal(event.title, '🍿 New Series Released!');
  assert.equal(event.message, 'Discover Mirzapur. Start watching today!');
  assert.equal(event.topic, TOPICS.SERIES_EPISODES);
  assert.equal(event.deepLinkType, 'series');
  assert.equal(event.targetId, 'ws_202');
});

test('New Episode added to published Web Series triggers exact episode alert and deep link', () => {
  const before = {
    title: 'Panchayat',
    published: true,
    seasonsCount: 1,
    episodes: [{ season: 1, number: 1, title: 'Gram Panchayat Phulera' }],
  };
  const after = {
    title: 'Panchayat',
    published: true,
    seasonsCount: 1,
    episodes: [
      { season: 1, number: 1, title: 'Gram Panchayat Phulera' },
      { season: 1, number: 2, title: 'Bhootha Ped' },
    ],
  };

  const event = detectContentPublishEvent('web_series', 'ws_303', before, after);
  assert.ok(event);
  assert.equal(event.eventKey, 'episode_ws_303_s1_e2');
  assert.equal(event.title, '🔥 New Episode Available!');
  assert.equal(event.message, 'A new episode of Panchayat is waiting for you!');
  assert.equal(event.deepLinkType, 'episode');
  assert.equal(event.seasonNumber, 1);
  assert.equal(event.episodeNumber, 2);
});

test('New Season added to published Web Series triggers exact season alert and deep link', () => {
  const before = {
    title: 'The Family Man',
    published: true,
    seasonsCount: 1,
    episodes: [{ season: 1, number: 1, title: 'The Family Man' }],
  };
  const after = {
    title: 'The Family Man',
    published: true,
    seasonsCount: 2,
    episodes: [
      { season: 1, number: 1, title: 'The Family Man' },
      { season: 2, number: 1, title: 'Exile' },
    ],
  };

  const event = detectContentPublishEvent('web_series', 'ws_404', before, after);
  assert.ok(event);
  assert.equal(event.eventKey, 'season_ws_404_s2');
  assert.equal(event.title, '✨ New Season Released!');
  assert.equal(event.message, 'The Family Man is back with a brand-new season!');
  assert.equal(event.deepLinkType, 'season');
  assert.equal(event.seasonNumber, 2);
});

test('New Live TV Channel published triggers exact Live TV alert and deep link', () => {
  const event = detectContentPublishEvent('live_tv', 'live_sony_sports_1', null, {
    name: 'Sony Sports Ten 1',
    published: true,
    logoUrl: 'https://example.org/sony-sports.png',
  });

  assert.ok(event);
  assert.equal(event.eventKey, 'live_tv_live_sony_sports_1');
  assert.equal(event.title, '📺 New Live TV Channel!');
  assert.equal(event.message, 'Sony Sports Ten 1 is now available on SanFlix Pro. Watch Live!');
  assert.equal(event.topic, TOPICS.LIVE_TV);
  assert.equal(event.deepLinkType, 'live_tv');
  assert.equal(event.targetId, 'live_sony_sports_1');
});

test('Drafts and edits to existing published content NEVER trigger notifications', () => {
  // Draft movie
  assert.equal(
    detectContentPublishEvent('movies', 'draft_1', null, { title: 'Draft Movie', published: false }),
    null
  );
  // Editing existing published movie
  assert.equal(
    detectContentPublishEvent(
      'movies',
      'mov_101',
      { title: 'Kalki', published: true },
      { title: 'Kalki 2898 AD (4K Updated)', published: true }
    ),
    null
  );
  // Editing existing published Live TV channel
  assert.equal(
    detectContentPublishEvent(
      'live_tv',
      'live_1',
      { name: 'Zoom', published: true },
      { name: 'Zoom HD', published: true }
    ),
    null
  );
  // Editing existing published Web Series synopsis without new season/episode
  assert.equal(
    detectContentPublishEvent(
      'web_series',
      'ws_202',
      { title: 'Mirzapur', published: true, seasonsCount: 1, episodes: [{ season: 1, number: 1 }] },
      { title: 'Mirzapur Updated', published: true, seasonsCount: 1, episodes: [{ season: 1, number: 1 }] }
    ),
    null
  );
  // Deleting a movie
  assert.equal(
    detectContentPublishEvent('movies', 'mov_101', { title: 'Kalki', published: true }, null),
    null
  );
});

test('Draft promoted to published triggers exactly once', () => {
  const event = detectContentPublishEvent(
    'movies',
    'mov_505',
    { title: 'Stree 2', published: false },
    { title: 'Stree 2', published: true }
  );
  assert.ok(event);
  assert.equal(event.eventKey, 'movie_mov_505');
  assert.equal(event.title, '🎬 New Movie Added!');
});

test('App update version change triggers update event and same version does not', () => {
  const event = detectAppUpdateEvent(
    { latest_version: '1.0.0' },
    { latest_version: '1.1.0', release_notes: 'Faster HLS playback' }
  );
  assert.ok(event);
  assert.equal(event.topic, TOPICS.APP_UPDATES);
  assert.equal(event.deepLinkType, 'app_update');

  assert.equal(
    detectAppUpdateEvent({ latest_version: '1.1.0' }, { latest_version: '1.1.0' }),
    null
  );
});
