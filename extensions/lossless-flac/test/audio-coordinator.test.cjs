const assert = require('node:assert/strict');
const { readFileSync } = require('node:fs');
const { test } = require('node:test');
const vm = require('node:vm');

const src = readFileSync(require('node:path').join(__dirname, '../src/09-hooks-ui.js'), 'utf8')
  .split('// ── Hook: `download-source`')[0];
const names = ['Netease', 'Tidal', 'Qobuz', 'QobuzBackup', 'Deezer', 'JioSaavn', 'QqMusic', 'Amazon', 'Youtube'];
const track = { id: 'fixture', title: 'Fixture', uri: 'fixture:fixture' };
const flac = () => ({ format: 'flac', bitDepth: 16, sampleRate: 44100, url: 'https://media.example.invalid/fixture.flac' });

function load(answers = {}, hasTime = () => true, results = true) {
  let hook;
  const calls = [];
  const context = {
    myspoti: { provide: (_, fn) => { hook = fn; }, storage: { get() {}, set() {} } },
    Date, aheadMode: false, memStreamCache: {}, recentStreamPick: {}, BUDGET: { ahead: 1, audio: 2 },
    withBudget: (_, ahead, fn) => { context.aheadMode = ahead; return fn(); },
    hostHas: name => name === 'results' && results, hasTime,
    settingList: () => ['netease', 'tidal'], settingBool: (_, fallback) => fallback,
    settingStr: (_, fallback) => fallback, normalizeTrackInput: input => input,
    notify() {}, log() {}, appendDiag() {}, describeMediaSource: media => media.format,
    qualityTierRank: media => media.format === 'flac' ? 3 : 1,
    toStreamSource: media => ({ codec: media.format, url: media.url }),
  };
  for (const name of names) context['resolve' + name + 'Source'] = () => {
    calls.push(name);
    return answers[name]?.() ?? null;
  };
  vm.runInNewContext(src, context);
  return { hook, calls };
}

test('ordinary repeat is not a transport failure; explicit retry skips the recent failed candidate', () => {
  const { hook, calls } = load({ Netease: flac, Tidal: flac });
  hook(track);
  hook(track);
  hook({ ...track, again: 'true' });
  hook({ ...track, again: true });
  assert.deepEqual(calls, ['Netease', 'Netease', 'Netease', 'Tidal']);
});

test('prefetch cannot skip the previous foreground candidate; CD FLAC is preferred to known lossy', () => {
  const { hook, calls } = load({
    Netease: () => ({ format: 'm4a', url: 'https://media.example.invalid/fixture.m4a' }),
    Tidal: flac,
  });
  assert.equal(hook(track).codec, 'flac');
  assert.equal(hook({ ...track, again: true, ahead: true }).codec, 'flac');
  assert.deepEqual(calls, ['Netease', 'Tidal', 'Netease', 'Tidal']);
});

test('budget exhaustion is transient, not a catalog miss', () => {
  const { hook } = load({}, () => false);
  assert.equal(hook(track).outcome, 'network');
  assert.match(hook(track).detail, /^Timeout:/);
});

test('thrown provider and ambiguous nulls have distinct outcomes from confirmed negatives', () => {
  const failed = load({ Netease: () => { throw Error('synthetic'); } }).hook(track);
  assert.equal(failed.outcome, 'network');
  assert.match(failed.detail, /^Provider error:/);
  const unknown = load().hook(track);
  assert.equal(unknown.outcome, 'network');
  assert.match(unknown.detail, /^Unverified:/);
  const none = () => ({ outcome: 'not-found' });
  assert.equal(load({ Netease: none, Tidal: none }).hook(track).outcome, 'not-found');
  assert.equal(load({ Netease: none }).hook(track).outcome, 'network');
  assert.equal(load({}, () => false, false).hook(track), null);
});

test('an unknown payload format cannot be advertised as lossless', () => {
  const { hook } = load({ Netease: () => ({ ...flac(), format: 'opaque' }) });
  assert.equal(hook(track).outcome, 'network');
  assert.match(hook(track).detail, /^Provider error:/);
});
