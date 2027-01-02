// SolisReel 曜影 2.0 桌面端总控引擎（1:1 对齐手机端 2.0 动态背景、转场动画、4分区设置中心与全页布局）
(function () {
  const LS = {
    theme: 'solis_v2_theme',
    glass: 'solis_v2_glass',
    blur: 'solis_v2_blur',
    oled: 'solis_v2_oled',
    entrance: 'solis_v2_entrance',
    entranceMs: 'solis_v2_entrance_ms',
    transition: 'solis_v2_transition',
    epThumbMode: 'solis_v2_ep_thumb_mode',
    trendingMode: 'solis_v2_trending_mode',
    settingsTab: 'solis_v2_settings_tab',
    launchEffect: 'solis_v2_launch_effect',
    immersiveHome: 'solis_v2_immersive_home',
    lowSpec: 'solis_v2_low_spec',
  };

  const LAUNCH_EFFECTS = [
    { id: 'follow_theme', label: '跟随主题' },
    { id: 'aurora_rings', label: '极光星环' },
    { id: 'sunlight_bloom', label: '日光绽放' },
    { id: 'sakura_vortex', label: '樱瓣旋涡' },
    { id: 'sonar_pulse', label: '清波声呐' },
    { id: 'film_clapper', label: '胶片场记' },
    { id: 'cyber_radar', label: '赛博雷达' },
    { id: 'imax_spotlight', label: 'IMAX聚光' },
    { id: 'minimal_dot', label: '极简光点' },
  ];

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
    return (
      window.SOLIS_V2_CATALOG || {
        themes: [],
        entranceStyles: [],
        hotKeywords: [],
        platforms: [],
        rankings: [],
        studios: [],
      }
    );
  }

  function getCurrentThemeObj() {
    const cat = getCatalog();
    const saved = localStorage.getItem(LS.theme) || 'obsidian';
    return cat.themes.find((t) => t.id === saved) || cat.themes[0] || {
      id: 'obsidian',
      name: '曜石黑',
      light: false,
      accent1: '#38bdf8',
      accent2: '#818cf8',
      backdrop: 'aurora_dual',
      pageTransition: 'slide_fade',
      launchLabel: '极光星环',
      defaultEntrance: 'star_ring',
    };
  }

  /* ==================== 1. 10 套多维度动态背景引擎（对齐 SolisV2DynamicBackdrop） ==================== */
  const BackdropEngine = (() => {
    let canvas = null;
    let ctx = null;
    let rafId = 0;
    let effect = 'aurora_dual';
    let accent1 = '#38bdf8';
    let accent2 = '#818cf8';
    let isLight = false;
    let petals = [];

    function init() {
      if (document.getElementById('v2-dynamic-backdrop')) return;
      const wrap = document.createElement('div');
      wrap.id = 'v2-dynamic-backdrop';
      canvas = document.createElement('canvas');
      wrap.appendChild(canvas);
      document.body.prepend(wrap);
      ctx = canvas.getContext('2d');
      resize();
      window.addEventListener('resize', resize);
      petals = Array.from({ length: 24 }, () => ({
        x: Math.random(),
        y: Math.random(),
        r: 4 + Math.random() * 6,
        vy: 0.00025 + Math.random() * 0.00045,
        vx: -0.00018 + Math.random() * 0.00036,
        rot: Math.random() * Math.PI * 2,
      }));
      loop(0);
    }

    function resize() {
      if (!canvas) return;
      const dpr = Math.min(window.devicePixelRatio || 1, 1.25);
      canvas.width = Math.max(300, Math.floor(window.innerWidth * dpr * 0.45));
      canvas.height = Math.max(180, Math.floor(window.innerHeight * dpr * 0.45));
    }

    function configure(themeObj) {
      effect = themeObj.backdrop || 'aurora_dual';
      accent1 = themeObj.accent1 || '#38bdf8';
      accent2 = themeObj.accent2 || '#818cf8';
      isLight = !!themeObj.light;
    }

    function hexToRgba(hex, alpha) {
      const clean = String(hex || '#38bdf8').replace('#', '');
      const n = parseInt(clean.length === 3 ? clean.replace(/(.)/g, '$1$1') : clean, 16);
      const r = (n >> 16) & 255;
      const g = (n >> 8) & 255;
      const b = n & 255;
      return `rgba(${r},${g},${b},${alpha})`;
    }

    function drawOrb(w, h, cx, cy, rad, color, alpha) {
      const g = ctx.createRadialGradient(cx, cy, 0, cx, cy, rad);
      g.addColorStop(0, hexToRgba(color, alpha));
      g.addColorStop(1, hexToRgba(color, 0));
      ctx.fillStyle = g;
      ctx.fillRect(0, 0, w, h);
    }

    let lastFrameTs = 0;
    function loop(ts) {
      rafId = requestAnimationFrame(loop);
      if (!ctx || !canvas || document.hidden) return;
      // 极光慢速氛围限流至 20fps，避免高刷屏与上层毛玻璃合成器高频重绘掉帧
      if (lastFrameTs && ts - lastFrameTs < 50) return;
      lastFrameTs = ts;
      if (document.body.classList.contains('solis-v2-low-spec') || document.body.classList.contains('solis-v2-oled') || effect === 'oled_pure') return;
      // 播放器、详情页全屏剧照或首页全屏大屏完全覆盖背景时自动休眠 Canvas，省掉 80%+ 无效高斯模糊重算
      const playerView = document.getElementById('view-player');
      if (playerView && playerView.classList.contains('active')) return;
      const detailView = document.getElementById('view-detail');
      if (detailView && detailView.classList.contains('active')) return;
      const homeView = document.getElementById('view-home');
      if (homeView && homeView.classList.contains('active') && document.body.classList.contains('v2-home-hero-immersive') && !document.body.classList.contains('v2-home-scrolled')) return;

      const w = canvas.width;
      const h = canvas.height;
      const t = ts * 0.00045;
      ctx.clearRect(0, 0, w, h);

      const baseAlpha = isLight ? 0.20 : 0.24;

      if (effect === 'aurora_dual' || effect === 'nebula_prism' || effect === 'sunlight_mist') {
        drawOrb(w, h, w * (0.22 + 0.14 * Math.sin(t)), h * (0.26 + 0.12 * Math.cos(t * 0.8)), Math.max(w, h) * 0.55, accent1, baseAlpha);
        drawOrb(w, h, w * (0.78 + 0.12 * Math.cos(t * 0.9)), h * (0.72 + 0.14 * Math.sin(t * 0.7)), Math.max(w, h) * 0.52, accent2, baseAlpha * 0.9);
      } else if (effect === 'deep_ocean' || effect === 'mint_ripple') {
        drawOrb(w, h, w * 0.5, h * 0.18, w * 0.6, accent1, baseAlpha * 0.9);
        ctx.strokeStyle = hexToRgba(accent1, isLight ? 0.16 : 0.14);
        ctx.lineWidth = 1.5;
        for (let i = 0; i < 4; i++) {
          ctx.beginPath();
          const yBase = h * (0.45 + i * 0.13);
          for (let x = 0; x <= w; x += 24) {
            const y = yBase + Math.sin(x * 0.008 + t * (1.4 + i * 0.25) + i) * (14 + i * 4);
            if (x === 0) ctx.moveTo(x, y);
            else ctx.lineTo(x, y);
          }
          ctx.stroke();
        }
      } else if (effect === 'cyber_grid') {
        drawOrb(w, h, w * 0.2, h * 0.2, w * 0.48, accent1, 0.22);
        drawOrb(w, h, w * 0.82, h * 0.8, w * 0.5, accent2, 0.22);
        ctx.strokeStyle = hexToRgba(accent1, 0.11);
        ctx.lineWidth = 1;
        const step = 44;
        const offset = (ts * 0.025) % step;
        for (let x = 0; x < w; x += step) {
          ctx.beginPath();
          ctx.moveTo(x, 0);
          ctx.lineTo(x, h);
          ctx.stroke();
        }
        for (let y = offset; y < h; y += step) {
          ctx.beginPath();
          ctx.moveTo(0, y);
          ctx.lineTo(w, y);
          ctx.stroke();
        }
      } else if (effect === 'cinema_spotlight') {
        drawOrb(w, h, w * (0.3 + 0.2 * Math.sin(t * 0.8)), 0, Math.max(w, h) * 0.65, accent1, 0.25);
        drawOrb(w, h, w * (0.7 - 0.2 * Math.cos(t * 0.7)), h, Math.max(w, h) * 0.55, accent2, 0.20);
      } else if (effect === 'sakura_petals') {
        drawOrb(w, h, w * 0.25, h * 0.2, w * 0.5, accent1, 0.14);
        drawOrb(w, h, w * 0.8, h * 0.8, w * 0.5, accent2, 0.14);
        for (const p of petals) {
          p.y += p.vy;
          p.x += p.vx + Math.sin(t * 2 + p.rot) * 0.00018;
          p.rot += 0.012;
          if (p.y > 1.05) { p.y = -0.05; p.x = Math.random(); }
          if (p.x < -0.05) p.x = 1.05;
          if (p.x > 1.05) p.x = -0.05;
          ctx.save();
          ctx.translate(p.x * w, p.y * h);
          ctx.rotate(p.rot);
          ctx.fillStyle = hexToRgba(accent1, 0.28);
          ctx.beginPath();
          ctx.ellipse(0, 0, p.r, p.r * 0.52, 0, 0, Math.PI * 2);
          ctx.fill();
          ctx.restore();
        }
      } else {
        drawOrb(w, h, w * (0.32 + 0.1 * Math.sin(t)), h * 0.28, w * 0.55, accent1, baseAlpha);
        drawOrb(w, h, w * 0.76, h * 0.76, w * 0.5, accent2, baseAlpha * 0.85);
      }
    }

    return { init, configure };
  })();

  /* ==================== 2. 全局视觉偏好应用（默认启用 V2 曜石黑，即开即变） ==================== */
  function applyV2VisualPrefs() {
    const themeObj = getCurrentThemeObj();
    if (!localStorage.getItem(LS.theme)) {
      localStorage.setItem(LS.theme, themeObj.id);
    }
    const lowSpecOn = localStorage.getItem(LS.lowSpec) === '1';
    const glassOn = !lowSpecOn && localStorage.getItem(LS.glass) !== '0';
    const rawBlur = localStorage.getItem(LS.blur);
    const blurPx = Math.max(0, Math.min(40, rawBlur === null ? 16 : Number(rawBlur)));
    const effectiveBlur = glassOn ? blurPx : 0;
    const frostRatio = Number((effectiveBlur / 40).toFixed(3));
    const oledOn = localStorage.getItem(LS.oled) === '1' || themeObj.id === 'amoled_void';
    const entrance = lowSpecOn ? 'none' : (localStorage.getItem(LS.entrance) || themeObj.defaultEntrance || 'star_ring');
    const entranceMs = Math.max(240, Math.min(960, Number(localStorage.getItem(LS.entranceMs) || 520)));
    const trendingMode = localStorage.getItem(LS.trendingMode) || '3d';

    document.documentElement.dataset.v2Theme = themeObj.id;
    document.documentElement.dataset.v2Light = themeObj.light ? '1' : '0';
    document.documentElement.dataset.theme = themeObj.light ? 'light' : 'dark';
    document.documentElement.dataset.v2Transition = lowSpecOn ? 'none' : (localStorage.getItem(LS.transition) || themeObj.pageTransition || 'slide_fade');
    document.documentElement.dataset.v2Entrance = entrance;
    document.documentElement.dataset.v2TrendingMode = trendingMode;

    document.body.classList.toggle('solis-v2-low-spec', lowSpecOn);
    document.body.classList.toggle('solis-v2-glass', glassOn);
    document.body.classList.toggle('solis-v2-oled', oledOn);
    document.documentElement.style.setProperty('--v2-blur', `${effectiveBlur}px`);
    document.documentElement.style.setProperty('--v2-blur-soft', `${Math.round(effectiveBlur * 0.65)}px`);
    document.documentElement.style.setProperty('--v2-glass-frost', String(frostRatio));
    document.documentElement.style.setProperty('--v2-entrance-ms', `${entranceMs}ms`);

    const savedFontPx = Number(localStorage.getItem('solis_v2_font_px') || 14);
    const clampedFontPx = savedFontPx >= 12 && savedFontPx <= 22 ? savedFontPx : 14;
    const fontScale = clampedFontPx >= 18 ? 1.18 : clampedFontPx >= 16 ? 1.08 : 1;
    document.documentElement.style.fontSize = `${clampedFontPx}px`;
    document.documentElement.style.setProperty('--v2-font-scale', String(fontScale));

    const savedCols = Number(localStorage.getItem('solis_v2_cols') || 0);
    const posterGrid = document.getElementById('home-poster-grid');
    if (posterGrid) {
      posterGrid.style.gridTemplateColumns = savedCols > 0 ? `repeat(${savedCols}, minmax(0, 1fr))` : '';
    }

    syncImmersiveHomeHeroClass();

    BackdropEngine.init();
    BackdropEngine.configure(themeObj);
    updateSettingsTelemetry();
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

  /* ==================== 3. 页面切换转场动效 + 起播光环过渡 ==================== */
  let lastActiveViewId = '';

  function showLaunchOverlayIfNeeded(isPreview = false) {
    const themeObj = getCurrentThemeObj();
    let overlay = document.getElementById('v2-launch-overlay');
    if (!overlay) {
      overlay = document.createElement('div');
      overlay.id = 'v2-launch-overlay';
      overlay.className = 'v2-launch-overlay';
      overlay.innerHTML = `
        <div class="v2-launch-stage">
          <div class="v2-launch-beam"></div>
          <div class="v2-launch-ring-2"></div>
          <div class="v2-launch-ring"></div>
          <div class="v2-launch-core"></div>
        </div>
        <div id="v2-launch-text" class="v2-launch-text"></div>
      `;
      document.body.appendChild(overlay);
    }
    const label = overlay.querySelector('#v2-launch-text');
    const savedEff = localStorage.getItem(LS.launchEffect) || 'follow_theme';
    const pickedEff = savedEff === 'follow_theme' ? null : LAUNCH_EFFECTS.find((x) => x.id === savedEff);
    const effId = pickedEff ? pickedEff.id : (themeObj.launchEffect || 'aurora_rings');
    const effLabel = pickedEff ? pickedEff.label : (themeObj.launchLabel || '极光星环');
    overlay.dataset.launchEffect = effId;
    if (label) {
      label.textContent = isPreview ? `预览起播特效 · ${effLabel}` : `${effLabel} · 正在进入影院`;
    }
    overlay.classList.remove('show');
    void overlay.offsetWidth;
    overlay.classList.add('show');
    clearTimeout(overlay._timer);
    overlay._timer = setTimeout(() => overlay.classList.remove('show'), isPreview ? 1150 : 950);
  }

  function syncImmersiveHomeHeroClass() {
    const viewHome = document.getElementById('view-home');
    const hero = document.getElementById('home-hero-carousel');
    const isHomeActive = !!(viewHome && viewHome.classList.contains('active'));
      const immersiveOn = localStorage.getItem(LS.immersiveHome) !== '0';
    if (hero) hero.classList.toggle('v2-hero-disabled', !immersiveOn);
    const hasHero = !!(immersiveOn && hero && !hero.classList.contains('hidden') && hero.children.length > 0);
    document.body.classList.toggle('v2-on-home', isHomeActive);
    document.body.classList.toggle('v2-home-hero-immersive', isHomeActive && hasHero);
  }

  let prevNonSettingsViewId = 'view-home';

  const TX_CLASSES = ['v2-tx-slide_fade', 'v2-tx-scale_bloom', 'v2-tx-cyber_snap', 'v2-tx-editorial_dissolve', 'v2-tx-none'];

  function playViewTransition(targetEl, txOverride) {
    if (!targetEl) return;
    const tx = txOverride || document.documentElement.dataset.v2Transition || 'slide_fade';
    const animTargets = targetEl.id === 'view-home'
      ? [targetEl.querySelector('.v2-fullbleed-hero'), targetEl.querySelector('#home-poster-grid')].filter(Boolean)
      : [targetEl];
    if (!animTargets.length) animTargets.push(targetEl);

    animTargets.forEach((el) => {
      el.classList.remove(...TX_CLASSES);
      if (tx === 'none') {
        el.classList.add('v2-tx-none');
        return;
      }
      void el.offsetWidth;
      el.classList.add(`v2-tx-${tx}`);
      const onEnd = () => {
        el.classList.remove(...TX_CLASSES);
        el.removeEventListener('animationend', onEnd);
      };
      el.addEventListener('animationend', onEnd, { once: true });
    });
  }

  function handleViewActivation(activeEl) {
    if (!activeEl || activeEl.id === lastActiveViewId) return;
    if (activeEl.id !== 'view-settings') {
      prevNonSettingsViewId = activeEl.id;
    }
    lastActiveViewId = activeEl.id;
    playViewTransition(activeEl);

    syncImmersiveHomeHeroClass();

    // 确保所有二级/三级页面（非首页、非全屏播放器）稳定显示顶部箭头返回按钮
    const backBar = document.getElementById('global-nav-back-bar');
    if (backBar) {
      const showBack = activeEl.id !== 'view-home' && activeEl.id !== 'view-player';
      backBar.classList.toggle('hidden', !showBack);
    }

    if (activeEl.id === 'view-player') {
      showLaunchOverlayIfNeeded();
      mountPlayerDrawerButton();
    } else if (activeEl.id === 'view-detail') {
      enhanceDetailEpisodeThumbs();
    } else if (activeEl.id === 'view-settings') {
      mountV2SettingsHub();
      mountLiveScopeTabInSettings();
      updateSettingsTelemetry();
    } else if (activeEl.id === 'view-home') {
      renderContinueWatchingShelf();
      animatePosterCards(document.getElementById('home-poster-grid'));
    } else if (activeEl.id === 'view-live') {
      mountLivePreviewStage();
    } else if (activeEl.id === 'view-search') {
      mountSearchHotBar();
    } else if (activeEl.id === 'view-discover') {
      renderDiscoverView();
    }
  }

  function observeViews() {
    const stage = document.getElementById('main-stage');
    if (!stage) return;
    // 仅监听顶层 .view 节点的 class 变化（绝不使用 subtree: true），彻底杜绝子元素改 class 引发死循环
    const mo = new MutationObserver(() => {
      const active = stage.querySelector(':scope > .view.active');
      if (active) handleViewActivation(active);
    });
    stage.querySelectorAll(':scope > .view').forEach((v) => {
      mo.observe(v, { attributes: true, attributeFilter: ['class'] });
    });
    // 同时监听后续动态插入的顶层视图（如 #view-discover）
    new MutationObserver((muts) => {
      for (const m of muts) {
        m.addedNodes.forEach((n) => {
          if (n.nodeType === 1 && n.classList && n.classList.contains('view')) {
            mo.observe(n, { attributes: true, attributeFilter: ['class'] });
          }
        });
      }
    }).observe(stage, { childList: true });
    const initial = stage.querySelector(':scope > .view.active');
    if (initial) handleViewActivation(initial);
  }

  /* ==================== 4. 5 分区液态玻璃设置中心（外观 / 播放 / 片源 / 网盘与媒体库 / 系统） ==================== */
  const SETTINGS_TABS = [
    { id: 'appearance', icon: '🎨', label: '外观与动效', panes: [] },
    { id: 'playback', icon: '🎬', label: '播放与超分', panes: ['playback'] },
    { id: 'sources', icon: '📡', label: '片源管理', panes: ['sources'] },
    { id: 'drives', icon: '☁️', label: '网盘与媒体库', panes: ['drives'] },
    { id: 'system', icon: '⚙️', label: '系统与维护', panes: ['runtimes', 'tools', 'about'] },
  ];

  function updateSettingsTelemetry() {
    const themeObj = getCurrentThemeObj();
    const elTheme = document.getElementById('v2-tel-theme');
    if (elTheme) elTheme.textContent = themeObj.name;
    const elEngine = document.getElementById('v2-tel-engine');
    const pillText = document.getElementById('engine-pill-text');
    if (elEngine && pillText) elEngine.textContent = pillText.textContent.trim() || 'libmpv 就绪';
    const elVer = document.getElementById('v2-tel-ver');
    const verSpan = document.querySelector('.solis-version-text');
    if (elVer && verSpan) elVer.textContent = verSpan.textContent.trim() || 'v2.0';
  }

  function switchSettingsTab(tabId) {
    const target = SETTINGS_TABS.find((t) => t.id === tabId) || SETTINGS_TABS[0];
    localStorage.setItem(LS.settingsTab, target.id);
    document.body.classList.add('solis-v2-settings-active');

    document.querySelectorAll('.v2-settings-tab').forEach((btn) => {
      btn.classList.toggle('active', btn.dataset.v2SettingsTab === target.id);
    });

    const studioBox = document.getElementById('v2-appearance-studio-box');
    if (studioBox) studioBox.style.display = target.id === 'appearance' ? 'flex' : 'none';

    const playQuickBox = document.getElementById('v2-playback-quick-box');
    if (playQuickBox) playQuickBox.style.display = target.id === 'playback' ? 'flex' : 'none';

    const srcQuickBox = document.getElementById('v2-sources-quick-box');
    if (srcQuickBox) srcQuickBox.style.display = target.id === 'drives' ? 'flex' : 'none';

    const tmdbSlot = document.getElementById('v2-tmdb-settings-slot');
    if (tmdbSlot) {
      tmdbSlot.style.display = target.id === 'appearance' ? 'block' : 'none';
      if (target.id === 'appearance' && typeof window.mountDesktopTmdbSettingsCard === 'function') {
        window.mountDesktopTmdbSettingsCard();
      }
    }

    document.querySelectorAll('#view-settings .settings-pane').forEach((pane) => {
      const name = pane.getAttribute('data-settings-pane');
      const show = target.panes.includes(name);
      pane.classList.toggle('v2-pane-shown', show);
      pane.classList.toggle('active', show);
    });
  }

  function renderAppearanceStudioInner() {
    const box = document.getElementById('v2-appearance-studio-box');
    if (!box) return;
    const cat = getCatalog();
    const curTheme = getCurrentThemeObj().id;
    const lowSpecOn = localStorage.getItem(LS.lowSpec) === '1';
    const glassOn = localStorage.getItem(LS.glass) !== '0';
    const rawBlurPref = localStorage.getItem(LS.blur);
    const blurPx = Math.max(0, Math.min(40, rawBlurPref === null ? 16 : Number(rawBlurPref)));
    const oledOn = localStorage.getItem(LS.oled) === '1';
    const curEntrance = localStorage.getItem(LS.entrance) || 'star_ring';
    const entranceMs = Number(localStorage.getItem(LS.entranceMs) || 520);
    const trendingMode = localStorage.getItem(LS.trendingMode) || '3d';
    const curLaunchEffect = localStorage.getItem(LS.launchEffect) || 'follow_theme';
    const immersiveHomeOn = localStorage.getItem(LS.immersiveHome) !== '0';

    box.innerHTML = `
      <div class="v2-studio-sec-title">
        <span>✨ 全维度动态影院主题（6 深色 + 4 浅色 · 即时联动动态背景与转场）</span>
        <span class="v2-studio-sec-sub">点击色卡立即切换</span>
      </div>
      <div class="v2-theme-grid">
        ${cat.themes
          .map(
            (t) => `
          <button type="button" class="v2-theme-orb-card ${t.id === curTheme ? 'active' : ''}" data-pick-theme="${esc(t.id)}">
            <div class="v2-theme-orb-top">
              <span class="v2-theme-orb-ball" style="background:${t.swatch}"></span>
              <span class="v2-theme-orb-badge">${t.light ? '浅色' : '深色'}</span>
            </div>
            <div class="v2-theme-orb-name">${esc(t.name)}</div>
            <div class="v2-theme-orb-tag">${esc(t.tag)}</div>
          </button>`
          )
          .join('')}
      </div>

      <div class="v2-control-grid">
        <div class="v2-control-box">
          <div>
            <strong>沉浸式首页轮播</strong>
            <small>首页顶部显示 Hero 轮播大卡与热播推荐条</small>
          </div>
          <button type="button" class="v2-pill-btn ${immersiveHomeOn ? 'active' : ''}" id="v2-toggle-immersive-home">${immersiveHomeOn ? '已开启' : '已关闭'}</button>
        </div>
        <div class="v2-control-box">
          <div>
            <strong>液态玻璃折射材质</strong>
            <small>开启悬浮侧栏、卡片与抽屉的镜面高光通透效果</small>
          </div>
          <button type="button" class="v2-pill-btn ${glassOn ? 'active' : ''}" id="v2-toggle-glass">${glassOn ? '已开启' : '已关闭'}</button>
        </div>

        <div class="v2-control-box">
          <div>
            <strong>OLED 纯黑视界模式</strong>
            <small>关闭动态极光粒子，呈现极致深黑高对比观感</small>
          </div>
          <button type="button" class="v2-pill-btn ${oledOn ? 'active' : ''}" id="v2-toggle-oled">${oledOn ? '已开启' : '已关闭'}</button>
        </div>

        <div class="v2-control-box">
          <div>
            <strong>低配流畅模式（防掉帧）</strong>
            <small>一键关闭动态背景、全局毛玻璃与高频入场动效，老电脑/核显满帧运行</small>
          </div>
          <button type="button" class="v2-pill-btn ${lowSpecOn ? 'active' : ''}" id="v2-toggle-low-spec">${lowSpecOn ? '已开启' : '已关闭'}</button>
        </div>

        <div class="v2-control-box">
          <div style="flex:1;">
            <strong>玻璃磨砂强度：<span id="v2-blur-val">${blurPx}px</span></strong>
            <input type="range" min="0" max="40" value="${blurPx}" id="v2-blur-slider" style="width:100%;margin-top:6px;accent-color:var(--v2-accent-1);" />
          </div>
        </div>
      </div>

      <div class="v2-studio-sec-title">
        <span>🎞️ 海报错峰入场动效（6 种风格 · 动效时长 <span id="v2-ems-val">${entranceMs}ms</span>）</span>
      </div>
      <div class="v2-chip-row">
        ${cat.entranceStyles
          .map(
            (st) => `
          <button type="button" class="v2-pill-btn ${st.id === curEntrance ? 'active' : ''}" data-pick-entrance="${esc(st.id)}" title="${esc(st.desc)}">${esc(st.label)}</button>`
          )
          .join('')}
      </div>
      <div id="v2-entrance-preview-strip" class="v2-entrance-preview-strip">
        ${['01', '02', '03', '04', '05'].map((n, i) => `<div class="poster-card v2-entrance-preview-card" style="--card-idx:${i}"><span>${n}</span></div>`).join('')}
      </div>
      <input type="range" min="240" max="960" step="20" value="${entranceMs}" id="v2-ems-slider" style="width:100%;accent-color:var(--v2-accent-1);" />

      <div class="v2-studio-sec-title">
        <span>🎬 起播加载特效（跟随主题 + 8 款手选特效）</span>
      </div>
      <div class="v2-chip-row">
        ${LAUNCH_EFFECTS.map(
          (eff) => `<button type="button" class="v2-pill-btn ${eff.id === curLaunchEffect ? 'active' : ''}" data-pick-launch="${esc(eff.id)}">${esc(eff.label)}</button>`
        ).join('')}
      </div>
      <div class="v2-control-grid">
        <div class="v2-control-box">
          <div>
            <strong>全局字号缩放</strong>
            <small>与手机端 2.0 一致的三档清晰字号</small>
          </div>
          <div class="v2-chip-row">
            ${[14, 16, 18].map((px) => `<button type="button" class="v2-pill-btn ${Number(localStorage.getItem('solis_v2_font_px') || 14) === px ? 'active' : ''}" data-font-px="${px}">${px === 14 ? '标准' : px === 16 ? '舒适' : '大字'}</button>`).join('')}
          </div>
        </div>

        <div class="v2-control-box">
          <div>
            <strong>海报墙每行列数</strong>
            <small>宽屏自由调节单行海报密度</small>
          </div>
          <div class="v2-chip-row">
            ${[0, 5, 6, 7, 8].map((col) => `<button type="button" class="v2-pill-btn ${Number(localStorage.getItem('solis_v2_cols') || 0) === col ? 'active' : ''}" data-grid-cols="${col}">${col === 0 ? '自动' : `${col}列`}</button>`).join('')}
          </div>
        </div>

        <div class="v2-control-box v2-control-wide">
          <div>
            <strong>页面过渡特效</strong>
            <small>同步手机端 2.0 切换页面过渡动效（立即生效）</small>
          </div>
          <div class="v2-chip-row">
            ${[
              ['slide_fade', '丝滑推移'],
              ['scale_bloom', '景深绽放'],
              ['cyber_snap', '赛博瞬切'],
              ['editorial_dissolve', '胶片溶入'],
              ['none', '关闭'],
            ]
              .map(
                ([tid, tlbl]) =>
                  `<button type="button" class="v2-pill-btn ${(localStorage.getItem(LS.transition) || getCurrentThemeObj().pageTransition || 'slide_fade') === tid ? 'active' : ''}" data-pick-tx="${tid}">${tlbl}</button>`
              )
              .join('')}
          </div>
        </div>
      </div>
    `;

    box.querySelector('#v2-toggle-immersive-home')?.addEventListener('click', () => {
      const next = localStorage.getItem(LS.immersiveHome) === '0' ? '1' : '0';
      localStorage.setItem(LS.immersiveHome, next);
      syncImmersiveHomeHeroClass();
      renderAppearanceStudioInner();
    });

    box.querySelectorAll('[data-pick-launch]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const eff = btn.dataset.pickLaunch || 'follow_theme';
        localStorage.setItem(LS.launchEffect, eff);
        renderAppearanceStudioInner();
        showLaunchOverlayIfNeeded(true);
      });
    });
    box.querySelectorAll('[data-pick-tx]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const tx = btn.dataset.pickTx || 'slide_fade';
        localStorage.setItem(LS.transition, tx);
        document.documentElement.dataset.v2Transition = tx;
        renderAppearanceStudioInner();
        // 点击后立即在当前设置视图预览所选页面过渡特效
        const settingsView = document.getElementById('view-settings');
        if (settingsView && tx !== 'none') {
          playViewTransition(settingsView, tx);
        }
      });
    });

    box.querySelectorAll('[data-pick-theme]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const id = btn.dataset.pickTheme;
        localStorage.setItem(LS.theme, id);
        if (id !== 'amoled_void') localStorage.setItem(LS.oled, '0');
        applyV2VisualPrefs();
        renderAppearanceStudioInner();
      });
    });

    box.querySelector('#v2-toggle-glass')?.addEventListener('click', () => {
      const next = localStorage.getItem(LS.glass) === '0' ? '1' : '0';
      localStorage.setItem(LS.glass, next);
      applyV2VisualPrefs();
      renderAppearanceStudioInner();
    });

    box.querySelector('#v2-toggle-low-spec')?.addEventListener('click', () => {
      const next = localStorage.getItem(LS.lowSpec) === '1' ? '0' : '1';
      localStorage.setItem(LS.lowSpec, next);
      applyV2VisualPrefs();
      renderAppearanceStudioInner();
    });

    box.querySelector('#v2-toggle-oled')?.addEventListener('click', () => {
      const next = localStorage.getItem(LS.oled) === '1' ? '0' : '1';
      localStorage.setItem(LS.oled, next);
      applyV2VisualPrefs();
      renderAppearanceStudioInner();
    });

    box.querySelector('#v2-blur-slider')?.addEventListener('input', (e) => {
      const v = Number(e.target.value);
      localStorage.setItem(LS.blur, String(v));
      const lbl = box.querySelector('#v2-blur-val');
      if (lbl) lbl.textContent = `${v}px`;
      applyV2VisualPrefs();
    });

    box.querySelectorAll('[data-pick-entrance]').forEach((btn) => {
      btn.addEventListener('click', () => {
        localStorage.setItem(LS.entrance, btn.dataset.pickEntrance);
        applyV2VisualPrefs();
        renderAppearanceStudioInner();
        animatePosterCards(document.getElementById('v2-entrance-preview-strip'), true);
        animatePosterCards(document.getElementById('home-poster-grid'), true);
      });
    });

    box.querySelector('#v2-ems-slider')?.addEventListener('input', (e) => {
      const v = Number(e.target.value);
      localStorage.setItem(LS.entranceMs, String(v));
      const lbl = box.querySelector('#v2-ems-val');
      if (lbl) lbl.textContent = `${v}ms`;
      applyV2VisualPrefs();
      animatePosterCards(document.getElementById('v2-entrance-preview-strip'), true);
    });

    box.querySelectorAll('[data-font-px]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const px = Number(btn.dataset.fontPx);
        localStorage.setItem('solis_v2_font_px', String(px));
        applyV2VisualPrefs();
        renderAppearanceStudioInner();
      });
    });

    box.querySelectorAll('[data-grid-cols]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const col = Number(btn.dataset.gridCols);
        localStorage.setItem('solis_v2_cols', String(col));
        const grid = document.getElementById('home-poster-grid');
        if (grid) {
          grid.style.gridTemplateColumns = col > 0 ? `repeat(${col}, minmax(0, 1fr))` : '';
        }
        renderAppearanceStudioInner();
      });
    });
  }

  function mountV2SettingsHub() {
    const view = document.getElementById('view-settings');
    if (!view) return;
    document.body.classList.add('solis-v2-settings-active');

    if (!document.getElementById('v2-settings-shell')) {
      const shell = document.createElement('div');
      shell.id = 'v2-settings-shell';
      shell.className = 'v2-settings-shell';
      shell.innerHTML = `
        <div class="v2-settings-hero">
          <div>
            <h2 class="v2-settings-hero-title">SolisReel 曜影 2.0 设置中心</h2>
            <p class="v2-settings-hero-sub">5 分区严格分类液态玻璃工作台 · 所有更改实时生效</p>
          </div>
          <div class="v2-telemetry-row">
            <span class="v2-telemetry-pill"><span class="v2-telemetry-dot"></span>主题：<span id="v2-tel-theme">曜石黑</span></span>
            <span class="v2-telemetry-pill"><span class="v2-telemetry-dot"></span>引擎：<span id="v2-tel-engine">libmpv</span></span>
            <span class="v2-telemetry-pill"><span class="v2-telemetry-dot"></span>版本：<span id="v2-tel-ver">v2.0</span></span>
            <button type="button" id="v2-btn-quick-clear-cache" class="v2-pill-btn" title="清理图片与临时缓存（保留片源、收藏与观看历史）">🧹 清理缓存</button>
          </div>
        </div>

        <div class="v2-settings-tabs" role="tablist">
          ${SETTINGS_TABS.map(
            (t) => `<button type="button" class="v2-settings-tab" data-v2-settings-tab="${t.id}"><span>${t.icon}</span><span>${t.label}</span></button>`
          ).join('')}
        </div>

        <div id="v2-appearance-studio-box" class="v2-studio-card"></div>
        <div id="v2-playback-quick-box" class="v2-studio-card" style="display:none;">
          <div class="v2-studio-sec-title">
            <span>🚀 Anime4K / FSRCNNX 实时超分着色器预设</span>
            <span class="v2-studio-sec-sub">需要已安装 GLSL 超分插件</span>
          </div>
          <div class="v2-chip-row">
            <button type="button" class="v2-pill-btn" data-shader="off">关闭超分</button>
            <button type="button" class="v2-pill-btn" data-shader="anime4k_a">Anime4K Mode A (锐利动漫)</button>
            <button type="button" class="v2-pill-btn" data-shader="anime4k_b">Anime4K Mode B (柔化降噪)</button>
            <button type="button" class="v2-pill-btn" data-shader="fsrcnnx">FSRCNNX x2 (电影写实)</button>
          </div>
        </div>
        <div id="v2-sources-quick-box" class="v2-studio-card v2-studio-card-compact" style="display:none;">
          <div class="v2-studio-sec-title">
            <span>🌐 私人媒体库与五大网盘快捷接入</span>
            <span class="v2-studio-sec-sub">与手机端 2.0 同步 · 点击一键挂载或授权</span>
          </div>
          <div class="v2-chip-row">
            <button type="button" class="v2-pill-btn" data-v2-emby-quick="emby">🎬 Emby</button>
            <button type="button" class="v2-pill-btn" data-v2-emby-quick="jellyfin">🧊 Jellyfin</button>
            <button type="button" class="v2-pill-btn" data-v2-emby-quick="plex">🟡 Plex</button>
            <button type="button" class="v2-pill-btn" data-v2-emby-quick="webdav">☁️ WebDAV</button>
            <button type="button" class="v2-pill-btn" data-v2-drive-quick="1">🔑 网盘扫码与 Cookie 授权</button>
          </div>
        </div>
        <div id="v2-tmdb-settings-slot" style="display:none;"></div>
      `;
      view.prepend(shell);

      const backBtn = shell.querySelector('#v2-settings-back-btn');
      if (backBtn) {
        backBtn.addEventListener('click', () => {
          const targetNav = (prevNonSettingsViewId || 'view-home').replace(/^view-/, '');
          const navBtn = document.querySelector(`#sidebar .nav-item[data-view="${targetNav}"], #sidebar .nav-item[data-view="home"]`);
          if (navBtn) {
            navBtn.click();
          } else {
            document.querySelectorAll('#main-stage > .view').forEach((v) => v.classList.toggle('active', v.id === 'view-home'));
            syncImmersiveHomeHeroClass();
          }
        });
      }

      const quickClearBtn = shell.querySelector('#v2-btn-quick-clear-cache');
      if (quickClearBtn) {
        quickClearBtn.addEventListener('click', async () => {
          if (quickClearBtn.disabled) return;
          const oldText = quickClearBtn.textContent;
          quickClearBtn.disabled = true;
          quickClearBtn.textContent = '🧹 清理中...';
          try {
            const res = await tauriInvoke('clear_app_caches');
            const mb = ((res?.freed_bytes || 0) / (1024 * 1024)).toFixed(2);
            const msg = `已清理 ${res?.deleted_files || 0} 个缓存文件，释放 ${mb} MB`;
            if (typeof window.showToast === 'function') window.showToast(msg, 3500);
            else {
              quickClearBtn.textContent = `✅ 已释放 ${mb}MB`;
              setTimeout(() => { quickClearBtn.textContent = oldText; }, 2400);
            }
          } catch (err) {
            if (typeof window.showToast === 'function') window.showToast(`清理缓存失败: ${err}`, 3500);
          } finally {
            quickClearBtn.disabled = false;
            if (quickClearBtn.textContent === '🧹 清理中...') {
              quickClearBtn.textContent = oldText;
            }
          }
        });
      }

      shell.querySelectorAll('.v2-settings-tab').forEach((btn) => {
        btn.addEventListener('click', () => switchSettingsTab(btn.dataset.v2SettingsTab));
      });
      shell.querySelectorAll('[data-shader]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const preset = btn.dataset.shader;
          tauriInvoke('player_set_shader_preset', { preset })
            .then(() => {
              shell.querySelectorAll('[data-shader]').forEach((b) => b.classList.toggle('active', b === btn));
            })
            .catch(() => { cwRenderPending = false; });
        });
      });
      shell.querySelectorAll('[data-v2-emby-quick]').forEach((btn) => {
        btn.addEventListener('click', () => {
          const kind = btn.dataset.v2EmbyQuick;
          const openBtn = document.getElementById('btn-open-media-server-modal') || document.getElementById('btn-open-emby-modal');
          if (openBtn) openBtn.click();
          setTimeout(() => {
            const sel = document.getElementById('ms-kind-select') || document.getElementById('emby-kind-select');
            if (sel) {
              sel.value = kind;
              sel.dispatchEvent(new Event('change', { bubbles: true }));
            }
            const pill = document.querySelector(`#v2-ms-kind-pills [data-ms-kind="${kind}"]`);
            if (pill) pill.click();
          }, 80);
        });
      });
      shell.querySelector('[data-v2-drive-quick]')?.addEventListener('click', () => {
        const listEl = document.getElementById('drive-accounts-list');
        if (listEl) {
          listEl.scrollIntoView({ behavior: 'smooth', block: 'center' });
          const firstAction = listEl.querySelector('button');
          if (firstAction) {
            firstAction.focus({ preventScroll: true });
          }
          return;
        }
        const driveBtn = document.getElementById('btn-open-drive-modal') || document.getElementById('btn-open-quark-login');
        if (driveBtn) driveBtn.click();
      });
    }

    renderAppearanceStudioInner();
    updateSettingsTelemetry();
    const savedTab = localStorage.getItem(LS.settingsTab) || 'appearance';
    switchSettingsTab(savedTab);
  }

  /* ==================== 5. 独立全页面「发现 · 全球厂牌与热榜」 ==================== */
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
    const baseItems = (works || []).map((w) => (typeof w === 'string' ? { title: w, year: '', score: '', poster: '' } : w));
    // 合并同池更多高分片单，避免列表只有 4 条显得空荡
    const cat = getCatalog();
    const extraPool = [];
    (cat.rankings || []).forEach((r) => (r.works || []).forEach((w) => extraPool.push(w)));
    (cat.platforms || []).forEach((p) => (p.works || []).forEach((w) => extraPool.push(w)));
    const seen = new Set(baseItems.map((x) => x.title));
    const items = [...baseItems];
    for (const ex of extraPool) {
      if (items.length >= 18) break;
      if (ex && ex.title && !seen.has(ex.title)) {
        seen.add(ex.title);
        items.push(ex);
      }
    }
    overlay.innerHTML = `
      <div class="v2-drill-panel">
        <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;">
          <div>
            <h2 style="margin:0;font-size:22px;font-weight:900;">${esc(title)}</h2>
            <div style="font-size:12.5px;opacity:0.74;margin-top:4px;">${esc(subtitle)} · 共精选 ${items.length} 部高口碑佳作，点击立即全网搜片</div>
          </div>
          <div style="display:flex;gap:8px;">
            <button type="button" class="v2-pill-btn active" id="v2-drill-search-all">🔍 搜全部「${esc(title)}」</button>
            <button type="button" class="v2-pill-btn" id="v2-drill-close">关闭</button>
          </div>
        </div>
        <div class="v2-drill-works">
          ${items
            .map(
              (it) => `
            <button type="button" class="v2-drill-work-card" data-drill-kw="${esc(it.title)}">
              <div style="position:relative;aspect-ratio:2/3;background:linear-gradient(135deg,var(--v2-accent-1),var(--v2-accent-2));overflow:hidden;">
                <div style="position:absolute;inset:0;display:flex;align-items:center;justify-content:center;padding:10px;text-align:center;font-weight:900;font-size:14px;color:#fff;">${esc(it.title)}</div>
                ${
                  it.poster
                    ? `<img src="${esc(it.poster)}" alt="${esc(it.title)}" loading="lazy" referrerpolicy="no-referrer" style="position:relative;z-index:2;width:100%;height:100%;object-fit:cover;display:block;" onerror="this.style.display='none'" />`
                    : ''
                }
              </div>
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
    overlay.querySelector('#v2-drill-search-all')?.addEventListener('click', () => triggerDesktopSearch(title));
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
    const filteredStudios = activeStudioCat === '全部' ? cat.studios : cat.studios.filter((s) => s.cat === activeStudioCat);

    view.innerHTML = `
      <div class="v2-disc-hero">
        <div>
          <h2>发现 · 全球厂牌与流媒体热榜</h2>
          <p>1:1 对齐手机端 2.0 发现页：6 大流媒体倾斜拼贴、豆瓣高分斜切三联榜与 24 家传奇片厂</p>
        </div>
        <button type="button" class="v2-pill-btn active" id="v2-disc-go-theme">🎨 外观与主题工坊</button>
      </div>

      <div class="v2-disc-sec-head">
        <div class="v2-disc-sec-title"><span class="v2-disc-sec-bar"></span><span>全球流媒体殿堂</span></div>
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
              ${p.works.slice(0, 4).map((w) => `<img src="${esc(w.poster)}" alt="" loading="lazy" referrerpolicy="no-referrer" />`).join('')}
            </div>
          </button>`
          )
          .join('')}
      </div>

      <div class="v2-disc-sec-head">
        <div class="v2-disc-sec-title"><span class="v2-disc-sec-bar"></span><span>豆瓣高分与热门榜单</span></div>
      </div>
      <div class="v2-rankings-grid">
        ${cat.rankings
          .map(
            (r) => `
          <button type="button" class="v2-rank-card" data-rank-id="${esc(r.id)}">
            <div class="v2-rank-info">
              <div class="v2-rank-title"><span>${r.icon}</span><span>${esc(r.title)}</span></div>
              <div class="v2-rank-sub">${esc(r.sub)}</div>
            </div>
            <div class="v2-rank-triptych">
              ${r.works.slice(0, 3).map((w) => `<img src="${esc(w.poster)}" alt="" loading="lazy" referrerpolicy="no-referrer" />`).join('')}
            </div>
          </button>`
          )
          .join('')}
      </div>

      <div class="v2-disc-sec-head">
        <div class="v2-disc-sec-title"><span class="v2-disc-sec-bar"></span><span>全球 24 大传奇影业片厂</span></div>
        <div class="v2-chip-row">
          ${studioCats.map((c) => `<button type="button" class="v2-pill-btn ${c === activeStudioCat ? 'active' : ''}" data-studio-cat="${esc(c)}">${esc(c)}</button>`).join('')}
        </div>
      </div>
      <div class="v2-studios-grid">
        ${filteredStudios
          .map(
            (s) => `
          <button type="button" class="v2-studio-card" data-studio-id="${esc(s.id)}">
            <img src="${esc(s.backdrop)}" alt="${esc(s.name)}" loading="lazy" referrerpolicy="no-referrer" />
            <div class="v2-studio-tint"></div>
            <div class="v2-studio-meta">
              <div class="v2-studio-eng">${esc(s.eng)}</div>
              <div class="v2-studio-name">${esc(s.name)}</div>
              <div class="v2-studio-desc">${esc(s.desc)}</div>
            </div>
          </button>`
          )
          .join('')}
      </div>
    `;

    view.querySelector('#v2-disc-go-theme')?.addEventListener('click', () => {
      localStorage.setItem(LS.settingsTab, 'appearance');
      document.querySelector('.nav-item[data-view="settings"]')?.click();
    });
    view.querySelectorAll('[data-plat-id]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const p = cat.platforms.find((x) => x.id === btn.dataset.platId);
        if (p) openDrillModal(p.logo, p.sub, p.works);
      });
    });
    view.querySelectorAll('[data-rank-id]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const r = cat.rankings.find((x) => x.id === btn.dataset.rankId);
        if (r) openDrillModal(r.title, r.sub, r.works);
      });
    });
    view.querySelectorAll('[data-studio-cat]').forEach((btn) => {
      btn.addEventListener('click', () => {
        activeStudioCat = btn.dataset.studioCat;
        renderDiscoverView();
      });
    });
    view.querySelectorAll('[data-studio-id]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const s = cat.studios.find((x) => x.id === btn.dataset.studioId);
        if (s) openDrillModal(s.name, s.desc, s.works);
      });
    });
  }

  function mountDiscoverNavAndView() {
    const stage = document.getElementById('main-stage');
    if (stage && !document.getElementById('view-discover')) {
      const sec = document.createElement('section');
      sec.id = 'view-discover';
      sec.className = 'view';
      stage.appendChild(sec);
    }
    const navList = document.querySelector('#sidebar .nav-list');
    if (navList && !navList.querySelector('[data-view="discover"]')) {
      const btn = document.createElement('button');
      btn.className = 'nav-item';
      btn.dataset.view = 'discover';
      btn.title = '发现 · 全球厂牌与热榜';
      btn.innerHTML = `
        <svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" stroke-width="1.8">
          <circle cx="12" cy="12" r="9"/>
          <polygon points="16.24 7.76 14.12 14.12 7.76 16.24 9.88 9.88 16.24 7.76"/>
        </svg>
        <span>发现</span>`;
      const homeNav = navList.querySelector('[data-view="home"]');
      if (homeNav && homeNav.nextSibling) navList.insertBefore(btn, homeNav.nextSibling);
      else navList.appendChild(btn);

      btn.addEventListener('click', () => {
        document.querySelectorAll('#sidebar .nav-item').forEach((n) => n.classList.remove('active'));
        btn.classList.add('active');
        document.querySelectorAll('#main-stage > .view').forEach((v) => v.classList.remove('active'));
        const view = document.getElementById('view-discover');
        if (view) {
          view.classList.add('active');
          renderDiscoverView();
        }
      });
    }
  }

  /* ==================== 6. 搜索页 V2 热门胶囊 + 首页 16:9 继续观看 + 错峰入场 ==================== */
  function mountSearchHotBar() {
    const view = document.getElementById('view-search');
    if (!view || document.getElementById('v2-search-hot-bar')) return;
    const cat = getCatalog();
    const bar = document.createElement('div');
    bar.id = 'v2-search-hot-bar';
    bar.className = 'v2-search-hot-bar';
    bar.innerHTML = `
      <span class="v2-search-hot-label">🔥 热门影单：</span>
      ${(cat.hotKeywords || []).map((kw) => `<button type="button" class="v2-pill-btn" data-hot-kw="${esc(kw)}">${esc(kw)}</button>`).join('')}
    `;
    const header = view.querySelector('.search-page-header');
    if (header && header.nextSibling) view.insertBefore(bar, header.nextSibling);
    else view.prepend(bar);
    bar.querySelectorAll('[data-hot-kw]').forEach((btn) => {
      btn.addEventListener('click', () => triggerDesktopSearch(btn.dataset.hotKw));
    });
  }

  function isHomeRecommendTabActive() {
    const catBar = document.getElementById('home-category-bar');
    if (!catBar || catBar.classList.contains('hidden')) return true;
    const activeBtn = catBar.querySelector('.active');
    if (!activeBtn) return true;
    const txt = (activeBtn.textContent || '').trim();
    return txt === '推荐' || txt === '全部' || txt === '首页' || activeBtn.dataset.catId === '' || !activeBtn.dataset.catId;
  }

  let cwStageTimer = null;
  let cwStageIdx = 0;
  let cwStagePaused = false;
  let cwRenderPending = false;
  let cwLastRenderTs = 0;

  function renderContinueWatchingShelf() {
    if (cwStageTimer) {
      clearInterval(cwStageTimer);
      cwStageTimer = null;
    }
    const existing = document.getElementById('v2-continue-wrap');
    if (existing) existing.remove();
    const anchor = document.getElementById('v2-continue-stage-anchor');
    if (anchor) anchor.innerHTML = '';
    return;
  }

  function _unusedLegacyContinueWatchingShelf() {

    const existing = document.getElementById('v2-continue-wrap');
    if (!isHomeRecommendTabActive()) {
      if (cwStageTimer) {
        clearInterval(cwStageTimer);
        cwStageTimer = null;
      }
      if (existing) existing.style.display = 'none';
      return;
    }

    const now = Date.now();
    if (cwRenderPending || (existing && existing.style.display !== 'none' && now - cwLastRenderTs < 1500)) {
      return;
    }
    cwRenderPending = true;
    cwLastRenderTs = now;

    if (cwStageTimer) {
      clearInterval(cwStageTimer);
      cwStageTimer = null;
    }

    tauriInvoke('list_history', { limit: 20 })
      .then((res) => {
        cwRenderPending = false;
        const rawList = Array.isArray(res) ? res : res?.items || res?.history || [];
        // 过滤音乐/榜单记录，仅保留影视续播
        const musicRe = /酷狗|酷我|QQ音乐|网易云|音乐|TOP500|热歌榜|飙升榜|新歌榜|韩国榜|抖音.*榜|电台/i;
        const list = rawList
          .filter((h) => {
            const t = `${h.vod_name || h.title || ''} ${h.source_name || ''} ${h.route_name || ''}`;
            return !h.is_music && !musicRe.test(t);
          })
          .slice(0, 12);

        let wrap = document.getElementById('v2-continue-wrap');
        if (!list.length || !isHomeRecommendTabActive()) {
          if (wrap) wrap.style.display = 'none';
          return;
        }
        if (!wrap) {
          wrap = document.createElement('div');
          wrap.id = 'v2-continue-wrap';
          wrap.className = 'v2-continue-wrap v2-continue-3d-stage';
          if (anchor) {
            anchor.appendChild(wrap);
          } else {
            viewHome.insertBefore(wrap, posterGrid);
          }
        }
        wrap.style.display = 'block';
        cwStageIdx = 0;

        wrap.innerHTML = `
          <div class="v2-continue-head">
            <div class="v2-continue-title"><span class="v2-continue-bar"></span><span>继续观看</span><span class="v2-continue-sub">3D 剧集舞台 · 自动轮播 · 点击卡片立即续播</span></div>
            <div class="v2-continue-nav-group">
              <button type="button" class="v2-cw-nav-btn" data-cw-nav="-1" aria-label="上一部">‹</button>
              <button type="button" class="v2-cw-nav-btn" data-cw-nav="1" aria-label="下一部">›</button>
            </div>
          </div>
          <div class="v2-cw-3d-viewport">
            <div class="v2-cw-3d-track">
              ${list
                .map((h, i) => {
                  const dur = Number(h.duration_secs || h.duration || 0);
                  const pos = Number(h.position_secs || h.position || 0);
                  const pct = dur > 0 ? Math.min(100, Math.max(6, Math.round((pos / dur) * 100))) : 28;
                  const title = h.vod_name || h.title || '继续观看';
                  const ep = h.episode_name || h.remarks || '上次观看到这里';
                  const rawPic = h.vod_pic || h.poster || '';
                  const pic = typeof window.proxyPosterUrl === 'function' ? window.proxyPosterUrl(rawPic, true) : rawPic;
                  return `
                    <button type="button" class="v2-cw-3d-card" data-cw-idx="${i}" data-cw-title="${esc(title)}">
                           <div class="v2-continue-cover">
                        ${pic ? `<img src="${esc(pic)}" alt="${esc(title)}" loading="lazy" referrerpolicy="no-referrer" />` : '<div class="v2-cw-3d-ph">🎬</div>'}
                        <div class="v2-continue-grad"></div>
                        <span class="v2-cw-pct-badge">已看 ${pct}%</span>
                        <div class="v2-continue-track"><div class="v2-continue-fill" style="width:${pct}%"></div></div>
                      </div>
                      <div class="v2-continue-meta">
                        <div class="v2-continue-name ${title.length > 10 ? 'is-marquee' : ''}"><span>${esc(title)}</span></div>
                        <div class="v2-continue-ep ${ep.length > 14 ? 'is-marquee' : ''}"><span>${esc(ep)}</span></div>
                      </div>
                    </button>`;
                })
                .join('')}
            </div>
          </div>
        `;

        const viewport = wrap.querySelector('.v2-cw-3d-viewport');
        const cards = Array.from(wrap.querySelectorAll('.v2-cw-3d-card'));
        const total = cards.length;
        let tiltX = 0;
        let tiltY = 0;
        let dragStartX = null;
        let dragSuppressClickUntil = 0;

        const apply3d = (nextIdx) => {
          if (!total) return;
          cwStageIdx = ((nextIdx % total) + total) % total;
          const vw = (viewport && viewport.clientWidth) || window.innerWidth || 1280;
          // 响应式大宽幅步距：全屏/宽屏下向左右充分铺开（最多同时展开 9 张卡片）
          const step = Math.max(220, Math.min(350, vw * 0.195));
          const maxVisible = vw >= 1360 ? 4 : 3;
          cards.forEach((card, i) => {
            let diff = i - cwStageIdx;
            if (diff > total / 2) diff -= total;
            if (diff < -total / 2) diff += total;
            const abs = Math.abs(diff);
            const visible = abs <= maxVisible;
            const tx = diff * step;
            const tz = -abs * 95;
            const ry = diff * -20 + (diff === 0 ? tiltY : 0);
            const rx = diff === 0 ? tiltX : 0;
            const sc = Math.max(0.66, 1 - abs * 0.105);
            const op = visible ? Math.max(0.32, 1 - abs * 0.18) : 0;
            card.style.transform = `translate3d(calc(-50% + ${tx}px), -50%, ${tz}px) rotateX(${rx}deg) rotateY(${ry}deg) scale(${sc})`;
            card.style.opacity = String(op);
            card.style.zIndex = String(30 - abs);
            card.style.pointerEvents = visible ? 'auto' : 'none';
            card.classList.toggle('is-center', diff === 0);
          });
        };

        apply3d(0);

        if (viewport) {
          // 鼠标实时 3D 视差倾斜 + 跟随光标镜面光斑
          viewport.addEventListener('mousemove', (e) => {
            const rect = viewport.getBoundingClientRect();
            const nx = ((e.clientX - rect.left) / Math.max(1, rect.width) - 0.5) * 2;
            const ny = ((e.clientY - rect.top) / Math.max(1, rect.height) - 0.5) * 2;
            tiltY = nx * 8;
            tiltX = -ny * 6;
            const centerCard = cards[cwStageIdx];
            if (centerCard) {
              const cr = centerCard.getBoundingClientRect();
              const mx = ((e.clientX - cr.left) / Math.max(1, cr.width)) * 100;
              const my = ((e.clientY - cr.top) / Math.max(1, cr.height)) * 100;
              centerCard.style.setProperty('--mx', `${mx.toFixed(1)}%`);
              centerCard.style.setProperty('--my', `${my.toFixed(1)}%`);
              centerCard.style.transform = `translate3d(-50%, -50%, 16px) rotateX(${tiltX.toFixed(2)}deg) rotateY(${tiltY.toFixed(2)}deg) scale(1.03)`;
            }
          });
          viewport.addEventListener('mouseleave', () => {
            tiltX = 0;
            tiltY = 0;
            apply3d(cwStageIdx);
          });
          // 鼠标滚轮横向丝滑切卡
          viewport.addEventListener('wheel', (e) => {
            if (Math.abs(e.deltaY) > 6 || Math.abs(e.deltaX) > 6) {
              e.preventDefault();
              const dir = (e.deltaY + e.deltaX) > 0 ? 1 : -1;
              apply3d(cwStageIdx + dir);
            }
          }, { passive: false });
          // 按住鼠标左右拖拽切卡
          viewport.addEventListener('pointerdown', (e) => {
            dragStartX = e.clientX;
          });
          viewport.addEventListener('pointerup', (e) => {
            if (dragStartX !== null) {
              const dx = e.clientX - dragStartX;
              dragStartX = null;
              if (Math.abs(dx) >= 42) {
                dragSuppressClickUntil = Date.now() + 260;
                apply3d(cwStageIdx + (dx < 0 ? 1 : -1));
              }
            }
          });
        }

        if (!window.__v2CwResizeBound) {
          window.__v2CwResizeBound = true;
          window.addEventListener('resize', () => {
            const w = document.getElementById('v2-continue-wrap');
            if (w && w.style.display !== 'none' && typeof w._reapply3d === 'function') {
              w._reapply3d();
            }
          });
        }
        wrap._reapply3d = () => apply3d(cwStageIdx);

        wrap.querySelectorAll('[data-cw-nav]').forEach((btn) => {
          btn.addEventListener('click', () => apply3d(cwStageIdx + Number(btn.dataset.cwNav || 1)));
        });
        cards.forEach((card) => {
          card.addEventListener('click', () => {
            if (Date.now() < dragSuppressClickUntil) return;
            const idx = Number(card.dataset.cwIdx || 0);
            if (idx !== cwStageIdx) {
              apply3d(idx);
              return;
            }
            const item = list[idx];
            if (item && typeof window.solisResumeHistoryRecord === 'function' && (item.play_url || (item.is_quark && item.quark_fid))) {
              window.solisResumeHistoryRecord(item);
            } else if (item && item.source_id && item.vod_id && typeof window.solisOpenVodDetail === 'function') {
              window.solisOpenVodDetail(item.source_id, item.vod_id, item);
            } else {
              triggerDesktopSearch(card.dataset.cwTitle);
            }
          });
        });

        wrap.onmouseenter = () => { cwStagePaused = true; };
        wrap.onmouseleave = () => { cwStagePaused = false; };

        if (total > 1) {
          cwStageTimer = setInterval(() => {
            if (!cwStagePaused && isHomeRecommendTabActive() && !document.hidden) {
              apply3d(cwStageIdx + 1);
            }
          }, 4200);
        }
      })
      .catch(() => { cwRenderPending = false; });
  }

  /* ==================== 6B. 直播页小窗实时预览舞台（1:1 对齐手机 SolisLiveV2Screen） ==================== */
  let lastPreviewCardEl = null;

  function mountLivePreviewStage() {
    const viewLive = document.getElementById('view-live');
    const grid = document.getElementById('live-channel-grid');
    if (!viewLive || !grid) return;

    let stage = document.getElementById('v2-live-preview-stage');
    if (!stage) {
      stage = document.createElement('div');
      stage.id = 'v2-live-preview-stage';
      stage.className = 'v2-live-preview-stage';
      stage.innerHTML = `
        <div class="v2-live-video-box" id="v2-live-mpv-slot">
          <div id="v2-live-video-empty" class="v2-live-video-empty">
            <span style="font-size:28px;">📺</span>
            <span>点击下方任意频道即可在小窗硬解播放，再次点击或按右侧按钮进入全屏</span>
          </div>
        </div>
        <div class="v2-live-preview-info">
          <div style="display:flex;flex-direction:column;gap:8px;">
            <span class="v2-live-now-badge">● LIVE 原生 libmpv 小窗预览</span>
            <h3 id="v2-live-now-title" class="v2-live-now-title">选择下方频道开始小窗预览</h3>
            <div id="v2-live-now-sub" class="v2-live-now-sub">原生 libmpv 硬解渲染 · 支持 HLS / TS / 4K HEVC 与一键全屏切换</div>
          </div>
          <div style="display:flex;gap:10px;flex-wrap:wrap;">
            <button type="button" class="v2-pill-btn active" id="v2-live-btn-full">⛶ 全屏播放</button>
            <button type="button" class="v2-pill-btn" id="v2-live-btn-mute">🔊 声音开启</button>
            <button type="button" class="v2-pill-btn" id="v2-live-btn-stop">⏹ 停止预览</button>
          </div>
        </div>
      `;
      viewLive.insertBefore(stage, grid);

      const muteBtn = stage.querySelector('#v2-live-btn-mute');
      muteBtn?.addEventListener('click', () => {
        if (typeof window.solisLiveMini?.toggleMute === 'function') {
          const muted = window.solisLiveMini.toggleMute();
          muteBtn.textContent = muted ? '🔇 已静音' : '🔊 声音开启';
        }
      });
      stage.querySelector('#v2-live-btn-full')?.addEventListener('click', () => {
        window.solisLiveMini?.enterFullscreen?.();
      });
      stage.querySelector('#v2-live-btn-stop')?.addEventListener('click', () => {
        window.solisLiveMini?.stop?.(false);
      });

      // 当展开直播源/分组抽屉时同步隐藏小窗画面，避免 native 窗口盖住下拉抽屉
      ['btn-live-source-picker', 'btn-live-group-picker'].forEach((id) => {
        document.getElementById(id)?.addEventListener('click', () => {
          setTimeout(() => window.solisLiveMini?.syncViewport?.(), 40);
        });
      });
    }
  }

  /* ==================== 6C. 修复 Emby/Jellyfin/Plex/WebDAV 协议选择胶囊 ==================== */
  function mountEmbyKindPills() {
    const sel = document.getElementById('ms-kind-select');
    if (!sel || document.getElementById('v2-ms-kind-pills')) return;
    const opts = Array.from(sel.options).map((o) => ({ value: o.value, label: o.textContent.trim() }));
    if (!opts.length) return;
    sel.style.display = 'none';
    const bar = document.createElement('div');
    bar.id = 'v2-ms-kind-pills';
    bar.className = 'v2-ms-kind-pills';
    bar.innerHTML = opts
      .map((o) => `<button type="button" class="v2-pill-btn ${sel.value === o.value ? 'active' : ''}" data-ms-kind="${esc(o.value)}">${esc(o.label)}</button>`)
      .join('');
    sel.parentElement?.insertBefore(bar, sel);
    bar.querySelectorAll('[data-ms-kind]').forEach((btn) => {
      btn.addEventListener('click', () => {
        sel.value = btn.dataset.msKind;
        sel.dispatchEvent(new Event('change', { bubbles: true }));
        bar.querySelectorAll('[data-ms-kind]').forEach((b) => b.classList.toggle('active', b === btn));
      });
    });
  }

  /* ==================== 6D. 设置页订阅管理三联胶囊已由 index.html + app.js 原生接管 ==================== */
  function mountLiveScopeTabInSettings() {
    document.getElementById('v2-scope-live-pill')?.remove();
    return;
  }

  function _unusedLegacyLiveScopeCleanup() {

    // 标记影视/音乐列表区块 vs 直播源列表区块，实现三态严格隔离
    const markBlocks = () => {
      const vodIds = [
        'settings-source-type-tabs',
        'settings-source-groups',
        'settings-health-pills',
        'sources-health-bar',
        'sources-batch-bar',
        'sources-list',
      ];
      vodIds.forEach((id) => {
        const el = document.getElementById(id);
        if (el) el.classList.add('v2-scope-vod-only');
      });
      const toggleAllBtn = document.getElementById('btn-toggle-all-source-groups');
      if (toggleAllBtn && toggleAllBtn.parentElement) {
        toggleAllBtn.parentElement.classList.add('v2-scope-vod-only');
      }

      const liveBar = document.getElementById('lives-batch-bar');
      const liveList = document.getElementById('lives-list');
      if (liveBar) {
        liveBar.classList.add('v2-scope-live-only');
        const prev = liveBar.previousElementSibling;
        if (prev && prev.id !== 'sources-list' && !prev.classList.contains('v2-scope-vod-only')) {
          prev.classList.add('v2-scope-live-only');
        }
      }
      if (liveList) liveList.classList.add('v2-scope-live-only');
    };
    markBlocks();

    const applyScope = (scope) => {
      pane.setAttribute('data-v2-scope', scope);
      tabs.querySelectorAll('.source-scope-pill').forEach((b) => {
        b.classList.toggle('active', b.dataset.sourceScope === scope);
      });
      const heading = document.getElementById('settings-sources-heading');
      if (heading) {
        if (scope === 'live') heading.textContent = 'IPTV 直播源管理';
        else if (scope === 'music') heading.textContent = '独立音乐音源管理（洛雪 .js）';
        else heading.textContent = '影视订阅源管理';
      }
    };

    let btn = document.getElementById('v2-scope-live-pill');
    if (!btn) {
      btn = document.createElement('button');
      btn.id = 'v2-scope-live-pill';
      btn.type = 'button';
      btn.className = 'source-scope-pill';
      btn.dataset.sourceScope = 'live';
      btn.innerHTML = `📺 直播源 <span id="scope-count-live" class="scope-badge"></span>`;
      tabs.appendChild(btn);

      btn.addEventListener('click', (e) => {
        e.stopImmediatePropagation();
        markBlocks();
        applyScope('live');
      });
    }

    // 监听影视源 / 音乐源胶囊点击，同步严格隐藏直播源列表
    tabs.querySelectorAll('.source-scope-pill').forEach((pill) => {
      if (pill.id === 'v2-scope-live-pill' || pill.dataset.v2ScopeBound) return;
      pill.dataset.v2ScopeBound = '1';
      pill.addEventListener('click', () => {
        const sc = pill.dataset.sourceScope === 'music' ? 'music' : 'video';
        setTimeout(() => {
          markBlocks();
          applyScope(sc);
        }, 0);
      });
    });

    const updateLiveCount = () => {
      const list = document.getElementById('lives-list');
      const cnt = list ? list.querySelectorAll('.sub-item, .source-item, .live-source-row, :scope > div').length : 0;
      const badge = document.getElementById('scope-count-live');
      if (badge) badge.textContent = cnt > 0 ? String(cnt) : '';
    };
    updateLiveCount();

    if (!pane.getAttribute('data-v2-scope')) {
      const activePill = tabs.querySelector('.source-scope-pill.active');
      const initScope = activePill?.dataset?.sourceScope || 'video';
      applyScope(initScope);
    }
  }

  let posterEntranceObserver = null;
  function ensurePosterEntranceObserver() {
    if (posterEntranceObserver || typeof IntersectionObserver !== 'function') return posterEntranceObserver;
    posterEntranceObserver = new IntersectionObserver(
      (entries) => {
        let batchIdx = 0;
        entries.forEach((entry) => {
          if (!entry.isIntersecting) return;
          const card = entry.target;
          posterEntranceObserver.unobserve(card);
          if (card.dataset.v2Entered === '1') return;
          card.dataset.v2Entered = '1';
          card.style.setProperty('--card-idx', String(Math.min(batchIdx++, 12)));
          card.classList.remove('v2-replay-reset');
        });
      },
      { threshold: 0.04, rootMargin: '40px 0px' }
    );
    return posterEntranceObserver;
  }

  function animatePosterCards(grid, forceReplay = false) {
    if (!grid) return;
    const cards = Array.from(grid.querySelectorAll('.poster-card'));
    if (!cards.length) return;
    const entrance = document.documentElement.dataset.v2Entrance || 'star_ring';
    const isPreviewStrip = grid.id === 'v2-entrance-preview-strip';
    const obs = isPreviewStrip ? null : ensurePosterEntranceObserver();

    if (entrance === 'none') {
      cards.forEach((card) => {
        card.dataset.v2Entered = '1';
        card.classList.remove('v2-replay-reset');
      });
      return;
    }

    const targets = forceReplay ? cards : cards.filter((c) => c.dataset.v2Observed !== '1');
    if (!targets.length) return;

    if (isPreviewStrip || !obs) {
      targets.forEach((card, idx) => {
        card.dataset.v2Observed = '1';
        card.dataset.v2Entered = '1';
        card.style.setProperty('--card-idx', String(Math.min(idx, 12)));
        card.classList.add('v2-replay-reset');
      });
      void grid.offsetWidth;
      requestAnimationFrame(() => {
        targets.forEach((card) => card.classList.remove('v2-replay-reset'));
      });
      return;
    }

    targets.forEach((card) => {
      card.dataset.v2Observed = '1';
      card.dataset.v2Entered = '0';
      card.classList.add('v2-replay-reset');
      obs.observe(card);
    });
  }

  /* ==================== 7. 播放器右侧液态玻璃双栏画质抽屉 ([播放参数 | 画面与 Anime4K]) ==================== */
  const eqState = { brightness: 0, contrast: 0, saturation: 0, hue: 0, hflip: false, vflip: false };

  function pushVideoEq() {
    tauriInvoke('player_set_video_eq', eqState).catch(() => {});
  }

  function ensurePlayerDrawer() {
    let drawer = document.getElementById('v2-player-drawer');
    if (drawer) return drawer;
    drawer = document.createElement('aside');
    drawer.id = 'v2-player-drawer';
    drawer.className = 'v2-player-drawer';
    drawer.innerHTML = `
      <div style="display:flex;align-items:center;justify-content:space-between;">
        <strong style="font-size:15px;">🎬 影院画质与超分工坊</strong>
        <button type="button" class="v2-pill-btn" id="v2-drawer-close" style="padding:4px 10px;font-size:12px;">收起</button>
      </div>
      <div class="v2-drawer-tabs">
        <button type="button" class="v2-drawer-tab active" data-dtab="eq">画面调色 & 翻转</button>
        <button type="button" class="v2-drawer-tab" data-dtab="shader">Anime4K 超分</button>
      </div>
      <div class="v2-drawer-body" id="v2-drawer-eq">
        ${[
          ['brightness', '亮度'],
          ['contrast', '对比度'],
          ['saturation', '饱和度'],
          ['hue', '色相'],
        ]
          .map(
            ([k, lbl]) => `
          <div class="v2-eq-row">
            <div class="v2-eq-row-head"><span>${lbl}</span><span id="v2-eq-v-${k}">0</span></div>
            <input type="range" min="-50" max="50" value="0" data-eq-key="${k}" />
          </div>`
          )
          .join('')}
        <div class="v2-chip-row" style="margin-top:6px;">
          <button type="button" class="v2-pill-btn" id="v2-eq-hflip">水平镜像</button>
          <button type="button" class="v2-pill-btn" id="v2-eq-vflip">垂直翻转</button>
          <button type="button" class="v2-pill-btn" id="v2-eq-reset">重置画质</button>
        </div>
      </div>
      <div class="v2-drawer-body" id="v2-drawer-shader" style="display:none;">
        <div style="font-size:12px;color:rgba(255,255,255,0.72);">实时调用 libmpv GLSL 着色器管线，显著提升动漫与老片清晰度：</div>
        <button type="button" class="v2-pill-btn" data-p-shader="off">关闭超分（原画直出）</button>
        <button type="button" class="v2-pill-btn" data-p-shader="anime4k_a">Anime4K Mode A（锐利动漫）</button>
        <button type="button" class="v2-pill-btn" data-p-shader="anime4k_b">Anime4K Mode B（柔化降噪）</button>
        <button type="button" class="v2-pill-btn" data-p-shader="fsrcnnx">FSRCNNX x2（写实电影）</button>
      </div>
    `;
    document.body.appendChild(drawer);

    drawer.querySelector('#v2-drawer-close')?.addEventListener('click', () => drawer.classList.remove('open'));
    drawer.querySelectorAll('.v2-drawer-tab').forEach((tab) => {
      tab.addEventListener('click', () => {
        drawer.querySelectorAll('.v2-drawer-tab').forEach((t) => t.classList.toggle('active', t === tab));
        const isEq = tab.dataset.dtab === 'eq';
        drawer.querySelector('#v2-drawer-eq').style.display = isEq ? 'flex' : 'none';
        drawer.querySelector('#v2-drawer-shader').style.display = isEq ? 'none' : 'flex';
      });
    });
    drawer.querySelectorAll('[data-eq-key]').forEach((inp) => {
      inp.addEventListener('input', (e) => {
        const k = inp.dataset.eqKey;
        const v = Number(e.target.value);
        eqState[k] = v;
        const lbl = drawer.querySelector(`#v2-eq-v-${k}`);
        if (lbl) lbl.textContent = String(v);
        pushVideoEq();
      });
    });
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
      Object.assign(eqState, { brightness: 0, contrast: 0, saturation: 0, hue: 0, hflip: false, vflip: false });
      drawer.querySelectorAll('[data-eq-key]').forEach((inp) => { inp.value = 0; });
      ['brightness', 'contrast', 'saturation', 'hue'].forEach((k) => {
        const lbl = drawer.querySelector(`#v2-eq-v-${k}`);
        if (lbl) lbl.textContent = '0';
      });
      drawer.querySelector('#v2-eq-hflip')?.classList.remove('active');
      drawer.querySelector('#v2-eq-vflip')?.classList.remove('active');
      pushVideoEq();
    });
    drawer.querySelectorAll('[data-p-shader]').forEach((btn) => {
      btn.addEventListener('click', () => {
        tauriInvoke('player_set_shader_preset', { preset: btn.dataset.pShader })
          .then(() => {
            drawer.querySelectorAll('[data-p-shader]').forEach((b) => b.classList.toggle('active', b === btn));
          })
          .catch(() => { cwRenderPending = false; });
      });
    });
    return drawer;
  }

  function mountPlayerDrawerButton() {
    document.getElementById('v2-btn-open-eq')?.remove();
    document.getElementById('v2-player-drawer')?.remove();
  }

  /* ==================== 8. 启动初始化 ==================== */
  function mountAutoHideFloatingRail() {
    const sidebar = document.getElementById('sidebar');
    if (!sidebar || document.getElementById('v2-rail-edge-hint')) return;
    const hint = document.createElement('div');
    hint.id = 'v2-rail-edge-hint';
    hint.title = '移动鼠标或触碰边缘呼出导航';
    document.body.appendChild(hint);

    let idleTimer = null;
    let dockIdleTimer = null;
    let lastWakeTs = 0;
    const IDLE_HIDE_MS = 5000;
    const DOCK_IDLE_HIDE_MS = 8000;

    const isHoveringHud = () => {
      const topbar = document.getElementById('topbar');
      const secHeader = document.querySelector('#view-home > .section-header');
      return Boolean(
        sidebar.matches(':hover') ||
        hint.matches(':hover') ||
        (topbar && topbar.matches(':hover')) ||
        (secHeader && secHeader.matches(':hover'))
      );
    };

    const isHoveringDock = () => {
      const dock = document.querySelector('.v2-cinema-bottom-dock');
      const toggle = document.querySelector('.v2-cinema-dock-toggle');
      return Boolean((dock && dock.matches(':hover')) || (toggle && toggle.matches(':hover')));
    };

    const scheduleIdleHide = () => {
      clearTimeout(idleTimer);
      idleTimer = setTimeout(() => {
        if (isHoveringHud()) {
          scheduleIdleHide();
          return;
        }
        sidebar.classList.remove('v2-rail-open');
        document.body.classList.add('v2-hud-idle');
      }, IDLE_HIDE_MS);

      clearTimeout(dockIdleTimer);
      dockIdleTimer = setTimeout(() => {
        if (isHoveringDock()) {
          scheduleIdleHide();
          return;
        }
        const shell = document.querySelector('#home-hero-carousel .v2-cinema-stage-shell');
        if (shell && !shell.classList.contains('is-dock-collapsed')) {
          shell.classList.add('is-dock-collapsed');
          shell.dataset.v2DockAutoHidden = '1';
          const toggleBtn = shell.querySelector('[data-hero-dock-toggle]');
          if (toggleBtn) toggleBtn.textContent = '▴';
        }
      }, DOCK_IDLE_HIDE_MS);
    };

    const wakeHud = (force = false) => {
      const now = Date.now();
      // 高回报率鼠标节流：未隐藏且 220ms 内已唤醒过直接跳过 DOM 查询与定时器重置
      if (!force && !document.body.classList.contains('v2-hud-idle') && sidebar.classList.contains('v2-rail-open') && now - lastWakeTs < 220) {
        return;
      }
      const shell = document.querySelector('#home-hero-carousel .v2-cinema-stage-shell');
      const dockAutoHidden = Boolean(shell && shell.dataset.v2DockAutoHidden === '1');
      lastWakeTs = now;
      document.body.classList.remove('v2-hud-idle');
      sidebar.classList.add('v2-rail-open');
      if (dockAutoHidden && shell) {
        shell.classList.remove('is-dock-collapsed');
        delete shell.dataset.v2DockAutoHidden;
        const toggleBtn = shell.querySelector('[data-hero-dock-toggle]');
        if (toggleBtn) toggleBtn.textContent = '▾';
      }
      scheduleIdleHide();
    };

    hint.addEventListener('mouseenter', () => wakeHud(true));
    hint.addEventListener('click', () => wakeHud(true));
    sidebar.addEventListener('mouseenter', () => wakeHud(true));
    sidebar.addEventListener('mouseleave', scheduleIdleHide);
    document.addEventListener('mousemove', () => wakeHud(false), { passive: true });
    document.addEventListener('mousedown', () => wakeHud(true), { passive: true });
    document.addEventListener('wheel', () => wakeHud(false), { passive: true });
    document.addEventListener('keydown', () => wakeHud(true), { passive: true });

    // 启动时展示，鼠标 5 秒不动后与顶部胶囊一起自动隐藏
    wakeHud(true);

    // 监听首页滚动：rAF 合批切换顶部胶囊暗底，避免滚动期频繁触发 body 样式重算
    const viewHome = document.getElementById('view-home');
    if (viewHome && !viewHome.dataset.v2ScrollBackdropBound) {
      viewHome.dataset.v2ScrollBackdropBound = '1';
      let scrollRaf = 0;
      const syncScrollClass = () => {
        scrollRaf = 0;
        const scrolled = viewHome.scrollTop > 110;
        if (document.body.classList.contains('v2-home-scrolled') !== scrolled) {
          document.body.classList.toggle('v2-home-scrolled', scrolled);
        }
      };
      viewHome.addEventListener('scroll', () => {
        if (!scrollRaf) scrollRaf = requestAnimationFrame(syncScrollClass);
      }, { passive: true });
      syncScrollClass();
    }
  }

  function bootstrap() {
    const safe = (name, fn) => {
      try {
        fn();
      } catch (err) {
        console.error(`[SolisV2] ${name} failed:`, err);
      }
    };

    safe('applyV2VisualPrefs', applyV2VisualPrefs);
    safe('mountDiscoverNavAndView', mountDiscoverNavAndView);
    safe('mountAutoHideFloatingRail', mountAutoHideFloatingRail);
    safe('mountSearchHotBar', mountSearchHotBar);
    safe('mountEmbyKindPills', mountEmbyKindPills);
    safe('mountV2SettingsHub', mountV2SettingsHub);
    safe('mountLiveScopeTabInSettings', mountLiveScopeTabInSettings);
    safe('observeViews', observeViews);
    safe('syncImmersiveHomeHeroClass', syncImmersiveHomeHeroClass);

    // 兜底全局返回按钮点击：当 app.js 历史栈为空时直接返回上一视图或首页
    const globalBackBtn = document.getElementById('btn-global-nav-back');
    if (globalBackBtn && !globalBackBtn.dataset.v2FallbackBound) {
      globalBackBtn.dataset.v2FallbackBound = '1';
      globalBackBtn.addEventListener('click', () => {
        setTimeout(() => {
          const cur = document.querySelector('#main-stage > .view.active');
          if (cur && cur.id === lastActiveViewId && cur.id !== 'view-home') {
            const targetNav = (prevNonSettingsViewId && prevNonSettingsViewId !== cur.id ? prevNonSettingsViewId : 'view-home').replace(/^view-/, '');
            const navBtn = document.querySelector(`#sidebar .nav-item[data-view="${targetNav}"], #sidebar .nav-item[data-view="home"]`);
            if (navBtn) navBtn.click();
          }
        }, 60);
      });
    }

    // 监听分类切换：离开「推荐」自动隐藏「继续观看」
    const catBar = document.getElementById('home-category-bar');
    if (catBar) {
      new MutationObserver(() => safe('renderContinueWatchingShelf', renderContinueWatchingShelf)).observe(catBar, { attributes: true, subtree: true, childList: true });
      catBar.addEventListener('click', () => setTimeout(() => safe('renderContinueWatchingShelf', renderContinueWatchingShelf), 80));
    }

    // 监听海报墙节点动态插入，施加 6 模式错峰入场
    const homeGrid = document.getElementById('home-poster-grid');
    if (homeGrid) {
      const gmo = new MutationObserver(() => safe('animatePosterCards', () => animatePosterCards(homeGrid)));
      gmo.observe(homeGrid, { childList: true });
      safe('animatePosterCards', () => animatePosterCards(homeGrid));
    }

    // 监听引擎状态文本更新以同步设置页遥测胶囊
    const pillText = document.getElementById('engine-pill-text');
    if (pillText) {
      new MutationObserver(() => safe('updateSettingsTelemetry', updateSettingsTelemetry)).observe(pillText, { childList: true, characterData: true, subtree: true });
    }

    // 监听首页 Hero 显隐状态，同步通顶沉浸模式
    const heroEl = document.getElementById('home-hero-carousel');
    if (heroEl) {
      new MutationObserver(() => {
        safe('syncImmersiveHomeHeroClass', syncImmersiveHomeHeroClass);
        safe('renderContinueWatchingShelf', renderContinueWatchingShelf);
      }).observe(heroEl, { attributes: true, attributeFilter: ['class'], childList: true });
    }

    // 监听详情页选集网格更新，自动挂载「缩略图 / 网格」切换胶囊与 16:9 剧照缩略图卡片
    const detailEpGrid = document.getElementById('detail-episode-grid');
    if (detailEpGrid) {
      new MutationObserver(() => safe('enhanceDetailEpisodeThumbs', enhanceDetailEpisodeThumbs)).observe(detailEpGrid, { childList: true });
    }

    safe('renderContinueWatchingShelf', renderContinueWatchingShelf);
  }

  let detailStillsCache = { title: '', stills: [] };
  let detailStillsReqSeq = 0;

  function enhanceDetailEpisodeThumbs() {
    const epGrid = document.getElementById('detail-episode-grid');
    const tools = document.getElementById('detail-ep-tools');
    if (!epGrid) return;

    const isThumbMode = localStorage.getItem(LS.epThumbMode) !== '0';
    epGrid.classList.toggle('v2-ep-thumb-mode', isThumbMode);

    if (tools && !document.getElementById('v2-btn-ep-thumb-mode')) {
      const toggleBtn = document.createElement('button');
      toggleBtn.id = 'v2-btn-ep-thumb-mode';
      toggleBtn.type = 'button';
      toggleBtn.className = 'btn-glass btn-sm v2-ep-mode-pill';
      toggleBtn.textContent = isThumbMode ? '🖼️ 缩略图' : '▦ 网格';
      toggleBtn.addEventListener('click', () => {
        const next = localStorage.getItem(LS.epThumbMode) === '0' ? '1' : '0';
        localStorage.setItem(LS.epThumbMode, next);
        toggleBtn.textContent = next === '1' ? '🖼️ 缩略图' : '▦ 网格';
        enhanceDetailEpisodeThumbs();
      });
      tools.prepend(toggleBtn);
    } else {
      const btn = document.getElementById('v2-btn-ep-thumb-mode');
      if (btn) btn.textContent = isThumbMode ? '🖼️ 缩略图' : '▦ 网格';
    }

    const buttons = Array.from(epGrid.querySelectorAll('button.ep-btn'));
    if (!buttons.length) return;

    const titleEl = document.getElementById('detail-title');
    const title = (titleEl?.textContent || '').trim();
    const fallbackPoster = document.getElementById('detail-poster')?.getAttribute('src') || '';
    const routeText = document.getElementById('detail-source-tabs')?.textContent || '';
    const isShortDrama = /(短剧|红果|微剧|河马剧场|点众|番茄短剧|快手短剧|抖音短剧|星芽|九州短剧|麦芽短剧)/.test(title + ' ' + routeText);

    const extractEpNum = (label) => {
      const s = String(label || '');
      const m1 = s.match(/(?:S\d+E|EP|E|第)\s*0*(\d{1,4})/i);
      if (m1) return parseInt(m1[1], 10);
      const m2 = s.match(/(?:^|[\s\]】_\-])0*(\d{1,3})(?=\s*(?:4K|2K|1080|720|HD|集|话|\.mp4|\.mkv|$))/i);
      if (m2) return parseInt(m2[1], 10);
      return 0;
    };
    const paintThumbs = (stillsList) => {
      const curButtons = Array.from(epGrid.querySelectorAll('button.ep-btn'));
      const hasStills = Array.isArray(stillsList) && stillsList.length > 0;
      const validPool = hasStills ? stillsList.filter(Boolean) : [];
      curButtons.forEach((btn, idx) => {
        if (!isThumbMode) {
          btn.querySelector('.v2-ep-thumb-box')?.remove();
          return;
        }
        const epNum = extractEpNum(btn.title || btn.textContent || '');
        const pickIdx = (epNum > 0 && hasStills && stillsList[epNum - 1]) ? (epNum - 1) : idx;
        let rawUrl = (hasStills && stillsList[pickIdx]) ? stillsList[pickIdx] : '';
        // 长篇年番部分集数缺失独立剧照时，用本剧已拉取的高清横版剧照池循环补齐，避免整片重复单调竖图
        if (!rawUrl && validPool.length > 0) {
          rawUrl = validPool[(epNum > 0 ? epNum - 1 : idx) % validPool.length];
        }
        if (!rawUrl) rawUrl = fallbackPoster;
        const isTmdbUrl = Boolean(rawUrl && (/\/t\/p\/w\d+\//i.test(rawUrl) || /tmdb\.org/i.test(rawUrl)));
        const src = rawUrl && !isTmdbUrl && typeof window.proxyPosterUrl === 'function' ? window.proxyPosterUrl(rawUrl, true) : rawUrl;
        let box = btn.querySelector('.v2-ep-thumb-box');
        if (!box) {
          box = document.createElement('div');
          box.className = 'v2-ep-thumb-box';
          box.innerHTML = `<img class="v2-ep-thumb-img" loading="lazy" decoding="async" referrerpolicy="no-referrer" /><div class="v2-ep-thumb-grad"></div><span class="v2-ep-thumb-play">▶</span>`;
          btn.prepend(box);
        }
        const img = box.querySelector('.v2-ep-thumb-img');
        if (img) {
          img.onerror = () => {
            if (fallbackPoster && img.getAttribute('src') !== fallbackPoster) {
              img.setAttribute('src', fallbackPoster);
            }
          };
          if (src && img.getAttribute('src') !== src) {
            img.setAttribute('src', src);
          }
        }
      });
    };
    if (!isThumbMode) {
      paintThumbs([]);
      return;
    }

    if (isShortDrama) {
      paintThumbs([]);
      return;
    }
    if (title && detailStillsCache.title === title && detailStillsCache.stills.length) {
      paintThumbs(detailStillsCache.stills);
      return;
    }

    paintThumbs([]);
    if (title) {
      const seq = ++detailStillsReqSeq;
      const detailTypeHint = `${document.getElementById('detail-source-tag')?.textContent || ''} ${document.getElementById('detail-meta')?.textContent || ''}`;
      const spiderTitle = /(动漫|动画|番剧|国漫|年番)/.test(detailTypeHint) && !/(动漫|动画)/.test(title)
        ? `${title} 动画`
        : title;
      const tmdbPromise = typeof window.fetchDesktopTmdbEpisodeStills === 'function'
        ? window.fetchDesktopTmdbEpisodeStills(title, Math.max(buttons.length, 120), detailTypeHint).catch(() => [])
        : Promise.resolve([]);
      const spiderPromise = tauriInvoke('fetch_media_stills', { title: spiderTitle }).catch(() => []);

      Promise.all([tmdbPromise, spiderPromise]).then(([tmdbStills, spiderStills]) => {
        if (seq !== detailStillsReqSeq) return;
        const tArr = Array.isArray(tmdbStills) ? tmdbStills : [];
        const sArr = Array.isArray(spiderStills) ? spiderStills.filter(Boolean) : [];
        const tValid = tArr.filter(Boolean).length;
        // 若 TMDB 已命中本剧且返回了本剧剧照（tValid >= 2），严格只用 TMDB 本剧剧照池（缺失集数由 paintThumbs 自动用本剧剧照池循环补齐），绝不混入第三方爬虫结果防止同名真人剧/短剧串图
        const merged = tValid >= 2 ? tArr : sArr;
        detailStillsCache = { title, stills: merged };
        if (merged.some(Boolean)) {
          paintThumbs(merged);
          const firstValid = merged.find(Boolean);
          const backdropEl = document.getElementById('detail-backdrop');
          if (backdropEl && firstValid && backdropEl.dataset.hdBackdrop !== '1') {
            const bd = typeof window.proxyPosterUrl === 'function' ? window.proxyPosterUrl(firstValid, true) : firstValid;
            const pre = new Image();
            pre.referrerPolicy = 'no-referrer';
            pre.onload = () => {
              if (seq === detailStillsReqSeq && backdropEl.dataset.hdBackdrop !== '1' && pre.naturalWidth >= 960 && pre.naturalWidth > pre.naturalHeight) {
                backdropEl.style.backgroundImage = `url("${bd}")`;
                backdropEl.dataset.hdBackdrop = '1';
              }
            };
            pre.src = bd;
          }
        }
      });
    }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', bootstrap);
  } else {
    bootstrap();
  }
})();
