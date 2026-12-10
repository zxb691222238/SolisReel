'use strict';

const http = require('node:http');
const https = require('node:https');
const net = require('node:net');
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');

function parseArgs(argv) {
  let port = 19803;
  let dataDir = path.join(process.cwd(), 'catpaw-data');
  for (let i = 2; i < argv.length; i++) {
    if (argv[i] === '--port' && argv[i + 1]) {
      const p = Number(argv[i + 1]);
      if (Number.isFinite(p) && p > 0) port = p;
      i++;
    } else if (argv[i] === '--data-dir' && argv[i + 1]) {
      dataDir = argv[i + 1];
      i++;
    }
  }
  return { port, dataDir };
}

const { port: BRIDGE_PORT, dataDir: DATA_DIR } = parseArgs(process.argv);
fs.mkdirSync(DATA_DIR, { recursive: true });
process.on('uncaughtException', (e) => {
  if (e && e.code === 'ERR_HTTP_HEADERS_SENT') return;
  console.error('[catpaw-android-bridge] uncaughtException:', e);
});

function stripMd5Suffix(rawUrl) {
  const s = String(rawUrl || '').trim();
  const qIdx = s.indexOf('?');
  const hIdx = s.indexOf('#');
  const cut = Math.min(qIdx === -1 ? s.length : qIdx, hIdx === -1 ? s.length : hIdx);
  const head = s.slice(0, cut);
  const tail = s.slice(cut);
  if (head.toLowerCase().endsWith('.js.md5')) {
    return head.slice(0, -4) + tail;
  }
  return s;
}

function fetchWithBasicAuth(rawUrl, timeoutMs = 45000, redirects = 5) {
  return new Promise((resolve, reject) => {
    let parsed;
    try {
      parsed = new URL(rawUrl);
    } catch (e) {
      return reject(new Error(`Invalid URL: ${rawUrl}`));
    }
    const headers = {
      'User-Agent': 'okhttp/4.12.0',
      'Accept': '*/*',
    };
    if (parsed.username || parsed.password) {
      const creds = `${decodeURIComponent(parsed.username)}:${decodeURIComponent(parsed.password)}`;
      headers['Authorization'] = `Basic ${Buffer.from(creds).toString('base64')}`;
    }
    const lib = parsed.protocol === 'https:' ? https : http;
    const req = lib.request(
      {
        protocol: parsed.protocol,
        hostname: parsed.hostname,
        port: parsed.port || undefined,
        path: parsed.pathname + parsed.search,
        method: 'GET',
        headers,
        timeout: timeoutMs,
      },
      (res) => {
        if (
          res.statusCode &&
          res.statusCode >= 300 &&
          res.statusCode < 400 &&
          res.headers.location &&
          redirects > 0
        ) {
          res.resume();
          const nextUrl = new URL(res.headers.location, parsed).toString();
          return fetchWithBasicAuth(nextUrl, timeoutMs, redirects - 1).then(resolve, reject);
        }
        const chunks = [];
        res.on('data', (c) => chunks.push(c));
        res.on('end', () => {
          const buf = Buffer.concat(chunks);
          if (!res.statusCode || res.statusCode < 200 || res.statusCode >= 300) {
            return reject(new Error(`HTTP ${res.statusCode || 0} fetching ${parsed.origin}${parsed.pathname}`));
          }
          resolve(buf);
        });
      }
    );
    req.on('timeout', () => req.destroy(new Error(`Timeout fetching ${parsed.hostname}`)));
    req.on('error', reject);
    req.end();
  });
}

function localHttpJson(targetUrl, method = 'GET', bodyObj = null, timeoutMs = 30000) {
  return new Promise((resolve, reject) => {
    const parsed = new URL(targetUrl);
    const payload = bodyObj != null ? JSON.stringify(bodyObj) : null;
    const headers = { 'Accept': 'application/json' };
    if (payload != null) {
      headers['Content-Type'] = 'application/json; charset=utf-8';
      headers['Content-Length'] = Buffer.byteLength(payload);
    }
    const req = http.request(
      {
        hostname: parsed.hostname,
        port: parsed.port,
        path: parsed.pathname + parsed.search,
        method,
        headers,
        timeout: timeoutMs,
      },
      (res) => {
        const chunks = [];
        res.on('data', (c) => chunks.push(c));
        res.on('end', () => {
          const text = Buffer.concat(chunks).toString('utf8');
          resolve({ status: res.statusCode || 0, text });
        });
      }
    );
    req.on('timeout', () => req.destroy(new Error(`Local CatPaw request timeout: ${targetUrl}`)));
    req.on('error', reject);
    if (payload != null) req.write(payload);
    req.end();
  });
}

function allocateFreePort() {
  return new Promise((resolve, reject) => {
    const srv = net.createServer();
    srv.unref();
    srv.on('error', reject);
    srv.listen(0, '127.0.0.1', () => {
      const addr = srv.address();
      const p = addr && typeof addr === 'object' ? addr.port : 0;
      srv.close(() => resolve(p));
    });
  });
}

async function ensureCatpawBundleFile(rawUrl) {
  const jsUrl = stripMd5Suffix(rawUrl);
  const hash = crypto.createHash('sha1').update(jsUrl).digest('hex').slice(0, 16);
  const bundleDir = path.join(DATA_DIR, 'bundles', hash);
  const jsPath = path.join(bundleDir, 'index.js');
  const md5Path = path.join(bundleDir, 'index.js.md5');
  fs.mkdirSync(bundleDir, { recursive: true });

  let remoteMd5 = '';
  if (String(rawUrl || '').toLowerCase().split('?')[0].endsWith('.js.md5')) {
    try {
      const md5Buf = await fetchWithBasicAuth(rawUrl, 15000);
      remoteMd5 = md5Buf.toString('utf8').trim();
    } catch (_) {
      // fallback to downloading index.js directly
    }
  }

  let localMd5 = '';
  try {
    if (fs.existsSync(md5Path)) localMd5 = fs.readFileSync(md5Path, 'utf8').trim();
  } catch (_) {}

  const hasValidJs = fs.existsSync(jsPath) && fs.statSync(jsPath).size > 1024;
  if (!hasValidJs || (remoteMd5 && remoteMd5 !== localMd5)) {
    const jsBuf = await fetchWithBasicAuth(jsUrl, 60000);
    if (!jsBuf || jsBuf.length < 512) {
      throw new Error(`CatPaw bundle too small (${jsBuf ? jsBuf.length : 0} bytes)`);
    }
    fs.writeFileSync(jsPath, jsBuf);
    if (remoteMd5) {
      fs.writeFileSync(md5Path, remoteMd5, 'utf8');
    }
  }

  return { jsUrl, jsPath, bundleDir };
}

let activeBundle = null; // { jsUrl, jsPath, port, mod, initedSites: Set<string>, cookieSig }
let loadLock = Promise.resolve();

function parseUcTvCredential(raw) {
  const s = String(raw || '').trim();
  if (!s) return { token: '', refreshToken: '', ut: '', deviceId: '' };
  if (s.startsWith('{')) {
    try {
      const j = JSON.parse(s);
      return {
        token: String(j.access_token || j.token || j.uc_token || '').trim(),
        refreshToken: String(j.refresh_token || j.refreshToken || '').trim(),
        ut: String(j.ut || '').trim(),
        deviceId: String(j.device_id || j.deviceId || '').trim(),
      };
    } catch (_) {}
  }
  return { token: s, refreshToken: '', ut: '', deviceId: '' };
}

function normalizeDriveCookies(raw) {
  const src = raw && typeof raw === 'object' ? raw : {};
  const pick = (...keys) => {
    for (const k of keys) {
      for (const [rk, rv] of Object.entries(src)) {
        if (rk.toLowerCase() === k.toLowerCase() && typeof rv === 'string' && rv.trim()) {
          return rv.trim();
        }
      }
    }
    return '';
  };
  const uctv = parseUcTvCredential(pick('uc_token', 'uctoken', 'uc_tv'));
  return {
    quark: pick('quark', 'quark_cookie'),
    uc: pick('uc', 'uc_cookie'),
    uc_token: uctv.token,
    uc_refresh: uctv.refreshToken,
    uc_ut: uctv.ut,
    uc_device_id: pick('uc_tv_device_id') || uctv.deviceId,
    aliyun: pick('aliyun', 'ali', 'ali_token', 'alitoken'),
    pan115: pick('pan115', '115', 'y115', '115_cookie'),
    baidu: pick('baidu', 'baidu_cookie'),
    pan123: pick('pan123', '123', '123pan'),
    pan189: pick('pan189', '189', 'tianyi', 'cloud189'),
    guangya: pick('guangya', 'guangya_cookie'),
    xunlei: pick('xunlei', 'xunlei_cookie'),
    bilibili: pick('bilibili', 'bili', 'bili_cookie'),
  };
}

function buildCatpawStartConfig(norm) {
  return {
    sites: { list: [] },
    danmu: { autoPush: false, urls: [] },
    quark: { cookie: norm.quark },
    uc: {
      cookie: norm.uc,
      token: norm.uc_token,
      ut: norm.uc_ut,
      refresh_token: norm.uc_refresh,
      device_id: norm.uc_device_id,
    },
    ali: { token: norm.aliyun },
    y115: { cookie: norm.pan115 },
    pan115: { cookie: norm.pan115 },
    baidu: { cookie: norm.baidu, baidu_cookie: norm.baidu },
    pan123: { pan_auth: norm.pan123, auth: norm.pan123 },
    pan189: { cookie: norm.pan189 },
    tianyi: { cookie: norm.pan189 },
    guangya: { cookie: norm.guangya },
    xunlei: { cookie: norm.xunlei },
    bilibili: { cookie: norm.bilibili },
  };
}

function syncCatpawDbCookiesSync(stateDir, norm) {
  const ensureObj = (parent, key) => {
    if (!parent[key] || typeof parent[key] !== 'object') parent[key] = {};
    return parent[key];
  };
  for (const fname of ['default.db.json', 'test0.db.json']) {
    const dbPath = path.join(stateDir, fname);
    let db = {};
    try {
      if (fs.existsSync(dbPath)) {
        const parsed = JSON.parse(fs.readFileSync(dbPath, 'utf8'));
        if (parsed && typeof parsed === 'object') db = parsed;
      }
    } catch (_) {}
    const pan = ensureObj(db, 'pan');
    if (norm.quark) {
      ensureObj(db, 'quark').cookie = norm.quark;
      ensureObj(pan, 'quark').cookie = norm.quark;
    }
    if (norm.uc) {
      ensureObj(db, 'uc').cookie = norm.uc;
      ensureObj(pan, 'uc').cookie = norm.uc;
    }
    if (norm.uc_token) {
      const ucObj = ensureObj(db, 'uc');
      const panUc = ensureObj(pan, 'uc');
      ucObj.token = norm.uc_token;
      panUc.token = norm.uc_token;
      if (norm.uc_refresh) {
        ucObj.refresh_token = norm.uc_refresh;
        panUc.refreshToken = norm.uc_refresh;
      }
      if (norm.uc_ut) {
        ucObj.ut = norm.uc_ut;
        panUc.ut = norm.uc_ut;
      }
      if (norm.uc_device_id) {
        ucObj.device_id = norm.uc_device_id;
        panUc.deviceId = norm.uc_device_id;
      }
    }
    if (norm.aliyun) {
      ensureObj(db, 'ali').token = norm.aliyun;
      ensureObj(pan, 'ali').token = norm.aliyun;
    }
    if (norm.pan115) {
      ensureObj(db, 'y115').cookie = norm.pan115;
      ensureObj(db, 'pan115').cookie = norm.pan115;
      ensureObj(pan, 'pan115').cookie = norm.pan115;
      ensureObj(pan, 'y115').cookie = norm.pan115;
    }
    if (norm.baidu) {
      const b = ensureObj(db, 'baidu');
      b.cookie = norm.baidu;
      b.baidu_cookie = norm.baidu;
      ensureObj(db, 'baidu_driver').baidu_cookie = norm.baidu;
      ensureObj(pan, 'baidu').cookie = norm.baidu;
    }
    if (norm.pan123) {
      const p123 = ensureObj(db, 'pan123');
      p123.pan_auth = norm.pan123;
      p123.auth = norm.pan123;
      ensureObj(pan, 'pan123').auth = norm.pan123;
    }
    if (norm.pan189) {
      ensureObj(db, 'pan189').cookie = norm.pan189;
      ensureObj(pan, 'pan189').cookie = norm.pan189;
    }
    if (norm.guangya) {
      ensureObj(db, 'guangya').cookie = norm.guangya;
      ensureObj(pan, 'guangya').cookie = norm.guangya;
    }
    if (norm.xunlei) {
      ensureObj(db, 'xunlei').cookie = norm.xunlei;
      ensureObj(pan, 'xunlei').cookie = norm.xunlei;
    }
    try {
      fs.writeFileSync(dbPath, JSON.stringify(db, null, 2), 'utf8');
    } catch (_) {}
  }
}

async function pushCatpawHttpCredentials(port, norm) {
  const entries = [
    ['quark', 'cookie', norm.quark],
    ['uc', 'cookie', norm.uc],
    ['uc', 'token', norm.uc_token],
    ['uc', 'ut', norm.uc_ut],
    ['uc', 'refreshToken', norm.uc_refresh],
    ['uc', 'deviceId', norm.uc_device_id],
    ['baidu', 'cookie', norm.baidu],
    ['pan115', 'cookie', norm.pan115],
    ['y115', 'cookie', norm.pan115],
    ['ali', 'token', norm.aliyun],
    ['pan123', 'auth', norm.pan123],
    ['pan189', 'cookie', norm.pan189],
    ['guangya', 'cookie', norm.guangya],
  ].filter(([, , v]) => Boolean(v));
  if (entries.length === 0) return false;
  let anyOk = false;
  await Promise.all(
    entries.map(async ([provider, field, value]) => {
      try {
        const r = await localHttpJson(`http://127.0.0.1:${port}/website/api/credential/${provider}/${field}`, 'PUT', { value }, 3000);
        if (r.status >= 200 && r.status < 300) anyOk = true;
      } catch (_) {}
    })
  );
  return anyOk;
}

function isLikelyDirectMediaUrl(urlStr) {
  if (typeof urlStr !== 'string' || !/^https?:\/\//i.test(urlStr)) return false;
  return /\.(m3u8|mp4|mkv|flv|ts|mpd|webm|avi|mov)(\?|$)/i.test(urlStr)
    || /(byteimg\.com\/tos-|mime_type=video|video\/tos\/)/i.test(urlStr);
}

function isLikelyWebPlayerWrapper(urlStr) {
  if (typeof urlStr !== 'string' || !/^https?:\/\//i.test(urlStr)) return false;
  if (isLikelyDirectMediaUrl(urlStr)) return false;
  if (/(quark\.cn|uc\.cn|115\.com|aliyundrive|alipan|baidupcs|123pan|cloud\.189|ctfile)/i.test(urlStr)) return false;
  return /[?&]url=/i.test(urlStr)
    || /\/player(\b|\/|\?)/i.test(urlStr)
    || /parse\.php/i.test(urlStr)
    || /\/share\/[0-9a-f]{16,}/i.test(urlStr);
}

function normalizeCatpawPlayOutput(out, port) {
  const fixNode = (node) => {
    if (!node || typeof node !== 'object') return;
    if (typeof node.url === 'string' && node.url.startsWith('/')) {
      node.url = `http://127.0.0.1:${port}${node.url}`;
    } else if (Array.isArray(node.url)) {
      node.url = node.url.map((u) => (typeof u === 'string' && u.startsWith('/') ? `http://127.0.0.1:${port}${u}` : u));
    }
    const targetUrl = typeof node.url === 'string' ? node.url : '';
    if (Number(node.parse || 0) === 1 && isLikelyDirectMediaUrl(targetUrl)) {
      node.parse = 0;
    } else if (Number(node.parse || 0) === 0 && isLikelyWebPlayerWrapper(targetUrl)) {
      node.parse = 1;
    }
  };
  if (out && typeof out === 'object') {
    fixNode(out);
    if (out.data && typeof out.data === 'object') fixNode(out.data);
  }
  return out;
}

function withLoadLock(fn) {
  const next = loadLock.then(fn, fn);
  loadLock = next.catch(() => {});
  return next;
}

async function ensureCatpawServer(rawUrl, driveCookies = null) {
  return withLoadLock(async () => {
    const { jsUrl, jsPath, bundleDir } = await ensureCatpawBundleFile(rawUrl);
    const normCookies = normalizeDriveCookies(driveCookies);
    const hasAnyCookie = Object.values(normCookies).some(Boolean);
    const cookieSig = JSON.stringify(normCookies);

    if (activeBundle && activeBundle.jsUrl === jsUrl && activeBundle.port) {
      try {
        const probe = await localHttpJson(`http://127.0.0.1:${activeBundle.port}/config`, 'GET', null, 3000);
        if (probe.status >= 200 && probe.status < 300) {
          if (!hasAnyCookie || activeBundle.cookieSig === cookieSig) {
            return activeBundle;
          }
          const liveSynced = await pushCatpawHttpCredentials(activeBundle.port, normCookies);
          if (liveSynced) {
            activeBundle.cookieSig = cookieSig;
            return activeBundle;
          }
        }
      } catch (_) {}
    }

    if (activeBundle && activeBundle.mod && typeof activeBundle.mod.stop === 'function') {
      try {
        await activeBundle.mod.stop();
      } catch (_) {}
    }
    if (activeBundle && activeBundle.jsPath) {
      try {
        delete require.cache[require.resolve(activeBundle.jsPath)];
      } catch (_) {}
    }
    activeBundle = null;

    const port = await allocateFreePort();
    const stateDir = path.join(bundleDir, 'data');
    fs.mkdirSync(stateDir, { recursive: true });
    if (hasAnyCookie) {
      syncCatpawDbCookiesSync(stateDir, normCookies);
    }

    process.env.DEV_HTTP_PORT = String(port);
    process.env.NODE_PATH = stateDir;
    process.env.NODE_TLS_REJECT_UNAUTHORIZED = '0';
    globalThis.catServerFactory = (handler) => http.createServer(handler);
    globalThis.catDartServerPort = () => 0;
    globalThis.messageToDart = async () => null;

    const mod = require(jsPath);
    if (!mod || typeof mod.start !== 'function') {
      throw new Error('Invalid CatPawOpen bundle: missing start() export');
    }
    let startError = null;
    try {
      const maybePromise = mod.start(buildCatpawStartConfig(normCookies));
      if (maybePromise && typeof maybePromise.catch === 'function') {
        maybePromise.catch((e) => {
          startError = e;
        });
      }
    } catch (e) {
      startError = e;
    }

    let ready = false;
    for (let i = 0; i < 40; i++) {
      if (startError) {
        throw startError;
      }
      try {
        const probe = await localHttpJson(`http://127.0.0.1:${port}/config`, 'GET', null, 2000);
        if (probe.status >= 200 && probe.status < 300) {
          ready = true;
          break;
        }
      } catch (_) {}
      await new Promise((r) => setTimeout(r, 250));
    }
    if (!ready) {
      throw new Error(`CatPawOpen server did not respond on 127.0.0.1:${port}/config`);
    }

    if (hasAnyCookie) {
      await pushCatpawHttpCredentials(port, normCookies);
    }
    activeBundle = { jsUrl, jsPath, port, mod, initedSites: new Set(), cookieSig };
    return activeBundle;
  });
}

async function invokeCatpawSpider(payload) {
  const p = payload.params && typeof payload.params === 'object' ? payload.params : {};
  const bundleUrl = payload.base_url || payload.jar_url || p.bundle_url || payload.bundle_url || '';
  if (!bundleUrl) {
    throw new Error('Missing CatPaw bundle base_url');
  }
  const entry = await ensureCatpawServer(bundleUrl, payload.drive_cookies);
  let apiPath = String(payload.api || '').trim();
  if (!apiPath.startsWith('/')) apiPath = '/' + apiPath;
  apiPath = apiPath.replace(/\/+$/, '');
  const baseEndpoint = `http://127.0.0.1:${entry.port}${apiPath}`;

  if (!entry.initedSites.has(apiPath)) {
    try {
      await localHttpJson(`${baseEndpoint}/init`, 'POST', { ext: payload.ext || '' }, 15000);
    } catch (_) {}
    entry.initedSites.add(apiPath);
  }

  const action = String(payload.action || '').trim();
  let endpoint = action;
  let body = {};
  if (action === 'init') {
    endpoint = 'init';
    body = { ext: payload.ext || '' };
  } else if (action === 'home' || action === 'homeContent') {
    endpoint = 'home';
    body = { filter: true };
  } else if (action === 'category' || action === 'categoryContent') {
    endpoint = 'category';
    body = {
      id: String(p.tid || p.t || payload.tid || ''),
      page: String(p.pg || payload.page || '1'),
      filter: true,
      filters: p.extend && typeof p.extend === 'object' ? p.extend : {},
    };
  } else if (action === 'detail' || action === 'detailContent') {
    endpoint = 'detail';
    const rawId = p.ids ?? p.vod_id ?? p.id ?? payload.ids ?? payload.vod_id ?? '';
    const firstId = Array.isArray(rawId) ? String(rawId[0] || '') : String(rawId);
    body = { id: firstId };
  } else if (action === 'search' || action === 'searchContent') {
    endpoint = 'search';
    const wd = String(p.wd || p.keyword || p.key || payload.keyword || '');
    const page = String(p.pg || p.page || payload.page || '1');
    body = {
      wd,
      key: wd,
      keyword: wd,
      quick: Boolean(p.quick ?? payload.quick),
      page,
      pg: page,
    };
  } else if (action === 'play' || action === 'playerContent') {
    endpoint = 'play';
    body = {
      flag: String(p.flag || p.route_name || payload.flag || ''),
      id: String(p.id || p.url || payload.play_id || payload.id || ''),
      flags: Array.isArray(p.vipFlags) ? p.vipFlags : (Array.isArray(payload.flags) ? payload.flags : []),
    };
  } else {
    endpoint = action;
    body = p;
  }

  const res = await localHttpJson(`${baseEndpoint}/${endpoint}`, 'POST', body, 35000);
  if (res.status < 200 || res.status >= 300) {
    throw new Error(`CatPaw ${apiPath}/${endpoint} HTTP ${res.status}: ${res.text.slice(0, 200)}`);
  }
  let parsed;
  try {
    parsed = JSON.parse(res.text);
  } catch (_) {
    parsed = res.text;
  }
  if (typeof parsed === 'string') {
    const trimmed = parsed.trim();
    if (trimmed.startsWith('{') || trimmed.startsWith('[')) {
      try {
        parsed = JSON.parse(trimmed);
        } catch (_) {}
    }
  }
  if ((action === 'home' || action === 'homeContent') && parsed && typeof parsed === 'object' && (!Array.isArray(parsed.list) || parsed.list.length === 0)) {
    try {
      const hvRes = await localHttpJson(`${baseEndpoint}/homeVod`, 'POST', {}, 8000);
      if (hvRes.status >= 200 && hvRes.status < 300) {
        const hv = JSON.parse(hvRes.text);
        if (hv && typeof hv === 'object' && Array.isArray(hv.list) && hv.list.length > 0) {
          parsed.list = hv.list;
        }
      }
    } catch (_) {}
    if ((!Array.isArray(parsed.list) || parsed.list.length === 0) && Array.isArray(parsed.class) && parsed.class.length > 0) {
      for (const cls of parsed.class.slice(0, 2)) {
        const tid = cls && cls.type_id;
        if (tid === undefined || tid === null || String(tid).trim() === '') continue;
        const initFilters = {};
        const fDefs = parsed.filters && parsed.filters[String(tid)];
        if (Array.isArray(fDefs)) {
          for (const f of fDefs) {
            if (f && f.key && f.init !== undefined && f.init !== '') {
              initFilters[f.key] = String(f.init);
            }
          }
        }
        try {
          const catRes = await localHttpJson(`${baseEndpoint}/category`, 'POST', { id: String(tid), page: '1', filter: true, filters: initFilters }, 8000);
          if (catRes.status >= 200 && catRes.status < 300) {
            const cat = JSON.parse(catRes.text);
            if (cat && typeof cat === 'object' && Array.isArray(cat.list) && cat.list.length > 0) {
              parsed.list = cat.list;
              break;
            }
          }
        } catch (_) {}
      }
    }
  }
  if ((action === 'detail' || action === 'detailContent') && parsed && typeof parsed === 'object') {
    const d0 = Array.isArray(parsed.list) ? parsed.list[0] : null;
    if ((!d0 || !d0.vod_play_url) && body && typeof body.id === 'string' && body.id) {
      try {
        const retryRes = await localHttpJson(`${baseEndpoint}/detail`, 'POST', { id: [body.id] }, 12000);
        if (retryRes.status >= 200 && retryRes.status < 300) {
          const retryJson = JSON.parse(retryRes.text);
          const r0 = retryJson && Array.isArray(retryJson.list) ? retryJson.list[0] : null;
          if (r0 && (r0.vod_play_url || !d0)) {
            parsed = retryJson;
          }
        }
      } catch (_) {}
    }
  }
  if (action === 'play' || action === 'playerContent') {
    normalizeCatpawPlayOutput(parsed, entry.port);
  }
  return parsed;
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    req.on('data', (c) => chunks.push(c));
    req.on('end', () => {
      const text = Buffer.concat(chunks).toString('utf8').trim();
      if (!text) return resolve({});
      try {
        resolve(JSON.parse(text));
      } catch (e) {
        reject(new Error(`Invalid JSON body: ${e.message}`));
      }
    });
    req.on('error', reject);
  });
}

function sendJson(res, status, obj) {
  const text = JSON.stringify(obj);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(text),
  });
  res.end(text);
}

const server = http.createServer(async (req, res) => {
  try {
    const reqUrl = new URL(req.url || '/', `http://127.0.0.1:${BRIDGE_PORT}`);
    if (req.method === 'GET' && reqUrl.pathname === '/health') {
      return sendJson(res, 200, { ok: true, runtime: 'catpaw-android' });
    }
    if (req.method === 'POST' && reqUrl.pathname === '/catpaw/import') {
      const body = await readJsonBody(req);
      const url = String(body.url || '').trim();
      if (!url) return sendJson(res, 400, { ok: false, error: 'missing url' });
      const entry = await ensureCatpawServer(url);
      const cfgResp = await localHttpJson(`http://127.0.0.1:${entry.port}/config`, 'GET', null, 15000);
      if (cfgResp.status < 200 || cfgResp.status >= 300) {
        return sendJson(res, 502, { ok: false, error: `CatPaw /config HTTP ${cfgResp.status}` });
      }
      const config = JSON.parse(cfgResp.text);
      return sendJson(res, 200, {
        ok: true,
        config,
        bundle_url: entry.jsUrl,
        port: entry.port,
      });
    }
    if (req.method === 'POST' && reqUrl.pathname === '/spider/invoke') {
      const payload = await readJsonBody(req);
      const data = await invokeCatpawSpider(payload);
      return sendJson(res, 200, data);
    }
    return sendJson(res, 404, { error: 'not found' });
  } catch (err) {
    return sendJson(res, 500, { error: err && err.message ? err.message : String(err) });
  }
});

server.listen(BRIDGE_PORT, '127.0.0.1', () => {
  console.log(`[catpaw-android-bridge] listening on http://127.0.0.1:${BRIDGE_PORT}`);
});
