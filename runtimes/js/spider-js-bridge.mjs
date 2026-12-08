import http from 'node:http';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import vm from 'node:vm';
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

const server = http.createServer(async (req, res) => {
  const url = (req.url || '').split('?')[0];
  if (req.method === 'GET' && url === '/health') {
    return sendJson(res, 200, { ok: true, kind: 'js', version: process.version });
  }
  if (req.method === 'POST' && url === '/spider/invoke') {
    try {
      const { action, site_id, api, ext, params } = await readJson(req);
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
