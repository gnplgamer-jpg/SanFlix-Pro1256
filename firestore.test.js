const { test, before, after, beforeEach } = require('node:test');
const { readFileSync } = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = process.env.GCP_PROJECT || 'demo-no-project';
const [EMULATOR_HOST, EMULATOR_PORT_STR] = (
  process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8085'
).split(':');
const EMULATOR_PORT = parseInt(EMULATOR_PORT_STR, 10);

let testEnv;

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: EMULATOR_HOST,
      port: EMULATOR_PORT,
      rules: readFileSync('firestore.rules', 'utf8')
    }
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test('Guest mode can read public catalog and config but cannot list admin_config or write catalog or read private user data', async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection('movies').get());
  await assertSucceeds(unauthDb.collection('web_series').get());
  await assertSucceeds(unauthDb.collection('live_tv').get());
  await assertSucceeds(unauthDb.collection('actresses').get());
  await assertSucceeds(unauthDb.collection('notifications').get());
  await assertSucceeds(unauthDb.doc('admin_config/ads').get());
  await assertSucceeds(unauthDb.doc('admin_config/app_update').get());
  await assertSucceeds(unauthDb.doc('admin_config/support').get());

  await assertFails(unauthDb.collection('admin_config').get());
  await assertFails(unauthDb.doc('users/alice').get());
  await assertFails(unauthDb.collection('users').get());
  await assertFails(unauthDb.doc('users/alice/my_list/t1').set({ titleId: 't1', title: 'Test' }));
  await assertFails(unauthDb.doc('movies/m1').set({ title: 'Unauthorized' }));
  await assertFails(unauthDb.doc('live_tv/live_zoom').set({ name: 'Zoom' }));
  await assertFails(unauthDb.doc('admin_config/app_update').set({ latest_version: '9.9.9' }));
  await assertFails(unauthDb.doc('admin_config/support').set({ whatsapp_number: '123456' }));
});

test('Only verified admin can write admin_config, movies, web_series, live_tv, actresses, notifications and list users', async () => {
  const adminDb = testEnv.authenticatedContext('admin_uid', {
    email: 'chanelentertainment93@gmail.com',
    email_verified: true
  }).firestore();

  const unverifiedAdminDb = testEnv.authenticatedContext('admin_unverified_uid', {
    email: 'chanelentertainment93@gmail.com',
    email_verified: false
  }).firestore();

  const regularDb = testEnv.authenticatedContext('alice_uid', {
    email: 'alice@example.com',
    email_verified: true
  }).firestore();

  await assertSucceeds(
    adminDb.doc('admin_config/ads').set({
      unity_game_id: '14851',
      unityGameId: '14851',
      rewarded_placement_id: 'Rewarded_Android',
      rewardedPlacementId: 'Rewarded_Android',
      interstitial_placement_id: 'Interstitial_Android',
      interstitialPlacementId: 'Interstitial_Android',
      enable_real_ads: false,
      enableRealAds: false
    })
  );
  await assertSucceeds(
    adminDb.doc('admin_config/app_update').set({
      latest_version: '1.2.0',
      apk_url: 'https://example.com/sanflix.apk',
      download_url: 'https://example.com/sanflix.apk',
      release_notes: 'Ultra Boost HDR & Live Alerts'
    })
  );
  await assertSucceeds(
    adminDb.doc('movies/m_1').set({
      title: 'Admin Movie',
      streamUrl: 'https://example.com/movie.m3u8',
      is_featured: true,
      published: true
    })
  );
  await assertSucceeds(
    adminDb.doc('web_series/ws_1').set({
      title: 'Admin Series',
      series: true,
      published: true
    })
  );
  await assertSucceeds(
    adminDb.doc('live_tv/live_zoom').set({
      name: 'Zoom',
      category: 'Music',
      streamUrl: 'https://example.com/zoom.m3u8',
      published: true
    })
  );
  await assertSucceeds(adminDb.doc('live_tv/live_zoom').delete());
  await assertSucceeds(
    adminDb.doc('admin_config/support').set({
      whatsapp_number: '9779800000000',
      whatsapp_message: 'Hello SanFlix-Pro Support'
    })
  );
  await assertSucceeds(
    adminDb.doc('notifications/n_1').set({
      title: 'New Movie Added',
      message: 'Admin Movie is now streaming!',
      category: 'NEW_MOVIE'
    })
  );
  await assertSucceeds(adminDb.collection('users').get());

  // Unverified admin token must be denied
  await assertFails(unverifiedAdminDb.doc('movies/m_unverified').set({ title: 'Blocked' }));
  await assertFails(unverifiedAdminDb.collection('users').get());

  // Regular authenticated users must be denied admin writes and listing all users
  await assertFails(regularDb.doc('admin_config/ads').set({ enableRealAds: true }));
  await assertFails(regularDb.doc('admin_config/app_update').set({ latest_version: '2.0.0' }));
  await assertFails(regularDb.doc('admin_config/support').set({ whatsapp_number: '000000' }));
  await assertFails(regularDb.doc('movies/m_2').set({ title: 'Hack' }));
  await assertFails(regularDb.doc('live_tv/live_hack').set({ name: 'Hack TV' }));
  await assertFails(regularDb.doc('notifications/n_2').set({ title: 'Spam' }));
  await assertFails(regularDb.collection('users').get());
});

test('Owner-isolated user profile, my_list, watch_history queries and deletion enforce strict uid and schema bounds', async () => {
  const aliceDb = testEnv.authenticatedContext('alice_uid', {
    email: 'alice@example.com',
    email_verified: true
  }).firestore();

  const bobDb = testEnv.authenticatedContext('bob_uid', {
    email: 'bob@example.com',
    email_verified: true
  }).firestore();

  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.doc('users/alice_uid').set({
      displayName: 'Alice',
      email: 'alice@example.com',
      selectedTheme: 'CRIMSON_BLACK',
      dataSaverEnabled: false,
      updatedAt: now
    })
  );
  await assertSucceeds(
    aliceDb.doc('users/alice_uid/my_list/m_1').set({
      titleId: 'm_1',
      title: 'Admin Movie',
      language: 'Hindi',
      qualityBadge: '4K HDR',
      addedAt: now
    })
  );
  await assertSucceeds(
    aliceDb.doc('users/alice_uid/watch_history/m_1').set({
      titleId: 'm_1',
      title: 'Admin Movie',
      episodeLabel: '4K HDR',
      positionMs: 12000,
      durationMs: 60000,
      progressFraction: 0.2,
      updatedAt: now
    })
  );

  // Mirror exact ordered queries from SanFlixRepository
  await assertSucceeds(
    aliceDb.collection('users/alice_uid/my_list').orderBy('addedAt', 'desc').get()
  );
  await assertSucceeds(
    aliceDb.collection('users/alice_uid/watch_history').orderBy('updatedAt', 'desc').get()
  );

  // Invalid theme & negative watch position rejected
  await assertFails(
    aliceDb.doc('users/alice_uid').set({
      displayName: 'Alice',
      selectedTheme: 'UNKNOWN_THEME',
      dataSaverEnabled: false
    })
  );
  await assertFails(
    aliceDb.doc('users/alice_uid/watch_history/m_2').set({
      titleId: 'm_2',
      title: 'Bad Progress',
      positionMs: -1,
      durationMs: 60000
    })
  );

  // Cross-user isolation
  await assertFails(bobDb.doc('users/alice_uid').get());
  await assertFails(bobDb.doc('users/alice_uid/my_list/m_1').get());
  await assertFails(bobDb.doc('users/alice_uid').delete());
  await assertFails(
    bobDb.doc('users/alice_uid/watch_history/m_1').set({
      titleId: 'm_1',
      title: 'Tampered',
      positionMs: 0,
      durationMs: 100
    })
  );

  // Owner account data cleanup succeeds
  await assertSucceeds(aliceDb.doc('users/alice_uid/my_list/m_1').delete());
  await assertSucceeds(aliceDb.doc('users/alice_uid/watch_history/m_1').delete());
  await assertSucceeds(aliceDb.doc('users/alice_uid').delete());
});

test('Users can submit valid unresolved broken-link reports while only verified admin can read or resolve them', async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const regularDb = testEnv.authenticatedContext('alice_uid', {
    email: 'alice@example.com',
    email_verified: true
  }).firestore();
  const adminDb = testEnv.authenticatedContext('admin_uid', {
    email: 'chanelentertainment93@gmail.com',
    email_verified: true
  }).firestore();

  await assertSucceeds(
    unauthDb.doc('reports/r_1').set({
      contentId: 'm_1',
      collection: 'movies',
      contentTitle: 'Admin Movie',
      failedUrl: 'https://example.com/broken.m3u8',
      description: 'Video not loading',
      resolved: false,
      updatedUrl: ''
    })
  );

  // Reject creating pre-resolved report or blank contentTitle
  await assertFails(
    unauthDb.doc('reports/r_bad').set({
      contentTitle: 'Spoofed',
      failedUrl: 'https://example.com/broken.m3u8',
      resolved: true
    })
  );
  await assertFails(
    unauthDb.doc('reports/r_blank').set({
      contentTitle: '',
      failedUrl: 'https://example.com/broken.m3u8',
      resolved: false
    })
  );

  await assertFails(unauthDb.collection('reports').get());
  await assertFails(regularDb.collection('reports').get());
  await assertFails(regularDb.doc('reports/r_1').update({ resolved: true }));
  await assertSucceeds(adminDb.collection('reports').get());
  await assertSucceeds(
    adminDb.doc('reports/r_1').update({
      resolved: true,
      updatedUrl: 'https://example.com/fixed.m3u8'
    })
  );
});
