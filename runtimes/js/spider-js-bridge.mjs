import http from 'node:http';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import crypto from 'node:crypto';
import { pathToFileURL } from 'node:url';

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
  detail: ['detail', 'detailContent'],
  detailContent: ['detailContent', 'detail'],
  search: ['search', 'searchContent'],
  searchContent: ['searchContent', 'search'],
  play: ['play', 'playerContent'],
  playerContent: ['playerContent', 'play'],
};

async function loadSpider(siteId, api, ext) {
  const key = `${siteId || ''}::${api || ''}`;
  if (cache.has(key)) return cache.get(key);
  if (!api) throw new Error('Missing api');
  let modUrl;
  if (/^https?:\/\//i.test(api)) {
    const res = await fetch(api);
    if (!res.ok) throw new Error(`HTTP ${res.status} fetching ${api}`);
    const code = await res.text();
    const hash = crypto.createHash('sha256').update(api).digest('hex').slice(0, 16);
    const tmpFile = path.join(os.tmpdir(), `solis-spider-${hash}.mjs`);
    await fs.writeFile(tmpFile, code, 'utf8');
    modUrl = pathToFileURL(tmpFile).href;
  } else {
    modUrl = api.startsWith('file://') ? api : pathToFileURL(path.resolve(api)).href;
  }
  const mod = await import(modUrl);
  const raw = mod.default ?? mod;
  const spider = typeof raw === 'function' ? new raw() : raw;
  const entry = { spider, initialized: false };
  if (typeof spider?.init === 'function' && ext !== undefined) {
    await spider.init(ext);
    entry.initialized = true;
  }
  cache.set(key, entry);
  return entry;
}

function normalize(val) {
  if (typeof val === 'string') {
    try { return JSON.parse(val); } catch { return { data: val }; }
  }
  return val ?? null;
}

function readJson(req) {
  return new Promise((resolve, reject) => {
    let body = '';
    req.on('data', (c) => { body += c; });
    req.on('end', () => {
      try { resolve(body ? JSON.parse(body) : {}); } catch (e) { reject(e); }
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

server.listen(port, '127.0.0.1', () => {
  console.log(`spider-js-bridge listening on 127.0.0.1:${port}`);
});
