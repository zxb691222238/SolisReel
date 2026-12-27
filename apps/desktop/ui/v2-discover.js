// SolisReel 曜影 2.0 桌面端视觉引擎、发现厂牌全页视图、继续观看横带、动效工坊与播放器双栏画质面板
(function () {
  const LS = {
    theme: 'solis_v2_theme',
    glass: 'solis_v2_glass',
    blur: 'solis_v2_blur',
    entrance: 'solis_v2_entrance',
    entranceMs: 'solis_v2_entrance_ms',
    trendingMode: 'solis_v2_trending_mode',
  };

  const tauriInvoke = (cmd, args = {}) => {
    const fn = window.__TAURI__?.core?.invoke || window.__TAURI__?.tauri?.invoke;
    if (typeof fn === 'function') return fn(cmd, args);
    return Promise.reject(new Error('Tauri invoke unavailable'));
  };

  const esc = (s) =>
    String(s ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');

  function getCatalog() {
    return window.SOLIS_V2_CATALOG || { themes: [], entranceStyles: [], platforms: [], rankings: [], studios: [] };
  }

  /* ==================== 1. 10 款多维主题 + 液态玻璃 + 6 模式入场动画引擎 ==================== */
  function applyV2VisualPrefs() {
    const cat = getCatalog();
    const themeId = localStorage.getItem(LS.theme) || '';
    const themeObj = cat.themes.find((t) => t.id === themeId);
    const glassOn = localStorage.getItem(LS.glass) !== '0';
    const blurPx = Math.max(8, Math.min(32, Number(localStorage.getItem(LS.blur) || 20)));
    const entrance = localStorage.getItem(LS.entrance) || 'star_ring';
    const entranceMs = Math.max(260, Math.min(1000, Number(localStorage.getItem(LS.entranceMs) || 520)));
    const trendingMode = localStorage.getItem(LS.trendingMode) || '3d';

    if (themeObj) {
      document.documentElement.dataset.v2Theme = themeObj.id;
      document.documentElement.dataset.v2Light = themeObj.light ? '1' : '0';
      document.documentElement.dataset.theme = themeObj.light ? 'light' : 'dark';
      document.body.classList.toggle('solis-v2-oled', themeObj.id === 'amoled_void');
    } else {
      delete document.documentElement.dataset.v2Theme;
      delete document.documentElement.dataset.v2Light;
      document.body.classList.toggle('solis-v2-oled', false);
    }

    document.body.classList.toggle('solis-v2-glass', glassOn);
    document.documentElement.style.setProperty('--v2-blur', `${blurPx}px`);
    document.documentElement.dataset.v2Entrance = entrance;
    document.documentElement.style.setProperty('--v2-entrance-ms', `${entranceMs}ms`);
    document.documentElement.dataset.v2TrendingMode = trendingMode;
  }

  function triggerDesktopSearch(keyword) {
    if (!keyword) return;
    const drill = document.getElementById('v2-drill-overlay');
    if (drill) drill.classList.remove('open');
    const searchNav = document.querySelector('.nav-item[data-view="search"]');
    if (searchNav) searchNav.click();
    setTimeout(() => {
      const input = document.getElementById('search-page-input') || document.getElementById('home-search-input');
      if (input) {
        input.value = keyword;
        input.dispatchEvent(new Event('input', { bubbles: true }));
        const form = input.closest('form');
        if (form) form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
        else input.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', bubbles: true }));
      }
    }, 90);
  }

  /* ==================== 2. 原生独立全页面「发现 · 厂牌」（对标超越 CatTV 厂牌页） ==================== */
  let activeStudioCat = '全部';

  function openDrillModal(title, subtitle, works) {
    let overlay = document.getElementById('v2-drill-overlay');
    if (!overlay) {
      overlay = document.createElement('div');
      overlay.id = 'v2-drill-overlay';
      overlay.className = 'v2-drill-overlay';
      overlay.addEventListener('click', (e) => {
        if (e.target === overlay) overlay.classList.remove('open');
      });
      document.body.appendChild(overlay);
    }
    const items = (works || []).map((w) => (typeof w === 'string' ? { title: w, year: '', score: '', poster: '' } : w));
    overlay.innerHTML = `
      <div class="v2-drill-panel">
        <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;">
          <div>
            <h2 style="margin:0;font-size:22px;font-weight:800;">${esc(title)}</h2>
            <div style="font-size:12.5px;opacity:0.74;margin-top:4px;">${esc(subtitle)} · 点击任意影片立即全网多源并发搜片</div>
          </div>
          <button type="button" class="v2-pill-btn" id="v2-drill-close">关闭</button>
        </div>
        <div class="v2-drill-works">
          ${items
            .map(
              (it) => `
            <button type="button" class="v2-drill-work-card" data-drill-kw="${esc(it.title)}">
              ${
                it.poster
                  ? `<img src="${esc(it.poster)}" alt="${esc(it.title)}" loading="lazy" referrerpolicy="no-referrer" />`
                  : `<div style="aspect-ratio:2/3;display:flex;align-items:center;justify-content:center;padding:12px;text-align:center;font-weight:800;font-size:15px;background:linear-gradient(135deg,var(--v2-accent-1),var(--v2-accent-2));color:#fff;">${esc(it.title)}</div>`
              }
              <div class="v2-drill-work-meta">
                <div class="v2-drill-work-title">${esc(it.title)}</div>
                <div class="v2-drill-work-sub">${esc([it.year, it.score ? `★ ${it.score}` : '点击全网搜片'].filter(Boolean).join(' · '))}</div>
              </div>
            </button>`
            )
            .join('')}
        </div>
      </div>
    `;
    overlay.querySelector('#v2-drill-close')?.addEventListener('click', () => overlay.classList.remove('open'));
    overlay.querySelectorAll('[data-drill-kw]').forEach((btn) => {
      btn.addEventListener('click', () => triggerDesktopSearch(btn.dataset.drillKw));
    });
    overlay.classList.add('open');
  }

  function renderDiscoverView() {
    const view = document.getElementById('view-discover');
    if (!view) return;
    const cat = getCatalog();
    const studioCats = ['全部', '影视', '动画', '流媒体', '华语', '日韩'];

    view.innerHTML = `
      <div class="v2-disc-hero">
        <div>
          <h2>发现 · 全球厂牌与热榜</h2>
          <p>精选流媒体平台、实时热门榜单与 24+ 顶尖影视厂牌，点击直达全网高码率多源聚搜</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" class="v2-pill-btn" id="v2-disc-go-theme">🎨 切换主题与动效</button>
        </div>
      </div>

      <div class="v2-disc-sec-head">
        <div class="v2-disc-sec-title"><span class="v2-disc-sec-bar"></span><span>播出平台</span></div>
      </div>
      <div class="v2-platforms-row">
        ${cat.platforms
          .map(
            (p) => `
          <button type="button" class="v2-platform-card" data-plat-id="${esc(p.id)}" style="--plat-bg:${p.bg}">
            <div class="v2-platform-left">
              <div class="v2-platform-logo" style="color:${p.logoColor}">${esc(p.logo)}</div>
              <div class="v2-platform-sub">${esc(p.sub)}</div>
            </div>
            <div class="v2-platform-collage">
              ${p.works
                .slice(0, 4)
                .map((w) => `<img src="${esc(w.poster)}" alt="" loading="lazy" referrerpolicy="no-referrer" />`)
                .join('')}
            </div>
          </button>`
          )
          .join('')}
      </div>

      <div class="v2-disc-sec-head">
        <div class="v2-disc-sec-title"><span class="v2-disc-sec-bar"></span><span>热门榜单</span></div>
      </div>
      <div class="v2-rankings-grid">
        ${cat.rankings
          .map(
            (r) => `
          <div class="v2-ranking-card" data-rank-id="${esc(r.id)}">
            <div class="v2-ranking-head">
              <span>${r.icon} ${esc(r.title)}</span>
              <span style="font-size:12px;opacity:0.65;">全部 ›</span>
            </div>
            <div class="v2-ranking-triptych">
              ${r.works
                .slice(0, 3)
                .map(
                  (w) => `
                <div class="v2-triptych-pane">
                  <img src="${esc(w.poster)}" alt="${esc(w.title)}" loading="lazy" referrerpolicy="no-referrer" />
                </div>`
                )
                .join('')}
            </div>
            <div class="v2-ranking-list">
              ${r.works
                .slice(0, 3)
                .map(
                  (w, idx) => `
                <div class="v2-ranking-row" data-rank-kw="${esc(w.title)}">
                  <span class="v2-rank-num top${idx + 1}">${idx + 1}</span>
                  <span style="flex:1;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;font-weight:600;">${esc(w.title)}</span>
                  <span style="font-size:11.5px;opacity:0.72;">★ ${esc(w.score)}</span>
                </div>`
                )
                .join('')}
            </div>
          </div>`
          )
          .join('')}
      </div>

      <div class="v2-disc-sec-head">
        <div class="v2-disc-sec-title"><span class="v2-disc-sec-bar"></span><span>全球精选影视厂牌 (${cat.studios.length})</span></div>
        <div class="v2-studio-cats" id="v2-disc-studio-cats">
          ${studioCats
            .map((c) => `<button type="button" class="v2-pill-btn${c === activeStudioCat ? ' active' : ''}" data-studio-cat="${esc(c)}">${esc(c)}</button>`)
            .join('')}
        </div>
      </div>
      <div class="v2-studios-grid" id="v2-disc-studios-grid"></div>
    `;

    const renderStudios = () => {
      const grid = view.querySelector('#v2-disc-studios-grid');
      if (!grid) return;
      const list = cat.studios.filter((s) => activeStudioCat === '全部' || s.cat === activeStudioCat);
      grid.innerHTML = list
        .map(
          (s) => `
        <div class="v2-studio-art-card" data-studio-id="${esc(s.id)}" style="--studio-tint:${s.tint}">
          <img class="v2-studio-art-bg" src="${esc(s.backdrop)}" alt="" loading="lazy" referrerpolicy="no-referrer" />
          <div class="v2-studio-art-scrim"></div>
          <div class="v2-studio-art-wordmark">${esc(s.eng)}</div>
          <div class="v2-studio-art-footer">
            <div class="v2-studio-art-name">${esc(s.name)}</div>
            <div class="v2-studio-art-desc">${esc(s.desc)} · 精选 ${s.works.length} 部</div>
          </div>
        </div>`
        )
        .join('');
      grid.querySelectorAll('[data-studio-id]').forEach((el) => {
        el.addEventListener('click', () => {
          const st = cat.studios.find((x) => x.id === el.dataset.studioId);
          if (st) openDrillModal(`${st.name} (${st.eng})`, st.desc, st.works);
        });
      });
    };

    renderStudios();

    view.querySelector('#v2-disc-go-theme')?.addEventListener('click', () => {
      document.querySelector('.nav-item[data-view="settings"]')?.click();
      setTimeout(() => {
        document.querySelector('[data-next-settings-target="appearance"]')?.click();
      }, 120);
    });
    view.querySelectorAll('[data-plat-id]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const p = cat.platforms.find((x) => x.id === btn.dataset.platId);
        if (p) openDrillModal(`${p.logo} 精选片单`, p.sub, p.works);
      });
    });
    view.querySelectorAll('[data-rank-id]').forEach((card) => {
      card.addEventListener('click', (ev) => {
        const row = ev.target.closest('[data-rank-kw]');
        if (row) {
          ev.stopPropagation();
          triggerDesktopSearch(row.dataset.rankKw);
          return;
        }
        const r = cat.rankings.find((x) => x.id === card.dataset.rankId);
        if (r) openDrillModal(`${r.icon} ${r.title}`, r.sub, r.works);
      });
    });
    view.querySelectorAll('[data-studio-cat]').forEach((b) => {
      b.addEventListener('click', () => {
        activeStudioCat = b.dataset.studioCat;
        view.querySelectorAll('[data-studio-cat]').forEach((x) => x.classList.toggle('active', x === b));
        renderStudios();
      });
    });
  }

  function mountDiscoverNavAndView() {
    const navList = document.querySelector('#sidebar .nav-list');
    const mainStage = document.getElementById('main-stage');
    if (!navList || !mainStage) return;

    if (!document.getElementById('view-discover')) {
      const sec = document.createElement('section');
      sec.id = 'view-discover';
      sec.className = 'view';
      const homeView = document.getElementById('view-home');
      if (homeView && homeView.nextSibling) {
        mainStage.insertBefore(sec, homeView.nextSibling);
      } else {
        mainStage.appendChild(sec);
      }
      renderDiscoverView();
    }

    if (!document.getElementById('btn-v2-discover')) {
      const btn = document.createElement('button');
      btn.id = 'btn-v2-discover';
      btn.className = 'nav-item';
      btn.dataset.view = 'discover';
      btn.type = 'button';
      btn.title = '发现 · 曜影 2.0 厂牌与榜单';
      btn.innerHTML = `
        <svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" stroke-width="1.8">
          <circle cx="12" cy="12" r="9"/>
          <polygon points="15.5,8.5 13.5,13.5 8.5,15.5 10.5,10.5" fill="currentColor" stroke="none"/>
        </svg>
        <span>发现</span>
      `;
      navList.insertBefore(btn, navList.children[1] || null);
      btn.addEventListener('click', () => {
        document.querySelectorAll('.view.active').forEach((v) => v.classList.remove('active'));
        document.querySelectorAll('.nav-item.active').forEach((n) => n.classList.remove('active'));
        btn.classList.add('active');
        const dv = document.getElementById('view-discover');
        if (dv) {
          dv.classList.add('active', 'view-fx-fade-up');
        }
      });
    }
  }

  /* ==================== 3. 首页 16:9 继续观看横带 + 3D/横排一键切换 ==================== */
  function fmtSec(sec) {
    const s = Math.max(0, Math.floor(Number(sec) || 0));
    const h = Math.floor(s / 3600);
    const m = Math.floor((s % 3600) / 60);
    const r = s % 60;
    const pad = (n) => String(n).padStart(2, '0');
    return h > 0 ? `${h}:${pad(m)}:${pad(r)}` : `${m}:${pad(r)}`;
  }

  async function refreshHomeContinueShelf() {
    const homeView = document.getElementById('view-home');
    const heroHost = document.getElementById('home-hero-carousel');
    if (!homeView || !heroHost) return;

    let shelf = document.getElementById('v2-continue-shelf');
    if (!shelf) {
      shelf = document.createElement('div');
      shelf.id = 'v2-continue-shelf';
      shelf.className = 'v2-continue-shelf hidden';
      heroHost.parentNode.insertBefore(shelf, heroHost);
    }

    let items = [];
    try {
      const res = await tauriInvoke('get_history');
      items = Array.isArray(res) ? res : [];
    } catch {
      return;
    }

    const recent = items
      .filter((it) => it && it.vod_name && !String(it.source_id || '').startsWith('lx_'))
      .slice(0, 10);

    if (recent.length === 0) {
      shelf.classList.add('hidden');
      return;
    }

    shelf.classList.remove('hidden');
    shelf.innerHTML = `
      <div class="v2-continue-head">
        <div class="home-section-header" style="margin:0;">
          <span class="home-section-bar"></span>
          <span class="home-section-title">继续观看</span>
        </div>
        <button type="button" class="v2-trending-mode-btn" id="v2-continue-all">全部历史 ›</button>
      </div>
      <div class="v2-continue-row">
        ${recent
          .map((it, idx) => {
            const pos = Number(it.position_secs || it.progress || 0);
            const dur = Number(it.duration_secs || it.duration || 0);
            const pct = dur > 0 ? Math.min(100, Math.max(4, Math.round((pos / dur) * 100))) : 18;
            const rem = dur > pos && dur > 0 ? `剩余 ${fmtSec(dur - pos)}` : pos > 0 ? `已看 ${fmtSec(pos)}` : '上次观看';
            const ep = it.episode_name ? `${it.episode_name} · ` : '';
            const pic = it.vod_pic || '';
            return `
            <button type="button" class="v2-continue-card" data-cont-idx="${idx}" title="继续观看 ${esc(it.vod_name)}">
              <div class="v2-continue-thumb-wrap">
                ${pic ? `<img class="v2-continue-thumb" src="${esc(pic)}" alt="" loading="lazy" referrerpolicy="no-referrer" />` : ''}
                <div class="v2-continue-scrim"></div>
                <span class="v2-continue-play-badge">▶</span>
                <div class="v2-continue-progress-track"><div class="v2-continue-progress-fill" style="width:${pct}%"></div></div>
              </div>
              <div class="v2-continue-meta">
                <div class="v2-continue-title">${esc(it.vod_name)}</div>
                <div class="v2-continue-sub">${esc(ep + rem)}</div>
              </div>
            </button>`;
          })
          .join('')}
      </div>
    `;

    shelf.querySelector('#v2-continue-all')?.addEventListener('click', () => {
      document.querySelector('.nav-item[data-view="history"]')?.click();
    });
    shelf.querySelectorAll('[data-cont-idx]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const it = recent[Number(btn.dataset.contIdx)];
        if (!it) return;
        triggerDesktopSearch(it.vod_name);
      });
    });
  }

  function injectTrendingModeSwitch() {
    const heroHost = document.getElementById('home-hero-carousel');
    if (!heroHost) return;
    const headers = heroHost.querySelectorAll('.home-section-header');
    headers.forEach((hdr) => {
      const title = hdr.querySelector('.home-section-title')?.textContent?.trim();
      if (title === '热播推荐' && !hdr.querySelector('.v2-trending-mode-btn')) {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'v2-trending-mode-btn';
        const syncLabel = () => {
          const isShelf = (localStorage.getItem(LS.trendingMode) || '3d') === 'shelf';
          btn.textContent = isShelf ? '切换 3D 立体舞台' : '切换极简横排';
        };
        syncLabel();
        btn.addEventListener('click', () => {
          const next = (localStorage.getItem(LS.trendingMode) || '3d') === 'shelf' ? '3d' : 'shelf';
          localStorage.setItem(LS.trendingMode, next);
          applyV2VisualPrefs();
          syncLabel();
        });
        hdr.appendChild(btn);
      }
    });
  }

  /* ==================== 4. 设置页 2.0：全局设置搜索 + 10 款主题球 + 6 模式海报入场工坊 ==================== */
  function mountSettingsV2Studio() {
    const hub = document.getElementById('settings-next-hub');
    if (hub && !document.getElementById('v2-settings-search-wrap')) {
      const wrap = document.createElement('div');
      wrap.id = 'v2-settings-search-wrap';
      wrap.className = 'v2-settings-search-wrap';
      wrap.innerHTML = `
        <svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2" style="opacity:0.7">
          <circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5" stroke-linecap="round"/>
        </svg>
        <input id="v2-settings-search-input" type="text" placeholder="搜索任意设置项（如：主题、动画、Anime4K、硬件解码、弹幕、网盘、缓存）..." autocomplete="off" />
      `;
      const resultBox = document.createElement('div');
      resultBox.id = 'v2-settings-search-results';
      resultBox.style.cssText = 'display:none;flex-direction:column;gap:8px;margin-bottom:14px;';
      hub.insertBefore(resultBox, hub.firstChild);
      hub.insertBefore(wrap, resultBox);

      const input = wrap.querySelector('#v2-settings-search-input');
      input.addEventListener('input', () => {
        const q = input.value.trim().toLowerCase();
        if (!q) {
          resultBox.style.display = 'none';
          resultBox.innerHTML = '';
          return;
        }
        const hits = [];
        document.querySelectorAll('#view-settings [data-settings-pane]').forEach((pane) => {
          const paneId = pane.dataset.settingsPane;
          pane.querySelectorAll('.setting-row, h3, h4').forEach((row) => {
            const txt = (row.textContent || '').replace(/\s+/g, ' ').trim();
            if (txt && txt.toLowerCase().includes(q) && hits.length < 12) {
              const title = row.querySelector('strong')?.textContent?.trim() || txt.slice(0, 40);
              hits.push({ paneId, title, desc: txt.slice(0, 80) });
            }
          });
        });
        resultBox.style.display = 'flex';
        resultBox.innerHTML = hits.length
          ? hits
              .map(
                (h) => `
              <button type="button" class="settings-next-row" data-jump-pane="${esc(h.paneId)}" style="border-radius:14px;border:1px solid var(--border-subtle);background:var(--bg-card);padding:12px 16px;">
                <span class="settings-next-row-body"><strong>${esc(h.title)}</strong><small>${esc(h.desc)}</small></span>
                <span class="settings-next-row-arrow">前往 ›</span>
              </button>`
              )
              .join('')
          : `<div style="padding:10px 14px;font-size:13px;opacity:0.7;">未找到与「${esc(q)}」匹配的设置项</div>`;
        resultBox.querySelectorAll('[data-jump-pane]').forEach((b) => {
          b.addEventListener('click', () => {
            document.querySelector(`[data-next-settings-target="${b.dataset.jumpPane}"]`)?.click();
          });
        });
      });
    }

    const appearancePane = document.querySelector('#view-settings .settings-pane[data-settings-pane="appearance"]');
    if (!appearancePane || document.getElementById('v2-settings-studio-card')) return;

    const cat = getCatalog();
    const curTheme = localStorage.getItem(LS.theme) || 'obsidian';
    const curEnt = localStorage.getItem(LS.entrance) || 'star_ring';
    const curMs = Number(localStorage.getItem(LS.entranceMs) || 520);
    const curBlur = Number(localStorage.getItem(LS.blur) || 20);
    const curGlass = localStorage.getItem(LS.glass) !== '0';
    const curTrend = localStorage.getItem(LS.trendingMode) || '3d';

    const card = document.createElement('div');
    card.id = 'v2-settings-studio-card';
    card.className = 'v2-settings-studio-card';
    card.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:10px;">
        <div>
          <h3 style="margin:0;">曜影 2.0 · 多维主题与动效工坊</h3>
          <p class="section-sub" style="margin:3px 0 0;">同步安卓 2.0 全部 10 款深浅影院主题、液态玻璃折射与 CatTV 同款 6 模式海报入场动画</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button type="button" class="v2-pill-btn${curGlass ? ' active' : ''}" id="v2-set-glass">悬浮液态玻璃侧栏</button>
          <button type="button" class="v2-pill-btn${curTrend === '3d' ? ' active' : ''}" id="v2-set-trend-3d">热播 3D 舞台</button>
          <button type="button" class="v2-pill-btn${curTrend === 'shelf' ? ' active' : ''}" id="v2-set-trend-shelf">热播极简横排</button>
        </div>
      </div>

      <div>
        <div style="font-size:12.5px;font-weight:700;opacity:0.8;margin-bottom:8px;">🌙 深色影院 6 款 & ☀️ 浅色雅致 4 款</div>
        <div class="v2-theme-orbs-grid">
          ${cat.themes
            .map(
              (t) => `
            <button type="button" class="v2-theme-orb-card${t.id === curTheme ? ' active' : ''}" data-v2-pick-theme="${esc(t.id)}">
              <div class="v2-theme-swatch" style="background:${t.swatch}"></div>
              <div class="v2-theme-orb-name">${esc(t.name)}</div>
              <div class="v2-theme-orb-tag">${esc(t.tag)}</div>
            </button>`
            )
            .join('')}
        </div>
      </div>

      <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:14px;">
        <div class="v2-pp-slider-row">
          <header style="color:var(--text-primary);"><span>液态玻璃模糊度</span><b id="v2-blur-val">${curBlur}px</b></header>
          <input id="v2-blur-slider" type="range" min="8" max="32" step="2" value="${curBlur}" />
        </div>
        <div class="v2-pp-slider-row">
          <header style="color:var(--text-primary);"><span>海报入场时长</span><b id="v2-ent-ms-val">${curMs}ms</b></header>
          <input id="v2-ent-ms-slider" type="range" min="300" max="1000" step="20" value="${curMs}" />
        </div>
      </div>

      <div>
        <div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:8px;flex-wrap:wrap;gap:8px;">
          <span style="font-size:13px;font-weight:700;">海报入场动画（6 模式实时预览）</span>
          <button type="button" class="v2-pill-btn" id="v2-replay-ent">↻ 重播预览</button>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-bottom:10px;" id="v2-ent-pills">
          ${cat.entranceStyles
            .map(
              (e) => `<button type="button" class="v2-pill-btn${e.id === curEnt ? ' active' : ''}" data-v2-ent="${esc(e.id)}">${esc(e.label)}</button>`
            )
            .join('')}
        </div>
        <div class="v2-entrance-preview-stage" id="v2-ent-preview-stage">
          <div class="v2-preview-demo-card poster-card" style="--card-idx:0;--demo-grad:linear-gradient(135deg,#0ea5e9,#6366f1)">沙丘 2</div>
          <div class="v2-preview-demo-card poster-card" style="--card-idx:1;--demo-grad:linear-gradient(135deg,#a855f7,#ec4899)">星际穿越</div>
          <div class="v2-preview-demo-card poster-card" style="--card-idx:2;--demo-grad:linear-gradient(135deg,#10b981,#0ea5e9)">葬送的芙莉莲</div>
          <div class="v2-preview-demo-card poster-card" style="--card-idx:3;--demo-grad:linear-gradient(135deg,#f59e0b,#ef4444)">头脑特工队 2</div>
        </div>
      </div>
    `;

    appearancePane.insertBefore(card, appearancePane.firstChild);

    const replayPreview = () => {
      const stage = card.querySelector('#v2-ent-preview-stage');
      if (!stage) return;
      const html = stage.innerHTML;
      stage.innerHTML = '';
      void stage.offsetWidth;
      stage.innerHTML = html;
    };

    card.querySelectorAll('[data-v2-pick-theme]').forEach((b) => {
      b.addEventListener('click', () => {
        localStorage.setItem(LS.theme, b.dataset.v2PickTheme);
        applyV2VisualPrefs();
        card.querySelectorAll('[data-v2-pick-theme]').forEach((x) => x.classList.toggle('active', x === b));
      });
    });

    card.querySelector('#v2-set-glass')?.addEventListener('click', (ev) => {
      const next = localStorage.getItem(LS.glass) === '0' ? '1' : '0';
      localStorage.setItem(LS.glass, next);
      ev.currentTarget.classList.toggle('active', next !== '0');
      applyV2VisualPrefs();
    });

    const syncTrendBtns = () => {
      const m = localStorage.getItem(LS.trendingMode) || '3d';
      card.querySelector('#v2-set-trend-3d')?.classList.toggle('active', m === '3d');
      card.querySelector('#v2-set-trend-shelf')?.classList.toggle('active', m === 'shelf');
    };
    card.querySelector('#v2-set-trend-3d')?.addEventListener('click', () => {
      localStorage.setItem(LS.trendingMode, '3d');
      applyV2VisualPrefs();
      syncTrendBtns();
    });
    card.querySelector('#v2-set-trend-shelf')?.addEventListener('click', () => {
      localStorage.setItem(LS.trendingMode, 'shelf');
      applyV2VisualPrefs();
      syncTrendBtns();
    });

    card.querySelector('#v2-blur-slider')?.addEventListener('input', (e) => {
      localStorage.setItem(LS.blur, e.target.value);
      const lbl = card.querySelector('#v2-blur-val');
      if (lbl) lbl.textContent = `${e.target.value}px`;
      applyV2VisualPrefs();
    });

    card.querySelector('#v2-ent-ms-slider')?.addEventListener('input', (e) => {
      localStorage.setItem(LS.entranceMs, e.target.value);
      const lbl = card.querySelector('#v2-ent-ms-val');
      if (lbl) lbl.textContent = `${e.target.value}ms`;
      applyV2VisualPrefs();
      replayPreview();
    });

    card.querySelectorAll('[data-v2-ent]').forEach((b) => {
      b.addEventListener('click', () => {
        localStorage.setItem(LS.entrance, b.dataset.v2Ent);
        applyV2VisualPrefs();
        card.querySelectorAll('[data-v2-ent]').forEach((x) => x.classList.toggle('active', x === b));
        replayPreview();
      });
    });

    card.querySelector('#v2-replay-ent')?.addEventListener('click', replayPreview);
  }

  /* ==================== 5. 播放器右侧双栏液态玻璃面板（播放参数 | 画面调节 Anime4K & 色彩） ==================== */
  const eqState = { brightness: 0, contrast: 0, saturation: 0, hue: 0, hflip: false, vflip: false, shader: 'off' };

  function pushVideoEq() {
    tauriInvoke('player_set_video_eq', eqState).catch(() => {});
  }

  function mountPlayerParamsDrawer() {
    if (document.getElementById('v2-player-params-drawer')) return;

    const drawer = document.createElement('aside');
    drawer.id = 'v2-player-params-drawer';
    drawer.innerHTML = `
      <div class="v2-pp-head">
        <strong style="font-size:15px;">播控参数与画质增强</strong>
        <button type="button" class="v2-pill-btn" id="v2-pp-close" style="padding:4px 10px;">✕</button>
      </div>
      <div class="v2-pp-tabs">
        <button type="button" class="v2-pp-tab active" data-pp-tab="playback">播放参数</button>
        <button type="button" class="v2-pp-tab" data-pp-tab="picture">画面与 Anime4K</button>
      </div>
      <div class="v2-pp-body" id="v2-pp-pane-playback">
        <div>
          <div class="v2-pp-group-title">硬件解码 (libmpv hwdec)</div>
          <div class="v2-pp-chips">
            <button type="button" class="v2-pp-chip active" data-pp-hw="auto-copy">auto-copy</button>
            <button type="button" class="v2-pp-chip" data-pp-hw="auto-safe">auto-safe</button>
            <button type="button" class="v2-pp-chip" data-pp-hw="d3d11va">d3d11va</button>
            <button type="button" class="v2-pp-chip" data-pp-hw="no">软解</button>
          </div>
        </div>
        <div>
          <div class="v2-pp-group-title">画面比例</div>
          <div class="v2-pp-chips">
            <button type="button" class="v2-pp-chip active" data-pp-asp="auto">原始</button>
            <button type="button" class="v2-pp-chip" data-pp-asp="fill">裁切铺满</button>
            <button type="button" class="v2-pp-chip" data-pp-asp="stretch">拉伸</button>
            <button type="button" class="v2-pp-chip" data-pp-asp="16:9">16:9</button>
            <button type="button" class="v2-pp-chip" data-pp-asp="2.35:1">2.35:1</button>
          </div>
        </div>
        <div>
          <div class="v2-pp-group-title">播放倍速</div>
          <div class="v2-pp-chips">
            ${[0.5, 0.75, 1.0, 1.25, 1.5, 2.0, 3.0]
              .map((v) => `<button type="button" class="v2-pp-chip${v === 1 ? ' active' : ''}" data-pp-spd="${v}">${v}x</button>`)
              .join('')}
          </div>
        </div>
        <div>
          <div class="v2-pp-group-title">音画 / 字幕同步偏移</div>
          <div class="v2-pp-chips">
            <button type="button" class="v2-pp-chip" data-pp-adelay="-0.25">音频 -0.25s</button>
            <button type="button" class="v2-pp-chip" data-pp-adelay="0">音频同步</button>
            <button type="button" class="v2-pp-chip" data-pp-adelay="0.25">音频 +0.25s</button>
            <button type="button" class="v2-pp-chip" data-pp-sdelay="-0.5">字幕 -0.5s</button>
            <button type="button" class="v2-pp-chip" data-pp-sdelay="0">字幕同步</button>
            <button type="button" class="v2-pp-chip" data-pp-sdelay="0.5">字幕 +0.5s</button>
          </div>
        </div>
      </div>
      <div class="v2-pp-body" id="v2-pp-pane-picture" style="display:none;">
        <div>
          <div class="v2-pp-group-title">Anime4K / FSRCNNX 实时超分着色器</div>
          <div class="v2-pp-chips">
            <button type="button" class="v2-pp-chip active" data-pp-shader="off">关闭</button>
            <button type="button" class="v2-pp-chip" data-pp-shader="anime4k_a">Anime4K 锐化 A</button>
            <button type="button" class="v2-pp-chip" data-pp-shader="anime4k_b">Anime4K 柔和 B</button>
            <button type="button" class="v2-pp-chip" data-pp-shader="fsrcnnx">FSRCNNX 超分</button>
          </div>
        </div>
        <div class="v2-pp-slider-row">
          <header><span>亮度</span><b id="v2-eq-br-val">0</b></header>
          <input id="v2-eq-br" type="range" min="-50" max="50" step="1" value="0" />
        </div>
        <div class="v2-pp-slider-row">
          <header><span>对比度</span><b id="v2-eq-ct-val">0</b></header>
          <input id="v2-eq-ct" type="range" min="-50" max="50" step="1" value="0" />
        </div>
        <div class="v2-pp-slider-row">
          <header><span>饱和度</span><b id="v2-eq-st-val">0</b></header>
          <input id="v2-eq-st" type="range" min="-50" max="50" step="1" value="0" />
        </div>
        <div class="v2-pp-slider-row">
          <header><span>色相</span><b id="v2-eq-hu-val">0</b></header>
          <input id="v2-eq-hu" type="range" min="-50" max="50" step="1" value="0" />
        </div>
        <div>
          <div class="v2-pp-group-title">画面变换</div>
          <div class="v2-pp-chips">
            <button type="button" class="v2-pp-chip" id="v2-eq-hflip">水平镜像</button>
            <button type="button" class="v2-pp-chip" id="v2-eq-vflip">垂直翻转</button>
            <button type="button" class="v2-pp-chip" id="v2-eq-reset">重置全部画面参数</button>
          </div>
        </div>
      </div>
    `;
    document.body.appendChild(drawer);

    drawer.querySelector('#v2-pp-close')?.addEventListener('click', () => drawer.classList.remove('open'));
    drawer.querySelectorAll('[data-pp-tab]').forEach((tab) => {
      tab.addEventListener('click', () => {
        const t = tab.dataset.ppTab;
        drawer.querySelectorAll('[data-pp-tab]').forEach((x) => x.classList.toggle('active', x === tab));
        drawer.querySelector('#v2-pp-pane-playback').style.display = t === 'playback' ? 'flex' : 'none';
        drawer.querySelector('#v2-pp-pane-picture').style.display = t === 'picture' ? 'flex' : 'none';
      });
    });

    drawer.querySelectorAll('[data-pp-hw]').forEach((b) => {
      b.addEventListener('click', () => {
        drawer.querySelectorAll('[data-pp-hw]').forEach((x) => x.classList.toggle('active', x === b));
        tauriInvoke('player_set_hwdec', { hwdec: b.dataset.ppHw }).catch(() => {});
      });
    });
    drawer.querySelectorAll('[data-pp-asp]').forEach((b) => {
      b.addEventListener('click', () => {
        drawer.querySelectorAll('[data-pp-asp]').forEach((x) => x.classList.toggle('active', x === b));
        tauriInvoke('player_set_aspect_mode', { mode: b.dataset.ppAsp }).catch(() => {});
      });
    });
    drawer.querySelectorAll('[data-pp-spd]').forEach((b) => {
      b.addEventListener('click', () => {
        drawer.querySelectorAll('[data-pp-spd]').forEach((x) => x.classList.toggle('active', x === b));
        tauriInvoke('player_set_speed', { speed: Number(b.dataset.ppSpd) }).catch(() => {});
      });
    });
    drawer.querySelectorAll('[data-pp-adelay]').forEach((b) => {
      b.addEventListener('click', () => {
        tauriInvoke('player_set_audio_delay', { delay: Number(b.dataset.ppAdelay) }).catch(() => {});
      });
    });
    drawer.querySelectorAll('[data-pp-sdelay]').forEach((b) => {
      b.addEventListener('click', () => {
        tauriInvoke('player_set_sub_delay', { delay: Number(b.dataset.ppSdelay) }).catch(() => {});
      });
    });
    drawer.querySelectorAll('[data-pp-shader]').forEach((b) => {
      b.addEventListener('click', () => {
        eqState.shader = b.dataset.ppShader;
        drawer.querySelectorAll('[data-pp-shader]').forEach((x) => x.classList.toggle('active', x === b));
        tauriInvoke('player_set_shader_preset', { preset: eqState.shader }).catch((err) => {
          if (typeof window.showToast === 'function') window.showToast(String(err), 2400);
        });
      });
    });

    const bindEq = (id, key, valId) => {
      const el = drawer.querySelector(id);
      const lbl = drawer.querySelector(valId);
      el?.addEventListener('input', () => {
        eqState[key] = Number(el.value);
        if (lbl) lbl.textContent = String(eqState[key]);
        pushVideoEq();
      });
    };
    bindEq('#v2-eq-br', 'brightness', '#v2-eq-br-val');
    bindEq('#v2-eq-ct', 'contrast', '#v2-eq-ct-val');
    bindEq('#v2-eq-st', 'saturation', '#v2-eq-st-val');
    bindEq('#v2-eq-hu', 'hue', '#v2-eq-hu-val');

    drawer.querySelector('#v2-eq-hflip')?.addEventListener('click', (e) => {
      eqState.hflip = !eqState.hflip;
      e.currentTarget.classList.toggle('active', eqState.hflip);
      pushVideoEq();
    });
    drawer.querySelector('#v2-eq-vflip')?.addEventListener('click', (e) => {
      eqState.vflip = !eqState.vflip;
      e.currentTarget.classList.toggle('active', eqState.vflip);
      pushVideoEq();
    });
    drawer.querySelector('#v2-eq-reset')?.addEventListener('click', () => {
      eqState.brightness = 0; eqState.contrast = 0; eqState.saturation = 0; eqState.hue = 0;
      eqState.hflip = false; eqState.vflip = false;
      ['#v2-eq-br', '#v2-eq-ct', '#v2-eq-st', '#v2-eq-hu'].forEach((s) => { const el = drawer.querySelector(s); if (el) el.value = '0'; });
      ['#v2-eq-br-val', '#v2-eq-ct-val', '#v2-eq-st-val', '#v2-eq-hu-val'].forEach((s) => { const el = drawer.querySelector(s); if (el) el.textContent = '0'; });
      drawer.querySelector('#v2-eq-hflip')?.classList.remove('active');
      drawer.querySelector('#v2-eq-vflip')?.classList.remove('active');
      pushVideoEq();
    });

    // 在播放器顶部右侧注入「画质/参数」快捷胶囊按钮
    const topRight = document.querySelector('#view-player .player-top-right') || document.querySelector('#view-player .player-top-hud');
    if (topRight && !document.getElementById('btn-v2-player-params')) {
      const btn = document.createElement('button');
      btn.id = 'btn-v2-player-params';
      btn.type = 'button';
      btn.className = 'v2-pill-btn';
      btn.style.cssText = 'height:34px;padding:0 14px;background:rgba(15,23,42,0.68);border-color:rgba(56,189,248,0.45);color:#f8fafc;margin-right:6px;';
      btn.textContent = '🎛 画质与参数';
      btn.addEventListener('click', (e) => {
        e.stopPropagation();
        drawer.classList.toggle('open');
      });
      topRight.insertBefore(btn, topRight.firstChild);
    }
  }

  /* ==================== 6. 启动挂载与轻量观察器 ==================== */
  function mountDesktopErgonomics(){const nav=document.querySelector('#sidebar .nav-list');if(nav){const order=['首页','发现','直播','音乐','搜索','历史','片库','设置'];const btns=Array.from(nav.children);order.forEach(lbl=>{const match=btns.find(b=>(b.textContent||'').includes(lbl));if(match)nav.appendChild(match);});}if(!window.__solisV2Keys){window.__solisV2Keys=true;document.addEventListener('keydown',e=>{const tag=(e.target&&e.target.tagName||'').toLowerCase();const isInput=tag==='input'||tag==='textarea'||e.target&&e.target.isContentEditable;if((e.ctrlKey||e.metaKey)&&e.key.toLowerCase()==='k'){e.preventDefault();const sBtn=Array.from(document.querySelectorAll('#sidebar .nav-list button,#sidebar .nav-list a')).find(b=>(b.textContent||'').includes('搜索'));if(sBtn)sBtn.click();setTimeout(()=>{const inp=document.querySelector('#view-search input[type="search"],#view-search input[type="text"]');if(inp)inp.focus();},120);return;}if(isInput)return;const stageOpen=!!document.querySelector('#music-disc-wrap')&&document.querySelector('#music-disc-wrap').offsetParent!==null;if(stageOpen&&e.key.toLowerCase()==='v'){document.getElementById('btn-music-viz-toggle')?.click();}if(stageOpen&&e.key.toLowerCase()==='c'){document.getElementById('btn-music-cover-style')?.click();}});}} function mountMusicCoverStyles(){const styles=[{id:'vinyl',label:'封面·黑胶',cls:'v2-cover-vinyl'},{id:'glass',label:'封面·玻璃',cls:'v2-cover-glass'},{id:'cd',label:'封面·光盘',cls:'v2-cover-cd'},{id:'halo',label:'封面·呼吸',cls:'v2-cover-halo'},{id:'poster',label:'封面·海报',cls:'v2-cover-poster'}];const applyStyle=id=>{const wrap=document.getElementById('music-disc-wrap');const btn=document.getElementById('btn-music-cover-style');const cur=styles.find(s=>s.id===id)||styles[0];if(wrap){styles.forEach(s=>wrap.classList.remove(s.cls));wrap.classList.add(cur.cls);}if(btn)btn.textContent=cur.label;localStorage.setItem('solis_music_cover_style',cur.id);};const tryInject=()=>{const pills=document.querySelector('.music-mode-pills');const vizBtn=document.getElementById('btn-music-viz-toggle');if(pills&&!document.getElementById('btn-music-cover-style')){const btn=document.createElement('button');btn.id='btn-music-cover-style';btn.type='button';btn.className='v2-pill-btn';btn.addEventListener('click',()=>{const curId=localStorage.getItem('solis_music_cover_style')||'vinyl';const idx=styles.findIndex(s=>s.id===curId);applyStyle(styles[(idx+1)%styles.length].id);});if(vizBtn&&vizBtn.nextSibling)pills.insertBefore(btn,vizBtn.nextSibling);else pills.appendChild(btn);}applyStyle(localStorage.getItem('solis_music_cover_style')||'vinyl');};tryInject();setInterval(tryInject,1800);} function mountSearchV2Enhancements(){const grid=document.getElementById('search-results-grid');if(!grid||document.getElementById('v2-search-toolbar'))return;const toolbar=document.createElement('div');toolbar.id='v2-search-toolbar';toolbar.className='v2-search-toolbar';toolbar.innerHTML='<button type="button" class="v2-quality-pill active" data-f="all">全部</button><button type="button" class="v2-quality-pill" data-f="4k">4K 超清</button><button type="button" class="v2-quality-pill" data-f="fast">秒播直连</button>';const track=document.createElement('div');track.className='v2-search-progress-track';track.innerHTML='<div class="v2-search-progress-bar"></div>';grid.parentNode.insertBefore(toolbar,grid);grid.parentNode.insertBefore(track,grid);let activeF='all';const applyFilter=()=>{Array.from(grid.children).forEach(card=>{const txt=(card.textContent||'').toUpperCase();let show=true;if(activeF==='4k')show=/4K|2160P|HDR|蓝光/.test(txt);else if(activeF==='fast')show=/秒播|极速|高速|直连/.test(txt);card.style.display=show?'':'none';});};toolbar.querySelectorAll('.v2-quality-pill').forEach(p=>p.addEventListener('click',()=>{toolbar.querySelectorAll('.v2-quality-pill').forEach(x=>x.classList.remove('active'));p.classList.add('active');activeF=p.dataset.f||'all';applyFilter();}));new MutationObserver(applyFilter).observe(grid,{childList:true});} function mountSettingsV2Extras(){const savedAlpha=localStorage.getItem('solis_v2_scrim_alpha')||'0.76';document.documentElement.style.setProperty('--v2-scrim-alpha',savedAlpha);const tryInject=()=>{const host=document.querySelector('#view-settings .v2-settings-studio,#view-settings .settings-container,#view-settings');if(!host||document.getElementById('v2-settings-extras'))return;const box=document.createElement('div');box.id='v2-settings-extras';box.style.cssText='margin:14px 0;padding:16px;border-radius:16px;background:rgba(18,25,43,0.72);border:1px solid rgba(255,255,255,0.12);';box.innerHTML='<div style="font-size:14px;font-weight:700;margin-bottom:4px;">动态极光背景通透度</div><div class="v2-scrim-btns"><button type="button" class="v2-scrim-btn" data-a="0.58">58% 极致通透</button><button type="button" class="v2-scrim-btn" data-a="0.76">76% 均衡磨砂</button><button type="button" class="v2-scrim-btn" data-a="0.88">88% 深邃沉浸</button></div><div style="font-size:14px;font-weight:700;margin:16px 0 4px;">私有媒体库快捷连接</div><div class="v2-media-server-grid"><button type="button" class="v2-media-server-card" data-server="emby"><span class="title">Emby</span><span class="sub">翠绿直连 · 海报墙同步</span></button><button type="button" class="v2-media-server-card" data-server="jellyfin"><span class="title">Jellyfin</span><span class="sub">极光紫 · 开源媒体中心</span></button><button type="button" class="v2-media-server-card" data-server="plex"><span class="title">Plex</span><span class="sub">琥珀金 · 云端个人片库</span></button><button type="button" class="v2-media-server-card" data-server="webdav"><span class="title">WebDAV</span><span class="sub">冰川蓝 · 网盘原盘挂载</span></button></div>';const updateScrimBtns=a=>box.querySelectorAll('.v2-scrim-btn').forEach(b=>b.classList.toggle('active',b.dataset.a===a));box.querySelectorAll('.v2-scrim-btn').forEach(b=>b.addEventListener('click',()=>{const a=b.dataset.a;localStorage.setItem('solis_v2_scrim_alpha',a);document.documentElement.style.setProperty('--v2-scrim-alpha',a);updateScrimBtns(a);}));updateScrimBtns(localStorage.getItem('solis_v2_scrim_alpha')||'0.76');box.querySelectorAll('.v2-media-server-card').forEach(c=>c.addEventListener('click',()=>{const srv=c.dataset.server;const sel=document.querySelector('#view-settings select');if(sel){const opt=Array.from(sel.options).find(o=>(o.value+o.text).toLowerCase().includes(srv));if(opt){sel.value=opt.value;sel.dispatchEvent(new Event('change',{bubbles:true}));}}const target=Array.from(document.querySelectorAll('#view-settings button,#view-settings a,#view-settings h3')).find(el=>(el.textContent||'').toLowerCase().includes(srv==='webdav'?'webdav':'媒体'));if(target)target.scrollIntoView({behavior:'smooth',block:'center'});}));host.insertBefore(box,host.firstChild);};tryInject();setInterval(tryInject,2000);} function bootV2Desktop() { try{mountDesktopErgonomics();mountMusicCoverStyles();mountSearchV2Enhancements();mountSettingsV2Extras();}catch(_){}
    applyV2VisualPrefs();
    mountDiscoverNavAndView();
    mountSettingsV2Studio();
    mountPlayerParamsDrawer();
    refreshHomeContinueShelf();
    injectTrendingModeSwitch();

    const heroHost = document.getElementById('home-hero-carousel');
    if (heroHost && !heroHost.dataset.v2Observed) {
      heroHost.dataset.v2Observed = '1';
      new MutationObserver(() => injectTrendingModeSwitch()).observe(heroHost, { childList: true });
    }

    // 切回首页时自动刷新继续观看横带，切离播放器时自动关闭参数抽屉
    document.querySelectorAll('#sidebar .nav-item').forEach((btn) => {
      btn.addEventListener('click', () => {
        document.getElementById('v2-player-params-drawer')?.classList.remove('open');
        if (btn.dataset.view === 'home') {
          setTimeout(refreshHomeContinueShelf, 180);
        }
      });
    });
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', bootV2Desktop);
  } else {
    bootV2Desktop();
  }
})();
