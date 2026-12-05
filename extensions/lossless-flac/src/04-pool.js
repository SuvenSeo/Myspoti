// ── 04-pool.js ──
  // ── Optional Cloud Pool v2 Client (Shared Accounts + Instance Discovery) ───

  var POOL_ACCOUNTS_TTL_MS = 6 * 3600 * 1000;
  var POOL_DISCOVERY_TTL_MS = 6 * 3600 * 1000;

  function poolBaseUrl() {
    if (!settingBool('pool_enabled', false)) return '';
    return stripSlash(settingStr('pool_url', ''));
  }

  function poolReadKey() {
    return settingStr('pool_read_key', '');
  }

  function poolRequiresKey(base) {
    return !base || /\.vercel\.app/i.test(base);
  }

  function getSanitizedPoolStatus() {
    var st = myspoti.storage.get('pool.status');
    var base = poolBaseUrl();
    var readKey = poolReadKey();
    if (!base || (poolRequiresKey(base) && !readKey)) {
      if (st && st.error && /401/.test(String(st.error))) {
        myspoti.storage.remove('pool.status');
        clearCooldown('pool.accounts');
        clearCooldown('pool.discovery');
      }
      return {
        ok: false,
        noKey: true,
        at: Date.now(),
        note: 'Opzionale: nessun Cloud Pool configurato (le fonti FLAC/320k integrate funzionano senza chiave).'
      };
    }
    return st || null;
  }

  function poolAuthHeaders() {
    var h = {
      'User-Agent': 'LosslessFLAC-Android',
      'X-Pool-Client': 'v2'
    };
    var key = poolReadKey();
    if (key) h['Authorization'] = 'Bearer ' + key;
    return h;
  }

  function poolField(obj, key, readKey) {
    if (!obj || typeof obj !== 'object') return '';
    var raw = obj[key];
    if (raw === undefined || raw === null) return '';
    var str = String(raw).trim();
    if (!str) return '';
    var dec = poolDecryptBody(str, readKey);
    return dec ? String(dec).trim() : '';
  }

  function poolAccountsArray(root, service) {
    if (!root || typeof root !== 'object') return [];
    var node = root[service];
    if (Array.isArray(node)) return node;
    if (node && Array.isArray(node.accounts)) return node.accounts;
    return [];
  }

  function extractUrlsFromDiscovery(json) {
    var raw = [];
    if (Array.isArray(json)) {
      raw = json;
    } else if (json && typeof json === 'object') {
      var keys = ['instances', 'streaming', 'api', 'urls', 'data', 'servers'];
      for (var i = 0; i < keys.length; i++) {
        if (Array.isArray(json[keys[i]])) raw = raw.concat(json[keys[i]]);
      }
    }
    var out = [];
    var seen = {};
    for (var j = 0; j < raw.length; j++) {
      var item = raw[j];
      var u = typeof item === 'string' ? item : (item && (item.url || item.baseUrl || item.host));
      if (!u) continue;
      u = stripSlash(String(u).trim());
      if (!/^https:\/\//i.test(u)) continue;
      var k = u.toLowerCase();
      if (!seen[k]) {
        seen[k] = true;
        out.push(u);
      }
    }
    return out;
  }

  function getPoolAccounts(force) {
    var empty = { tidal: [], qobuz: [], deezer: [], apple: [], amazon: [] };
    if (!settingBool('pool_enabled', false)) return empty;
    var base = poolBaseUrl();
    var readKey = poolReadKey();
    if (!base || (poolRequiresKey(base) && !readKey)) {
      getSanitizedPoolStatus();
      return empty;
    }

    var cached = myspoti.storage.get('pool.accounts');
    var now = Date.now();
    if (!force && cached && cached.at && (now - cached.at < POOL_ACCOUNTS_TTL_MS)) {
      return cached.data;
    }
    if (!base || !hasTime(2800)) {
      return (cached && cached.data) || empty;
    }
    if (!force && isCooledDown('pool.accounts')) {
      return (cached && cached.data) || empty;
    }

    var r = httpGet(base + '/api/accounts', poolAuthHeaders(), 3500);
    if (r.status === 404 && hasTime(2500)) {
      r = httpGet(base + '/api/sources', poolAuthHeaders(), 3500);
    }

    if (!r.ok || !r.json) {
      var reason = r.status === 401
        ? 'HTTP 401 (chiave Cloud Pool mancante o non valida)'
        : ('HTTP ' + (r.status || 'ERR'));
      myspoti.storage.set('pool.status', { ok: false, at: now, error: reason });
      markCooldown('pool.accounts', r.status === 401 ? HARD_COOLDOWN_MS : SOFT_COOLDOWN_MS, reason);
      return (cached && cached.data) || { tidal: [], qobuz: [], deezer: [], apple: [], amazon: [] };
    }

    var root = r.json;
    var parsed = { tidal: [], qobuz: [], deezer: [], apple: [], amazon: [] };

    var tArr = poolAccountsArray(root, 'tidal');
    for (var ti = 0; ti < tArr.length; ti++) {
      var to = tArr[ti];
      var tTok = poolField(to, 'token', readKey);
      if (!tTok) continue;
      parsed.tidal.push({
        id: to.id || 0,
        token: tTok,
        refreshToken: poolField(to, 'refreshToken', readKey),
        countryCode: poolField(to, 'countryCode', readKey) || 'US',
        premium: to.premium !== false
      });
    }

    var qArr = poolAccountsArray(root, 'qobuz');
    for (var qi = 0; qi < qArr.length; qi++) {
      var qo = qArr[qi];
      var qTok = poolField(qo, 'token', readKey);
      var qApp = poolField(qo, 'appId', readKey);
      var qSec = poolField(qo, 'appSecret', readKey);
      if (!qTok || !qApp || !qSec) continue;
      parsed.qobuz.push({
        id: qo.id || 0,
        token: qTok,
        appId: qApp,
        appSecret: qSec,
        premium: qo.premium !== false
      });
    }

    var dArr = poolAccountsArray(root, 'deezer');
    for (var di = 0; di < dArr.length; di++) {
      var dObj = dArr[di];
      var dArl = poolField(dObj, 'arl', readKey);
      if (!dArl) continue;
      parsed.deezer.push({
        id: dObj.id || 0,
        arl: dArl,
        premium: dObj.premium !== false
      });
    }

    var aArr = poolAccountsArray(root, 'apple-music');
    for (var ai = 0; ai < aArr.length; ai++) {
      var aObj = aArr[ai];
      var aTok = poolField(aObj, 'token', readKey);
      if (!aTok) continue;
      parsed.apple.push({
        id: aObj.id || 0,
        mediaUserToken: aTok,
        premium: aObj.premium !== false
      });
    }

    var amzArr = poolAccountsArray(root, 'amazon-music');
    for (var mi = 0; mi < amzArr.length; mi++) {
      var mObj = amzArr[mi];
      var mBase = mObj && mObj.baseUrl ? stripSlash(String(mObj.baseUrl).trim()) : '';
      if (!mBase) continue;
      parsed.amazon.push({
        id: mObj.id || 0,
        baseUrl: mBase,
        bypassToken: poolField(mObj, 'bypassToken', readKey),
        turnstileJwt: poolField(mObj, 'turnstileJwt', readKey),
        expiresAt: mObj.turnstileJwtExpiresAt ? (Date.parse(mObj.turnstileJwtExpiresAt) || 0) : 0
      });
    }

    myspoti.storage.set('pool.accounts', { at: now, data: parsed });
    myspoti.storage.set('pool.status', {
      ok: true,
      at: now,
      counts: {
        tidal: parsed.tidal.length,
        qobuz: parsed.qobuz.length,
        deezer: parsed.deezer.length,
        apple: parsed.apple.length,
        amazon: parsed.amazon.length
      }
    });
    clearCooldown('pool.accounts');
    return parsed;
  }

  function getPoolDiscovery(force) {
    var out = { tidal: [], qobuz: [], deezer: [] };
    if (!settingBool('pool_enabled', false)) return out;
    var base = poolBaseUrl();
    var readKey = poolReadKey();
    if (!base || (poolRequiresKey(base) && !readKey)) {
      return out;
    }

    var cached = myspoti.storage.get('pool.discovery');
    var now = Date.now();
    if (!force && cached && cached.at && (now - cached.at < POOL_DISCOVERY_TTL_MS)) {
      return cached.data;
    }
    if (!hasTime(2800) || (!force && isCooledDown('pool.discovery'))) {
      return (cached && cached.data) || out;
    }

    var headers = poolAuthHeaders();
    var reqs = [
      { url: base + '/api/discovery/tidal', headers: headers, timeout: 3000 },
      { url: base + '/api/discovery/qobuz', headers: headers, timeout: 3000 },
      { url: base + '/api/instances/deezer', headers: headers, timeout: 3000 }
    ];
    var resps = httpBatch(reqs, 3200);
    if (resps[0] && resps[0].ok && resps[0].json) out.tidal = extractUrlsFromDiscovery(resps[0].json);
    if (resps[1] && resps[1].ok && resps[1].json) out.qobuz = extractUrlsFromDiscovery(resps[1].json);
    if (resps[2] && resps[2].ok && resps[2].json) out.deezer = extractUrlsFromDiscovery(resps[2].json);

    if (!out.tidal.length && !out.qobuz.length && !out.deezer.length) {
      markCooldown('pool.discovery', SOFT_COOLDOWN_MS, 'no discovery instances');
      return (cached && cached.data) || out;
    }

    myspoti.storage.set('pool.discovery', { at: now, data: out });
    clearCooldown('pool.discovery');
    return out;
  }

  function orderHealthyUrls(urls, prefix) {
    var fresh = [];
    var cooled = [];
    var seen = {};
    for (var i = 0; i < urls.length; i++) {
      var u = stripSlash(urls[i]);
      if (!u) continue;
      var k = u.toLowerCase();
      if (seen[k]) continue;
      seen[k] = true;
      if (isCooledDown(prefix + ':' + k)) cooled.push(u);
      else fresh.push(u);
    }
    return fresh.concat(cooled.slice(0, 1));
  }
