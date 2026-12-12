'use strict';

const admin = require('firebase-admin');
const { getFirestore, FieldValue } = require('firebase-admin/firestore');
const { getMessaging } = require('firebase-admin/messaging');
const { onDocumentWritten } = require('firebase-functions/v2/firestore');
const { logger } = require('firebase-functions');

const {
  detectContentPublishEvent,
  detectAppUpdateEvent,
  buildFcmMessage,
} = require('./publishNotificationEngine');

admin.initializeApp();

// Exact named Firestore Enterprise database provisioned for SanFlix Pro
const DATABASE_ID = 'ai-studio-android-sanflixp-c931eba8-1093-47f8-8cc2-0e1b93543e0a';
const db = getFirestore(DATABASE_ID);

/**
 * Atomically claims an eventKey inside `notification_dispatch_log/{eventKey}` using a
 * Firestore transaction before sending via FCM. Prevents duplicate notifications even
 * if Cloud Functions retries an event.
 */
async function dispatchOnceViaFcm(event) {
  if (!event || !event.eventKey) return { sent: false, reason: 'no_event' };

  const logRef = db.collection('notification_dispatch_log').doc(event.eventKey);
  const notifRef = db.collection('notifications').doc(event.eventKey);

  const claimed = await db.runTransaction(async (tx) => {
    const existing = await tx.get(logRef);
    if (existing.exists) {
      return false;
    }
    tx.create(logRef, {
      eventKey: event.eventKey,
      category: event.category,
      deepLinkType: event.deepLinkType,
      topic: event.topic,
      targetId: event.targetId,
      seasonNumber: event.seasonNumber || 0,
      episodeNumber: event.episodeNumber || 0,
      status: 'DISPATCHING',
      createdAt: FieldValue.serverTimestamp(),
    });
    tx.set(
      notifRef,
      {
        eventKey: event.eventKey,
        title: event.title,
        message: event.message,
        posterUrl: event.posterUrl || '',
        targetContentId: event.targetId,
        targetId: event.targetId,
        seasonNumber: event.seasonNumber || 0,
        episodeNumber: event.episodeNumber || 0,
        type: event.category,
        category: event.category,
        topic: event.topic,
        dispatchedByBackend: true,
        createdAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
    return true;
  });

  if (!claimed) {
    logger.info(`Duplicate publish notification suppressed for eventKey=${event.eventKey}`);
    return { sent: false, reason: 'duplicate' };
  }

  try {
    const fcmMessage = buildFcmMessage(event);
    const messageId = await getMessaging().send(fcmMessage);
    await logRef.update({
      status: 'SENT',
      fcmMessageId: messageId,
      sentAt: FieldValue.serverTimestamp(),
    });
    logger.info(`Automatic FCM notification sent: eventKey=${event.eventKey}, topic=${event.topic}, msgId=${messageId}`);
    return { sent: true, messageId };
  } catch (err) {
    // Roll back dispatch claim on transient FCM failure so a retry can succeed cleanly
    await logRef.delete().catch(() => {});
    logger.error(`FCM dispatch failed for eventKey=${event.eventKey}`, err);
    throw err;
  }
}

exports.onMoviePublished = onDocumentWritten(
  {
    document: 'movies/{movieId}',
    database: DATABASE_ID,
  },
  async (event) => {
    const beforeData = event.data && event.data.before.exists ? event.data.before.data() : null;
    const afterData = event.data && event.data.after.exists ? event.data.after.data() : null;
    const alert = detectContentPublishEvent('movies', event.params.movieId, beforeData, afterData);
    if (!alert) return;
    await dispatchOnceViaFcm(alert);
  }
);

exports.onWebSeriesPublished = onDocumentWritten(
  {
    document: 'web_series/{seriesId}',
    database: DATABASE_ID,
  },
  async (event) => {
    const beforeData = event.data && event.data.before.exists ? event.data.before.data() : null;
    const afterData = event.data && event.data.after.exists ? event.data.after.data() : null;
    const alert = detectContentPublishEvent('web_series', event.params.seriesId, beforeData, afterData);
    if (!alert) return;
    await dispatchOnceViaFcm(alert);
  }
);

exports.onLiveTvPublished = onDocumentWritten(
  {
    document: 'live_tv/{channelId}',
    database: DATABASE_ID,
  },
  async (event) => {
    const beforeData = event.data && event.data.before.exists ? event.data.before.data() : null;
    const afterData = event.data && event.data.after.exists ? event.data.after.data() : null;
    const alert = detectContentPublishEvent('live_tv', event.params.channelId, beforeData, afterData);
    if (!alert) return;
    await dispatchOnceViaFcm(alert);
  }
);

exports.onAppUpdatePublished = onDocumentWritten(
  {
    document: 'admin_config/app_update',
    database: DATABASE_ID,
  },
  async (event) => {
    const beforeData = event.data && event.data.before.exists ? event.data.before.data() : null;
    const afterData = event.data && event.data.after.exists ? event.data.after.data() : null;
    const alert = detectAppUpdateEvent(beforeData, afterData);
    if (!alert) return;
    await dispatchOnceViaFcm(alert);
  }
);
