'use strict';

const TOPICS = Object.freeze({
  NEW_MOVIES: 'sanflix_new_movies',
  SERIES_EPISODES: 'sanflix_series_episodes',
  LIVE_TV: 'sanflix_live_tv',
  APP_UPDATES: 'sanflix_app_updates',
});

function cleanString(value) {
  return typeof value === 'string' ? value.trim() : '';
}

function getEpisodes(docData) {
  if (!docData || !Array.isArray(docData.episodes)) return [];
  return docData.episodes
    .filter((ep) => ep && typeof ep === 'object')
    .map((ep, idx) => ({
      season: Number.isFinite(Number(ep.season)) && Number(ep.season) >= 1 ? Math.floor(Number(ep.season)) : 1,
      number: Number.isFinite(Number(ep.number)) && Number(ep.number) >= 1 ? Math.floor(Number(ep.number)) : idx + 1,
      title: cleanString(ep.title),
    }));
}

function getMaxSeason(docData) {
  if (!docData) return 1;
  const declared = Number.isFinite(Number(docData.seasonsCount)) && Number(docData.seasonsCount) >= 1
    ? Math.floor(Number(docData.seasonsCount))
    : 1;
  const eps = getEpisodes(docData);
  const fromEps = eps.reduce((acc, ep) => Math.max(acc, ep.season), 1);
  return Math.max(declared, fromEps);
}

/**
 * Pure server-side publish event detector.
 *
 * Returns a structured notification descriptor ONLY when:
 * 1. A new Movie is published (`published === true`)
 * 2. A new Web Series is published (`published === true`)
 * 3. A new Season is added to an already-published Web Series
 * 4. A new Episode is added to an already-published Web Series
 * 5. A new Live TV channel is published (`published === true`)
 *
 * Returns null for drafts (`published !== true`), deletions, and plain edits.
 */
function detectContentPublishEvent(collection, docId, beforeData, afterData) {
  const cleanDocId = cleanString(docId);
  if (!cleanDocId || !afterData) return null;

  // Never send notifications for drafts or unpublished records
  if (afterData.published !== true) return null;

  const col = cleanString(collection).toLowerCase();
  const wasPublished = Boolean(beforeData && beforeData.published === true);
  const contentName = cleanString(afterData.title || afterData.name || afterData.channel_name);
  if (!contentName) return null;

  const posterUrl = cleanString(
    afterData.posterUrl || afterData.logoUrl || afterData.logo_url || afterData.bannerUrl
  );

  if (col === 'live_tv') {
    if (wasPublished) return null;
    return {
      eventKey: `live_tv_${cleanDocId}`,
      category: 'NEW_LIVE_TV',
      deepLinkType: 'live_tv',
      topic: TOPICS.LIVE_TV,
      title: '📺 New Live TV Channel!',
      message: `${contentName} is now available on SanFlix Pro. Watch Live!`,
      posterUrl,
      targetId: cleanDocId,
      seasonNumber: 0,
      episodeNumber: 0,
    };
  }

  if (col === 'web_series') {
    if (!wasPublished) {
      return {
        eventKey: `series_${cleanDocId}`,
        category: 'NEW_SERIES',
        deepLinkType: 'series',
        topic: TOPICS.SERIES_EPISODES,
        title: '🍿 New Series Released!',
        message: `Discover ${contentName}. Start watching today!`,
        posterUrl,
        targetId: cleanDocId,
        seasonNumber: 1,
        episodeNumber: 0,
      };
    }

    const beforeMaxSeason = getMaxSeason(beforeData);
    const afterMaxSeason = getMaxSeason(afterData);
    if (afterMaxSeason > beforeMaxSeason) {
      return {
        eventKey: `season_${cleanDocId}_s${afterMaxSeason}`,
        category: 'NEW_SEASON',
        deepLinkType: 'season',
        topic: TOPICS.SERIES_EPISODES,
        title: '✨ New Season Released!',
        message: `${contentName} is back with a brand-new season!`,
        posterUrl,
        targetId: cleanDocId,
        seasonNumber: afterMaxSeason,
        episodeNumber: 0,
      };
    }

    const beforeEps = getEpisodes(beforeData);
    const afterEps = getEpisodes(afterData);
    const beforeKeys = new Set(beforeEps.map((e) => `${e.season}_${e.number}`));
    const addedEps = afterEps.filter((e) => !beforeKeys.has(`${e.season}_${e.number}`));

    let newestEp = null;
    if (addedEps.length > 0) {
      newestEp = addedEps.sort((a, b) => (a.season - b.season) || (a.number - b.number))[addedEps.length - 1];
    } else if (afterEps.length > beforeEps.length) {
      newestEp = afterEps[afterEps.length - 1];
    }

    if (newestEp) {
      return {
        eventKey: `episode_${cleanDocId}_s${newestEp.season}_e${newestEp.number}`,
        category: 'NEW_EPISODE',
        deepLinkType: 'episode',
        topic: TOPICS.SERIES_EPISODES,
        title: '🔥 New Episode Available!',
        message: `A new episode of ${contentName} is waiting for you!`,
        posterUrl,
        targetId: cleanDocId,
        seasonNumber: newestEp.season,
        episodeNumber: newestEp.number,
      };
    }

    // Plain metadata edit on an existing published series -> no notification
    return null;
  }

  // Default: movies collection
  if (wasPublished) return null;
  return {
    eventKey: `movie_${cleanDocId}`,
    category: 'NEW_MOVIE',
    deepLinkType: 'movie',
    topic: TOPICS.NEW_MOVIES,
    title: '🎬 New Movie Added!',
    message: `${contentName} is now available on SanFlix Pro. Watch Now!`,
    posterUrl,
    targetId: cleanDocId,
    seasonNumber: 0,
    episodeNumber: 0,
  };
}

function detectAppUpdateEvent(beforeData, afterData) {
  if (!afterData) return null;
  const prevVer = cleanString(beforeData && (beforeData.latest_version || beforeData.latestVersion));
  const nextVer = cleanString(afterData.latest_version || afterData.latestVersion);
  if (!nextVer || nextVer === prevVer) return null;

  const notes = cleanString(afterData.release_notes || afterData.releaseNotes) ||
    'A new SanFlix Pro update is ready with improvements and fixes.';
  return {
    eventKey: `app_update_${nextVer.replace(/[^a-zA-Z0-9._-]/g, '_')}`,
    category: 'APP_UPDATE',
    deepLinkType: 'app_update',
    topic: TOPICS.APP_UPDATES,
    title: `SanFlix Pro v${nextVer} Available`,
    message: notes,
    posterUrl: '',
    targetId: nextVer,
    seasonNumber: 0,
    episodeNumber: 0,
  };
}

/**
 * Builds an FCM data-only high-priority Android message so SanFlixMessagingService
 * always runs in foreground & background to render the native expandable notification
 * with launcher icon branding, WATCH NOW + LATER actions, and user preference filtering.
 */
function buildFcmMessage(event) {
  return {
    topic: event.topic,
    android: {
      priority: 'high',
      ttl: 24 * 60 * 60 * 1000,
    },
    data: {
      event_key: event.eventKey,
      title: event.title,
      body: event.message,
      message: event.message,
      type: event.deepLinkType,
      category: event.category,
      target_id: event.targetId,
      poster_url: event.posterUrl || '',
      season_number: String(event.seasonNumber || 0),
      episode_number: String(event.episodeNumber || 0),
    },
  };
}

module.exports = {
  TOPICS,
  detectContentPublishEvent,
  detectAppUpdateEvent,
  buildFcmMessage,
};
