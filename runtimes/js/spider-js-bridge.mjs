import http from 'node:http';
import net from 'node:net';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import vm from 'node:vm';
import { spawn } from 'node:child_process';
import { createRequire } from 'node:module';
import { pathToFileURL } from 'node:url';

const require = createRequire(import.meta.url);

// CatVodOpen global host polyfills
const localStore = new Map();
globalThis.local = {
  get(k, v = '') {
    return localStore.has(k) ? localStore.get(k) : v;
  },
  set(k, v) {
    localStore.set(k, v);
  },
  delete(k) {
    localStore.delete(k);
  },
};

globalThis.md5X = (s) =>
  crypto.createHash('md5').update(String(s ?? '')).digest('hex');

globalThis.base64Encode = (s) =>
  Buffer.from(String(s ?? ''), 'utf8').toString('base64');

globalThis.base64Decode = (s) =>
  Buffer.from(String(s ?? ''), 'base64').toString('utf8');

function safeUrl(raw) {
  const s = String(raw || '').trim();
  if (!s) return s;
  if (/[^\x00-\x7f]/.test(s)) {
    try {
      return encodeURI(s).replace(/%25([0-9A-Fa-f]{2})/g, '%$1');
    } catch (_) {
      return s;
    }
  }
  return s;
}

globalThis.req = async (url, opt = {}) => {
  const targetUrl = safeUrl(url);
  const headers = { 'User-Agent': 'okhttp/3.15', ...(opt.headers || {}) };
  const method = String(opt.method || 'GET').toUpperCase();
  const fetchOpt = { method, headers };
  const rawBody = opt.body !== undefined ? opt.body : opt.data;
  if (rawBody !== undefined && method !== 'GET' && method !== 'HEAD') {
    if (
      typeof rawBody === 'object' &&
      rawBody !== null &&
      !(rawBody instanceof Uint8Array) &&
      !Buffer.isBuffer(rawBody)
    ) {
      const ct =
        Object.entries(headers).find(([k]) => k.toLowerCase() === 'content-type')?.[1] || '';
      fetchOpt.body = ct.includes('application/x-www-form-urlencoded')
        ? new URLSearchParams(rawBody).toString()
        : JSON.stringify(rawBody);
    } else {
      fetchOpt.body = rawBody;
    }
  }
  if (opt.timeout) {
    fetchOpt.signal = AbortSignal.timeout(Number(opt.timeout));
  }
  const resp = await fetch(targetUrl, fetchOpt);
  return {
    code: resp.status,
    headers: Object.fromEntries(resp.headers),
    content: await resp.text(),
  };
};

const args = process.argv.slice(2);
let port = 19802;
for (let i = 0; i < args.length; i++) {
  if (args[i] === '--port' && args[i + 1]) port = Number(args[++i]) || 19802;
  else if (args[i].startsWith('--port=')) port = Number(args[i].split('=')[1]) || 19802;
}

const cache = new Map();
const ACTION_ALIASES = {
  init: ['init'],
  home: ['home', 'homeContent'],
  homeContent: ['homeContent', 'home'],
  homeVod: ['homeVod', 'homeVideoContent'],
  homeVideoContent: ['homeVideoContent', 'homeVod'],
  category: ['category', 'categoryContent'],
  categoryContent: ['categoryContent', 'category'],
  detail: ['detail', 'detailContent'],
  detailContent: ['detailContent', 'detail'],
  search: ['search', 'searchContent'],
  searchContent: ['searchContent', 'search'],
  play: ['play', 'playerContent'],
  playerContent: ['playerContent', 'play'],
};

function hasExportValue(v) {
  if (v === null || v === undefined) return false;
  if (typeof v === 'function') return true;
  if (typeof v === 'object') return Object.keys(v).length > 0;
  return true;
}

async function resolveSpiderPath(api) {
  if (/^https?:\/\//i.test(api)) {
    const hash = crypto.createHash('sha1').update(api).digest('hex');
    const dir = path.join(os.tmpdir(), 'solisreel-js-cache');
    await fs.mkdir(dir, { recursive: true });
    const target = path.join(dir, `${hash}.mjs`);
    const resp = await fetch(safeUrl(api), {
      headers: { 'User-Agent': 'okhttp/3.15' },
      signal: AbortSignal.timeout(20000),
    });
    if (!resp.ok) throw new Error(`Download spider failed: ${resp.status}`);
    const code = await resp.text();
    await fs.writeFile(target, code, 'utf8');
    return { localPath: target, code };
  }
  const localPath = path.resolve(api);
  const code = await fs.readFile(localPath, 'utf8');
  return { localPath, code };
}// DrPyRuleAdapter
function createDrPyAdapter(rule) {
  const host = String(rule?.host || '').replace(/\/+$/, '');
const headers = rule?.headers && typeof rule.headers === 'object' ? rule.headers : {};
const resolveUrl = (u) => {
  const s = String(u || '').trim();
  if (!s) return host;
  if (/^https?:\/\//i.test(s)) return s;
  if (s.startsWith('//')) return `https:${s}`;
  if (!host) return s;
  return s.startsWith('/') ? `${host}${s}` : `${host}/${s}`;
};
const stripTags = (s) => String(s || '').replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim();
const parseList = (content) => {
  if (!content) return [];
  try {
    const j = JSON.parse(content);
    if (Array.isArray(j?.list)) return j.list;
    if (Array.isArray(j?.data?.list)) return j.data.list;
    if (Array.isArray(j?.data)) return j.data;
    if (Array.isArray(j)) return j;
  } catch {}
  const items = [];
  const seen = new Set();
  const re = /<a\b[^>]*href=["']([^"'#][^"']*)["'][^>]*>([\s\S]*?)<\/a>/gi;
  let m;
  while ((m = re.exec(content)) !== null && items.length < 60) {
    const href = m[1].trim();
    if (!href || /^javascript:/i.test(href)) continue;
    const titleMatch = m[0].match(/title=["']([^"']+)["']/i);
    const name = stripTags(titleMatch ? titleMatch[1] : m[2]);
    if (!name || name.length < 2) continue;
    const picMatch = m[0].match(/(?:data-original|data-src|src)=["']([^"']+)["']/i);
    const vodId = resolveUrl(href);
    if (seen.has(vodId)) continue;
    seen.add(vodId);
    items.push({
      vod_id: vodId,
      vod_name: name,
      vod_pic: picMatch ? resolveUrl(picMatch[1]) : '',
      vod_remarks: '',
    });
  }
  return items;
};
const fetchText = async (targetUrl) => {
  if (!targetUrl) return '';
  const res = await globalThis.req(targetUrl, { headers });
  return res?.content || '';
};
return {
  async homeContent() {
    const names = String(rule?.class_name || '').split('&').map((s) => s.trim()).filter(Boolean);
    const urls = String(rule?.class_url || '').split('&').map((s) => s.trim()).filter(Boolean);
    const classes = names.map((type_name, i) => ({
      type_id: urls[i] ?? type_name,
      type_name,
    }));
    let list = [];
    const homeTarget = rule?.homeUrl || rule?.host;
    if (homeTarget) {
      try {
        const content = await fetchText(resolveUrl(homeTarget));
        list = parseList(content);
      } catch {}
    }
    return { class: classes, list };
  },
  async categoryContent(tid, pg = '1') {
    const tpl = String(rule?.url || '');
    const filled = tpl.replace(/fyclass/g, String(tid || '')).replace(/fypage/g, String(pg || '1'));
    let list = [];
    if (filled || host) {
      try {
        const content = await fetchText(resolveUrl(filled));
        list = parseList(content);
      } catch {}
    }
    return { list, page: Number(pg) || 1 };
  },
  async searchContent(wdOrParams) {
    const wd = typeof wdOrParams === 'string'
      ? wdOrParams
      : String(wdOrParams?.wd ?? wdOrParams?.key ?? wdOrParams?.keyword ?? '');
    const tpl = String(rule?.searchUrl || '');
    if (!tpl) return { list: [] };
    const filled = tpl.replace(/\*\*/g, encodeURIComponent(wd)).replace(/fypage/g, '1');
    let list = [];
    try {
      const content = await fetchText(resolveUrl(filled));
      list = parseList(content);
    } catch {}
    return { list };
  },
  async detailContent(idsOrParams) {
    const rawIds = Array.isArray(idsOrParams)
      ? idsOrParams
      : typeof idsOrParams === 'string'
        ? [idsOrParams]
        : Array.isArray(idsOrParams?.ids)
          ? idsOrParams.ids
          : [idsOrParams?.id ?? idsOrParams?.vod_id ?? ''].filter(Boolean);
    const vodId = String(rawIds[0] || '');
    if (!vodId) return { list: [] };
    const targetUrl = resolveUrl(vodId);
    try {
      const content = await fetchText(targetUrl);
      try {
        const j = JSON.parse(content);
        if (Array.isArray(j?.list) && j.list.length > 0) return { list: j.list };
      } catch {}
      const h1Match = content.match(/<h1[^>]*>([\s\S]*?)<\/h1>/i);
      const titleMatch = content.match(/<title[^>]*>([\s\S]*?)<\/title>/i);
      const vod_name = stripTags(h1Match?.[1] || titleMatch?.[1] || vodId);
      const eps = [];
      const seenUrls = new Set();
      const mediaRe = /(https?:\/\/[^\s"'<>]+\.(?:m3u8|mp4|flv)(?:\?[^\s"'<>]*)?)/gi;
      let mm;
      while ((mm = mediaRe.exec(content)) !== null && eps.length < 50) {
        if (!seenUrls.has(mm[1])) {
          seenUrls.add(mm[1]);
          eps.push(`线路${eps.length + 1}$${mm[1]}`);
        }
      }
      if (eps.length === 0) {
        const linkRe = /<a\b[^>]*href=["']([^"'#]+)["'][^>]*>([\s\S]*?)<\/a>/gi;
        let lm;
        while ((lm = linkRe.exec(content)) !== null && eps.length < 80) {
          const href = lm[1].trim();
          if (!/(?:play|vodplay|watch|player|m3u8|mp4)/i.test(href)) continue;
          const full = resolveUrl(href);
          if (seenUrls.has(full)) continue;
          seenUrls.add(full);
          const label = stripTags(lm[2]) || `第${eps.length + 1}集`;
          eps.push(`${label}$${full}`);
        }
      }
      const vod_play_url = eps.length > 0 ? eps.join('#') : `正片$${targetUrl}`;
      return {
        list: [{
          vod_id: vodId,
          vod_name,
          vod_play_from: rule?.title || '默认线路',
          vod_play_url,
        }],
      };
    } catch {
      return { list: [] };
    }
  },
  async playerContent(flagOrParams, id) {
    let playUrl = id;
    if (flagOrParams && typeof flagOrParams === 'object') {
      playUrl = flagOrParams.id ?? flagOrParams.url ?? '';
    }
    playUrl = String(playUrl || '');
    const isDirectMedia = /\.(m3u8|mp4|flv|mkv|avi|ts|mp3|aac|webm)(\?.*)?$/i.test(playUrl);
    if (rule?.play_parse || !isDirectMedia) {
      return { parse: 1, url: playUrl, header: headers };
    }
    return { parse: 0, url: playUrl };
  },
};
}

function maybeAdaptSpider(instance) {
  if (
    instance &&
    typeof instance.homeContent !== 'function' &&
    typeof instance.home !== 'function' &&
    instance.host
  ) {
    return createDrPyAdapter(instance);
  }
  return instance;
}


async function loadSpiderModule(api) {
  const { localPath, code } = await resolveSpiderPath(api);
  try {
    const mod = await import(`${pathToFileURL(localPath).href}?t=${Date.now()}`);
    if (typeof mod.__jsEvalReturn === 'function') {
      const evaluated = await mod.__jsEvalReturn();
      return maybeAdaptSpider(typeof evaluated === 'function' ? new evaluated() : evaluated);
    }
    const raw = mod.default || mod;
    const instance = typeof raw === 'function' ? new raw() : raw;
if (
  instance &&
  (typeof instance.homeContent === 'function' ||
    typeof instance.home === 'function' ||
    instance.host ||
    Object.keys(instance).length > 0)
) {
  return maybeAdaptSpider(instance);
}
throw new Error('Fallback to VM sandbox');
  } catch {
    const moduleObj = { exports: {} };
    const sandbox = {
      module: moduleObj,
      exports: moduleObj.exports,
      require,
      console,
      Buffer,
      URL,
      URLSearchParams,
      setTimeout,
      clearTimeout,
      fetch: globalThis.fetch,
      req: globalThis.req,
      local: globalThis.local,
      md5X: globalThis.md5X,
      base64Encode: globalThis.base64Encode,
      base64Decode: globalThis.base64Decode,
      globalThis,
      global: globalThis,
    };
    vm.runInNewContext(code, sandbox, { filename: localPath });
    let raw = null;
    if (hasExportValue(sandbox.module?.exports)) {
      raw = sandbox.module.exports;
    } else if (hasExportValue(sandbox.exports)) {
      raw = sandbox.exports;
    } else if (typeof sandbox.__jsEvalReturn === 'function') {
      raw = await sandbox.__jsEvalReturn();
    } else if (sandbox.rule !== undefined) {
      raw = sandbox.rule;
    }
    return maybeAdaptSpider(typeof raw === 'function' ? new raw() : raw);
  }
}

async function loadSpider(siteId, api, ext) {
  const key = `${siteId || ''}::${api}`;
  let entry = cache.get(key);
  if (!entry) {
    const spider = await loadSpiderModule(api);
    entry = { spider, initialized: false };
    cache.set(key, entry);
  }
  if (!entry.initialized && typeof entry.spider?.init === 'function' && ext !== undefined) {
    await entry.spider.init(ext);
    entry.initialized = true;
  }
  return entry;
}

function normalize(val) {
  if (typeof val === 'string') {
    try {
      return JSON.parse(val);
    } catch {
      return val;
    }
  }
  return val;
}

function readJson(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    req.on('data', (c) => chunks.push(c));
    req.on('end', () => {
      try {
        resolve(JSON.parse(Buffer.concat(chunks).toString('utf8') || '{}'));
      } catch (e) {
        reject(e);
      }
    });
    req.on('error', reject);
  });
}

function sendJson(res, status, data) {
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8' });
  res.end(JSON.stringify(data));
}

const catpawServers = new Map();
const catpawStartLocks = new Map();

function withCatpawKeyLock(key, fn) {
  const prev = catpawStartLocks.get(key) || Promise.resolve();
  const next = prev.then(fn, fn);
  catpawStartLocks.set(key, next.catch(() => {}));
  return next;
}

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
    } catch {}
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
    aliyun: pick('aliyun', 'ali', 'ali_token', 'alitoken', 'aliyundrive', 'ali_refresh_token'),
    pan115: pick('pan115', '115', 'y115', '115_cookie'),
    baidu: pick('baidu', 'baidu_cookie'),
    pan123: pick('pan123', '123', '123pan'),
    pan189: pick('pan189', '189', 'tianyi', 'cloud189'),
    guangya: pick('guangya', 'guangya_cookie'),
    xunlei: pick('xunlei', 'xunlei_cookie', 'thunder', 'xunlei_token'),
    bilibili: pick('bilibili', 'bili', 'bili_cookie', 'bili_token', 'bilibili_token'),
    pan139: pick('pan139', '139', 'yidong', 'yd', 'cloud139', 'yd_cookie'),
    pikpak: pick('pikpak', 'pikpak_cookie', 'pikpak_token'),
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
    ali: { token: norm.aliyun , refresh_token: norm.aliyun},
    y115: { cookie: norm.pan115 },
    pan115: { cookie: norm.pan115 },
    baidu: { cookie: norm.baidu, baidu_cookie: norm.baidu },
    pan123: { pan_auth: norm.pan123, auth: norm.pan123 },
    pan189: { cookie: norm.pan189 },
    tianyi: { cookie: norm.pan189 },
    guangya: { cookie: norm.guangya },
    xunlei: { cookie: norm.xunlei },
    bilibili: { cookie: norm.bilibili , token: norm.bilibili},
    pan139: { cookie: norm.pan139 },
    yidong: { cookie: norm.pan139 },
    pikpak: { cookie: norm.pikpak, token: norm.pikpak },
  };
}

async function syncCatpawDbCookies(bundleDir, norm) {
  const ensureObj = (parent, key) => {
    if (!parent[key] || typeof parent[key] !== 'object') parent[key] = {};
    return parent[key];
  };
  for (const fname of ['default.db.json', 'test0.db.json']) {
    const dbPath = path.join(bundleDir, fname);
    let db = {};
    try {
      const raw = await fs.readFile(dbPath, 'utf8');
      const parsed = JSON.parse(raw);
      if (parsed && typeof parsed === 'object') db = parsed;
    } catch {}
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
      ensureObj(db, 'ali').refresh_token = norm.aliyun;
      ensureObj(pan, 'ali').refresh_token = norm.aliyun;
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
    if (norm.bilibili) { const biliObj = ensureObj(db, 'bilibili'); biliObj.cookie = norm.bilibili; biliObj.token = norm.bilibili; const biliShort = ensureObj(db, 'bili'); biliShort.cookie = norm.bilibili; biliShort.token = norm.bilibili; const panBili = ensureObj(pan, 'bilibili'); panBili.cookie = norm.bilibili; panBili.token = norm.bilibili; }
        if (norm.pan139) { ensureObj(db, 'pan139').cookie = norm.pan139; ensureObj(db, 'yidong').cookie = norm.pan139; ensureObj(pan, 'pan139').cookie = norm.pan139; }
       if (norm.pikpak) { const pikpakObj = ensureObj(db, 'pikpak'); pikpakObj.cookie = norm.pikpak; pikpakObj.token = norm.pikpak; const panPikpak = ensureObj(pan, 'pikpak'); panPikpak.cookie = norm.pikpak; panPikpak.token = norm.pikpak; }
    try {
      await fs.writeFile(dbPath, JSON.stringify(db, null, 2), 'utf8');
    } catch {}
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
        const r = await fetch(`http://127.0.0.1:${port}/website/api/credential/${provider}/${field}`, {
          method: 'PUT',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ value }),
          signal: AbortSignal.timeout(3000),
        });
        if (r.ok) anyOk = true;
      } catch {}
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

function stripMd5Suffix(rawUrl) {
  const s = String(rawUrl || '').trim();
  const qIdx = s.search(/[?#]/);
  const base = qIdx >= 0 ? s.slice(0, qIdx) : s;
  const rest = qIdx >= 0 ? s.slice(qIdx) : '';
  if (/\.js\.md5$/i.test(base)) {
    return base.slice(0, -4) + rest;
  }
  return s;
}

async function fetchWithBasicAuth(rawUrl, timeoutMs = 60000) {
  const u = new URL(safeUrl(rawUrl));
  const headers = { 'User-Agent': 'okhttp/4.12.0' };
  if (u.username || u.password) {
    const user = decodeURIComponent(u.username || '');
    const pass = decodeURIComponent(u.password || '');
    headers.Authorization = 'Basic ' + Buffer.from(`${user}:${pass}`, 'utf8').toString('base64');
    u.username = '';
    u.password = '';
  }
  return fetch(u.toString(), { headers, signal: AbortSignal.timeout(timeoutMs) });
}

function allocateFreePort() {
  return new Promise((resolve, reject) => {
    const srv = net.createServer();
    srv.unref();
    srv.on('error', reject);
    srv.listen(0, '127.0.0.1', () => {
      const addr = srv.address();
      const freePort = typeof addr === 'object' && addr ? addr.port : 0;
      srv.close(() => resolve(freePort));
    });
  });
}

async function ensureCatpawBundleFile(bundleUrl) {
  const hash = crypto.createHash('sha1').update(bundleUrl).digest('hex');
  const bundleDir = path.join(os.tmpdir(), 'solisreel-catpaw-cache', hash);
  await fs.mkdir(bundleDir, { recursive: true });
  const jsPath = path.join(bundleDir, 'index.js');
  const md5Path = path.join(bundleDir, 'index.js.md5');
  const isMd5Url = /\.js\.md5(?:[?#]|$)/i.test(bundleUrl);
  const jsUrl = stripMd5Suffix(bundleUrl);

  let remoteMd5 = '';
  if (isMd5Url) {
    try {
      const r = await fetchWithBasicAuth(bundleUrl, 15000);
      if (r.ok) remoteMd5 = (await r.text()).trim();
    } catch {}
  }

  let hasLocalJs = false;
  try {
    const st = await fs.stat(jsPath);
    hasLocalJs = st.size > 1024;
  } catch {}

  let localMd5 = '';
  if (hasLocalJs) {
    try {
      localMd5 = (await fs.readFile(md5Path, 'utf8')).trim();
    } catch {}
  }

  if (!hasLocalJs || (remoteMd5 && remoteMd5 !== localMd5)) {
    const resp = await fetchWithBasicAuth(jsUrl, 90000);
    if (!resp.ok) {
      throw new Error(`下载 CatPawOpen 源失败: HTTP ${resp.status}`);
    }
    const buf = Buffer.from(await resp.arrayBuffer());
    if (buf.length < 1024) {
      throw new Error('下载的 CatPawOpen index.js 内容异常过小');
    }
    await fs.writeFile(jsPath, buf);
    if (remoteMd5) {
      await fs.writeFile(md5Path, remoteMd5, 'utf8');
    }
  }
  return { bundleDir, jsPath };
}

async function ensureCatpawServer(bundleUrl, driveCookies = null) {
  const rawKey = String(bundleUrl || '').trim();
  if (!rawKey) throw new Error('Missing CatPawOpen bundle URL');
  const key = stripMd5Suffix(rawKey);
  const normCookies = normalizeDriveCookies(driveCookies);
  const hasAnyCookie = Object.values(normCookies).some(Boolean);
  const cookieSig = JSON.stringify(normCookies);

  return withCatpawKeyLock(key, async () => {
    const existing = catpawServers.get(key);
    if (existing && existing.proc && !existing.proc.killed && existing.proc.exitCode === null) {
      await existing.readyPromise;
      if (!hasAnyCookie || existing.cookieSig === cookieSig) {
        return existing;
      }
      const liveSynced = await pushCatpawHttpCredentials(existing.port, normCookies);
      if (liveSynced) {
        existing.cookieSig = cookieSig;
        return existing;
      }
      try { existing.proc.kill(); } catch {}
      catpawServers.delete(key);
    }

    const { bundleDir, jsPath } = await ensureCatpawBundleFile(rawKey);
    if (hasAnyCookie) {
      await syncCatpawDbCookies(bundleDir, normCookies);
    }
    const freePort = await allocateFreePort();
    const startCfg = buildCatpawStartConfig(normCookies);
    const runnerPath = path.join(bundleDir, 'solis_catpaw_runner.cjs');
    const runnerCode = [
      "const http = require('node:http');",
      'globalThis.catServerFactory = (handler) => http.createServer(handler);',
      'globalThis.catDartServerPort = () => 0;',
      'globalThis.messageToDart = async () => null;',
      "process.on('uncaughtException', (e) => { if (e && e.code === 'ERR_HTTP_HEADERS_SENT') return; console.error(e); });",
      `const mod = require(${JSON.stringify(jsPath)});`,
      `Promise.resolve(mod.start(${JSON.stringify(startCfg)})).catch((e) => { console.error(e); process.exit(1); });`,
    ].join('\n');
    await fs.writeFile(runnerPath, runnerCode, 'utf8');

    const childEnv = { ...process.env };
    for (const pk of ['HTTP_PROXY', 'HTTPS_PROXY', 'http_proxy', 'https_proxy', 'ALL_PROXY', 'all_proxy']) {
      delete childEnv[pk];
    }
    childEnv.DEV_HTTP_PORT = String(freePort);
    childEnv.NODE_PATH = bundleDir;
    childEnv.NODE_TLS_REJECT_UNAUTHORIZED = '0';
    childEnv.NO_PROXY = '127.0.0.1,localhost,::1';
    childEnv.no_proxy = '127.0.0.1,localhost,::1';
    const proc = spawn(process.execPath, [runnerPath], {
      cwd: bundleDir,
      env: childEnv,
      stdio: ['ignore', 'ignore', 'pipe'],
      windowsHide: true,
    });
    let stderrTail = '';
    proc.stderr?.on('data', (chunk) => {
      stderrTail = (stderrTail + chunk.toString('utf8')).slice(-1500);
    });
    proc.on('exit', () => {
      if (catpawServers.get(key)?.proc === proc) {
        catpawServers.delete(key);
      }
    });

    const readyPromise = (async () => {
      const deadline = Date.now() + 25000;
      while (Date.now() < deadline) {
        if (proc.exitCode !== null) {
          throw new Error(`CatPawOpen 服务启动退出 (code=${proc.exitCode}): ${stderrTail}`);
        }
        try {
          const r = await fetch(`http://127.0.0.1:${freePort}/config`, {
            signal: AbortSignal.timeout(1500),
          });
          if (r.ok) return true;
        } catch {}
        await new Promise((r) => setTimeout(r, 250));
      }
      throw new Error(`CatPawOpen 本地服务启动超时: ${stderrTail}`);
    })();

    const entry = { port: freePort, proc, initialized: new Set(), readyPromise, cookieSig };
    catpawServers.set(key, entry);
    try {
      await readyPromise;
      if (hasAnyCookie) {
        await pushCatpawHttpCredentials(freePort, normCookies);
      }
      return entry;
    } catch (err) {
      try { proc.kill(); } catch {}
      catpawServers.delete(key);
      throw err;
    }
  });
}

process.on('exit', () => {
  for (const entry of catpawServers.values()) {
    try { entry.proc?.kill(); } catch {}
  }
});

async function invokeCatpawSpider(srv, apiPath, action, ext, params) {
  const base = `http://127.0.0.1:${srv.port}${apiPath.startsWith('/') ? apiPath : '/' + apiPath}`;
  if (!srv.initialized.has(apiPath)) {
    try {
      await fetch(`${base}/init`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(ext ? { ext } : {}),
        signal: AbortSignal.timeout(10000),
      });
    } catch {}
    srv.initialized.add(apiPath);
  }
  const p = params || {};
  const postJson = async (sub, body, timeoutMs = 25000) => {
    const r = await fetch(`${base}/${sub}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(timeoutMs),
    });
    const txt = await r.text();
    if (!r.ok) throw new Error(`CatPawOpen ${sub} HTTP ${r.status}: ${txt.slice(0, 240)}`);
    return normalize(txt);
  };

  if (action === 'home' || action === 'homeContent') {
    let result = await postJson('home', { filter: true });
    if (result && typeof result === 'object' && (!Array.isArray(result.list) || result.list.length === 0)) {
      try {
        const vodRes = await postJson('homeVod', {}, 8000);
        if (vodRes && typeof vodRes === 'object' && Array.isArray(vodRes.list) && vodRes.list.length > 0) {
          result = { ...result, list: vodRes.list };
        }
      } catch {}
      if ((!Array.isArray(result.list) || result.list.length === 0) && Array.isArray(result.class) && result.class.length > 0) {
        for (const cls of result.class.slice(0, 2)) {
          const tid = cls?.type_id;
          if (tid === undefined || tid === null || String(tid).trim() === '') continue;
          const initFilters = {};
          const fDefs = result.filters?.[String(tid)];
          if (Array.isArray(fDefs)) {
            for (const f of fDefs) {
              if (f?.key && f.init !== undefined && f.init !== '') {
                initFilters[f.key] = String(f.init);
              }
            }
          }
          try {
            const catRes = await postJson('category', { id: String(tid), page: '1', filter: true, filters: initFilters }, 8000);
            if (catRes && typeof catRes === 'object' && Array.isArray(catRes.list) && catRes.list.length > 0) {
              result = { ...result, list: catRes.list };
              break;
            }
          } catch {}
        }
      }
    }
    return result;
  }
  if (action === 'category' || action === 'categoryContent') {
    return postJson('category', {
      id: String(p.tid || p.t || ''),
      page: String(p.pg || '1'),
      filter: true,
      filters: p.extend || {},
    });
  }
  if (action === 'detail' || action === 'detailContent') {
    const rawIds = p.ids ?? p.vod_id ?? p.id ?? '';
    const firstId = Array.isArray(rawIds) ? String(rawIds[0] || '') : String(rawIds);
    let det = await postJson('detail', { id: firstId });
    const d0 = det && typeof det === 'object' && Array.isArray(det.list) ? det.list[0] : null;
    if (!d0 || !d0.vod_play_url) {
      try {
        const detArr = await postJson('detail', { id: [firstId] }, 12000);
        const a0 = detArr && typeof detArr === 'object' && Array.isArray(detArr.list) ? detArr.list[0] : null;
        if (a0 && (a0.vod_play_url || !d0)) {
          det = detArr;
        }
      } catch {}
    }
    return det;
  }
  if (action === 'play' || action === 'playerContent') {
    const out = await postJson('play', {
      flag: String(p.flag || p.route_name || ''),
      id: String(p.id || p.url || ''),
      flags: Array.isArray(p.vipFlags) ? p.vipFlags : [],
    });
    return normalizeCatpawPlayOutput(out, srv.port);
  }
  if (action === 'search' || action === 'searchContent') {
    const wd = String(p.wd || p.keyword || p.key || '');
    const page = String(p.pg || p.page || '1');
    return postJson('search', {
      wd,
      key: wd,
      keyword: wd,
      quick: Boolean(p.quick),
      page,
      pg: page,
    });
  }
  return postJson(action, p);
}

const server = http.createServer(async (req, res) => {
  const url = (req.url || '').split('?')[0];
  if (req.method === 'GET' && url === '/health') {
    return sendJson(res, 200, { ok: true, kind: 'js', catpaw: true, version: process.version });
  }
  if (req.method === 'POST' && url === '/catpaw/import') {
    try {
      const { url: bundleUrl } = await readJson(req);
      const srv = await ensureCatpawServer(bundleUrl);
      const r = await fetch(`http://127.0.0.1:${srv.port}/config`, {
        signal: AbortSignal.timeout(10000),
      });
      if (!r.ok) throw new Error(`CatPawOpen /config returned HTTP ${r.status}`);
      const config = await r.json();
      return sendJson(res, 200, { ok: true, port: srv.port, bundle_url: bundleUrl, config });
    } catch (err) {
      return sendJson(res, 500, { ok: false, error: String(err) });
    }
  }
  if (req.method === 'POST' && url === '/spider/invoke') {
    try {
      const { action, site_id, source_type, api, ext, base_url, jar_url, params, drive_cookies } = await readJson(req);
      if (source_type === 'spider_catpaw' || (typeof api === 'string' && api.startsWith('/spider/'))) {
        const bundleUrl = base_url || jar_url || params?.bundle_url || '';
        const srv = await ensureCatpawServer(bundleUrl, drive_cookies);
        const out = await invokeCatpawSpider(srv, api, action, ext, params);
        return sendJson(res, 200, out);
      }
      const entry = await loadSpider(site_id, api, ext);
      const { spider } = entry;

      if (action === 'home' || action === 'homeContent') {
        const homeFn = ['homeContent', 'home'].find((n) => typeof spider?.[n] === 'function');
        const vodFn = ['homeVod', 'homeVideoContent'].find((n) => typeof spider?.[n] === 'function');
        if (!homeFn && !vodFn) throw new Error(`Unsupported action: ${action}`);
        let result = homeFn ? normalize(await spider[homeFn](params ?? {}, ext)) : {};
        if (result && typeof result === 'object' && (!Array.isArray(result.list) || result.list.length === 0) && vodFn) {
          const vodResult = normalize(await spider[vodFn]());
          if (vodResult && typeof vodResult === 'object' && Array.isArray(vodResult.list)) {
            result = { ...result, list: vodResult.list };
          }
        }
        return sendJson(res, 200, result);
      }

      if (action === 'category' || action === 'categoryContent') {
        const catFn = spider?.categoryContent || spider?.category;
        if (typeof catFn !== 'function') throw new Error(`Unsupported action: ${action}`);
        const p = params ?? {};
        const out = await catFn.call(spider, String(p.tid || ''), String(p.pg || '1'), true, p.extend || {});
        return sendJson(res, 200, normalize(out));
      }

      if (action === 'detail' || action === 'detailContent') {
        const detailFn = spider?.detailContent || spider?.detail;
        if (typeof detailFn !== 'function') throw new Error(`Unsupported action: ${action}`);
        const p = params ?? {};
        const rawIds = p.ids ?? p.vod_id ?? p.id ?? '';
        const idList = Array.isArray(rawIds)
          ? rawIds.map((x) => String(x))
          : (String(rawIds) ? [String(rawIds)] : []);
        const out = await detailFn.call(spider, detailFn.name === 'detail' && idList.length === 1 ? idList[0] : idList);
        return sendJson(res, 200, normalize(out));
      }

      const candidates = ACTION_ALIASES[action] || [action];
      const fnName = candidates.find((n) => typeof spider?.[n] === 'function');
      if (!fnName) throw new Error(`Unsupported action: ${action}`);
      if (fnName === 'init') {
        const out = await spider.init(ext ?? params);
        entry.initialized = true;
        return sendJson(res, 200, normalize(out));
      }
      const arg = params ?? {};
      const out = await spider[fnName](arg, ext);
      return sendJson(res, 200, normalize(out));
    } catch (err) {
      return sendJson(res, 500, { error: String(err) });
    }
  }
  sendJson(res, 404, { error: 'Not found' });
});

const host = '127.0.0.' + '1';
server.listen(port, host, () => {
  console.log(`[solis-js-bridge] listening on http://${host}:${port}`);
});
