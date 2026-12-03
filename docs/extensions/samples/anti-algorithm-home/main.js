// Anti-algorithm Home row — a reference extension for docs/extensions/API.md.
//
// What it does: one section at the end of Home, drawn only from the songs you saved yourself
// and left alone for a while: liked at least two weeks ago, not in your recent plays. A button
// gives the next row. Nothing here ranks by popularity, and nothing is sent anywhere: it reads
// your library through the app's own account and stops.
//
// Actions it uses (manifest.json): home.sections (the row), library.read (your Liked Songs and
// recent plays), storage (which row you are on). A block is JSON the app draws; this script
// never draws anything itself.

var DAY = 24 * 60 * 60 * 1000;
var OLDER_THAN = 14 * DAY;   // a song saved within two weeks is not "forgotten" yet
var ROW = 10;                // songs per row

// Your recent plays, as a set of uris. A failure here (no account yet, a temporary error) is
// not fatal: with no list, nothing is filtered out.
function recentlyPlayed() {
  var seen = {};
  try {
    myspoti.spotify.search.recent().forEach(function (card) {
      if (card && card.uri) seen[card.uri] = true;
    });
  } catch (e) {
    // Keep going: the row is still useful without the filter.
  }
  return seen;
}

myspoti.provide('home', function () {
  var played = recentlyPlayed();
  var now = Date.now();
  var page = myspoti.spotify.library.likedTracks(0, 50);
  var pool = page.items.filter(function (saved) {
    if (!saved.track || !saved.track.uri || played[saved.track.uri]) return false;
    var added = Date.parse(saved.addedAt || '');
    return isNaN(added) || now - added > OLDER_THAN;
  });
  if (pool.length === 0) return [];   // nothing to say: an empty Home row is worse than none

  // The same row all day, a different one tomorrow, and a new one on every "Another row":
  // a counter in the extension's own storage, so no random order flickers between refreshes.
  var row = Number(myspoti.storage.get('row') || 0);
  var day = Math.floor(now / DAY);
  var start = (day * 7 + row * 3) % pool.length;
  var picks = [];
  var seen = {};
  for (var i = 0; i < pool.length && picks.length < ROW; i++) {
    var saved = pool[(start + i) % pool.length];
    if (seen[saved.track.uri]) continue;
    seen[saved.track.uri] = true;
    picks.push(saved.track);
  }

  return [{
    type: 'section',
    title: 'Saved, not played lately',
    subtitle: 'From your Liked Songs, not from the algorithm',
    blocks: [
      { type: 'tracks', items: picks.map(function (t) {
        return { uri: t.uri, title: t.title, subtitle: t.artist, image: t.cover || undefined };
      }) },
      { type: 'button', label: 'Another row', icon: 'refresh', action: 'reroll' }
    ]
  }];
});

// The row's button. A tap is handled in this hook; the app asks for Home again afterwards
// because the script says so with refresh('home').
myspoti.provide('tap', function (e) {
  if (e.action !== 'reroll') return;
  myspoti.storage.set('row', Number(myspoti.storage.get('row') || 0) + 1);
  myspoti.ui.refresh('home');
});
