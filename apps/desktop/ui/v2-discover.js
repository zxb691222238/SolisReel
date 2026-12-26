(function () {
  const PREF_OLED = 'solis_v2_oled';
  const PREF_GLASS = 'solis_v2_glass';

  const HOT_LISTS = [
    {
      title: '高分院线热映',
      sub: '豆瓣 / IMDb 近期口碑精选',
      grad: 'linear-gradient(135deg, rgba(79,70,229,0.88), rgba(14,165,233,0.75))',
      items: ['沙丘2', '奥本海默', '周处除三害', '九龙城寨之围城', '头脑特工队2']
    },
    {
      title: '口碑神剧必追',
      sub: '全球年度必看高分连续剧',
      grad: 'linear-gradient(135deg, rgba(236,72,153,0.86), rgba(245,158,11,0.76))',
      items: ['幕府将军', '辐射', '三体', '繁花', '漫长的季节']
    },
    {
      title: '殿堂级番剧榜',
      sub: '作画与剧情双巅峰动画',
      grad: 'linear-gradient(135deg, rgba(16,185,129,0.86), rgba(6,182,212,0.75))',
      items: ['葬送的芙莉莲', '进击的巨人', '鬼灭之刃', '咒术回战', '孤独摇滚']
    },
    {
      title: '4K 纪录片殿堂',
      sub: '杜比视界与自然奇观',
      grad: 'linear-gradient(135deg, rgba(139,92,246,0.88), rgba(59,130,246,0.75))',
      items: ['地球脉动', '蓝色星球', '史前星球', '河西走廊', '舌尖上的中国']
    }
  ];

  const STUDIOS = [
    { name: 'A24 独立制片', eng: 'A24 FILMS', cat: '好莱坞', tag: '先锋美学与奥斯卡黑马', grad: 'linear-gradient(135deg,#1e293b,#475569)', works: ['瞬息全宇宙', '鲸', '过往人生'] },
    { name: '漫威影业', eng: 'MARVEL STUDIOS', cat: '好莱坞', tag: '超级英雄宇宙大片', grad: 'linear-gradient(135deg,#991b1b,#ef4444)', works: ['复仇者联盟4', '银河护卫队3', '钢铁侠'] },
    { name: '皮克斯动画', eng: 'PIXAR', cat: '好莱坞', tag: '直击心灵的 3D 动画经典', grad: 'linear-gradient(135deg,#1d4ed8,#38bdf8)', works: ['寻梦环游记', '心灵奇旅', '头脑特工队2'] },
    { name: '华纳兄弟', eng: 'WARNER BROS.', cat: '好莱坞', tag: '百年影史重磅商业巨制', grad: 'linear-gradient(135deg,#1e3a8a,#6366f1)', works: ['盗梦空间', '星际穿越', '沙丘'] },
    { name: '吉卜力工作室', eng: 'STUDIO GHIBLI', cat: '日漫名社', tag: '宫崎骏手绘奇幻世界', grad: 'linear-gradient(135deg,#065f46,#34d399)', works: ['千与千寻', '龙猫', '哈尔的移动城堡'] },
    { name: '飞碟社', eng: 'ufotable', cat: '日漫名社', tag: '经费燃烧的顶级光影特效', grad: 'linear-gradient(135deg,#581c87,#a855f7)', works: ['鬼灭之刃', 'Fate/Zero', '空之境界'] },
    { name: 'MAPPA 动画', eng: 'MAPPA', cat: '日漫名社', tag: '高能燃番与电影级分镜', grad: 'linear-gradient(135deg,#7c2d12,#f97316)', works: ['进击的巨人', '咒术回战', '电锯人'] },
    { name: '京都动画', eng: 'KYOTO ANIMATION', cat: '日漫名社', tag: '极致细腻的青春日常美学', grad: 'linear-gradient(135deg,#0f766e,#2dd4bf)', works: ['紫罗兰永恒花园', '声之形', '冰菓'] },
    { name: '网飞原创', eng: 'NETFLIX', cat: '流媒体', tag: '全球同步爆款剧集与电影', grad: 'linear-gradient(135deg,#7f1d1d,#dc2626)', works: ['怪奇物语', '黑暗荣耀', '鱿鱼游戏'] },
    { name: 'Apple TV+', eng: 'APPLE ORIGINALS', cat: '流媒体', tag: '极高码率杜比视界科幻剧', grad: 'linear-gradient(135deg,#111827,#374151)', works: ['人生切割术', '羊毛战记', '基地'] },
    { name: 'HBO 出品', eng: 'HBO MAX', cat: '流媒体', tag: '美剧品质天花板与史诗神作', grad: 'linear-gradient(135deg,#312e81,#7c3aed)', works: ['权力的游戏', '最后生还者', '切尔诺贝利'] },
    { name: '迪士尼+', eng: 'DISNEY+', cat: '流媒体', tag: '全家欢奇幻与星战宇宙', grad: 'linear-gradient(135deg,#0c4a6e,#0284c7)', works: ['曼达洛人', '疯狂动物城', '冰雪奇缘'] },
    { name: '银河映像', eng: 'MILKYWAY IMAGE', cat: '华语精品', tag: '杜琪峰宿命论港片巅峰', grad: 'linear-gradient(135deg,#27272a,#71717a)', works: ['暗战', '枪火', '黑社会'] },
    { name: '追光动画', eng: 'LIGHT CHASER', cat: '华语精品', tag: '新国风东方奇幻动画', grad: 'linear-gradient(135deg,#9a3412,#f59e0b)', works: ['长安三万里', '白蛇：缘起', '新神榜：杨戬'] },
    { name: '正午阳光', eng: 'DAYLIGHT', cat: '华语精品', tag: '国剧匠心品质金字招牌', grad: 'linear-gradient(135deg,#713f12,#eab308)', works: ['琅琊榜', '大江大河', '山海情'] },
    { name: 'TVB 翡翠台', eng: 'TVB HONG KONG', cat: '华语精品', tag: '经典港剧与金庸武侠记忆', grad: 'linear-gradient(135deg,#1e40af,#10b981)', works: ['新闻女王', '使徒行者', '寻秦记'] }
  ];

  function applyVisualPrefs() {
    const oled = localStorage.getItem(PREF_OLED) === '1';
    const glass = localStorage.getItem(PREF_GLASS) !== '0';
    document.body.classList.toggle('solis-v2-oled', oled);
    document.body.classList.toggle('solis-v2-glass', glass);
  }

  function triggerDesktopSearch(keyword) {
    const modal = document.getElementById('solis-v2-discover-modal');
    if (modal) modal.classList.remove('open');
    const searchNav = document.querySelector('.nav-item[data-view="search"]');
    if (searchNav) searchNav.click();
    setTimeout(() => {
      const input = document.getElementById('search-page-input');
      if (input) {
        input.value = keyword;
        input.dispatchEvent(new Event('input', { bubbles: true }));
        input.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', bubbles: true }));
        const form = input.closest('form');
        if (form) form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
      }
    }, 80);
  }

  function mountV2Ui() {
    applyVisualPrefs();
    const navList = document.querySelector('#sidebar .nav-list');
    if (!navList || document.getElementById('btn-v2-discover')) return;

    const btn = document.createElement('button');
    btn.id = 'btn-v2-discover';
    btn.className = 'nav-item';
    btn.type = 'button';
    btn.title = '发现 · 曜影 2.0 策展与厂牌';
    btn.innerHTML = `
      <svg viewBox="0 0 24 24" width="21" height="21" fill="none" stroke="currentColor" stroke-width="1.8">
        <circle cx="12" cy="12" r="9"/>
        <polygon points="15.5,8.5 13.5,13.5 8.5,15.5 10.5,10.5" fill="currentColor" stroke="none"/>
      </svg>
      <span>发现</span>
    `;
    const firstChild = navList.children[1] || null;
    navList.insertBefore(btn, firstChild);

    const modal = document.createElement('div');
    modal.id = 'solis-v2-discover-modal';
    modal.innerHTML = `
      <div class="v2-discover-panel">
        <div class="v2-discover-head">
          <div>
            <h2>发现 · 曜影 2.0 策展中心</h2>
            <div style="font-size:12px;opacity:0.72;margin-top:3px;">点击任意高分影片或厂牌，立即触发桌面端多源并发聚搜</div>
          </div>
          <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
            <button id="v2-toggle-glass" class="v2-pill-btn">液态玻璃</button>
            <button id="v2-toggle-oled" class="v2-pill-btn">OLED 纯黑</button>
            <button id="v2-close-discover" class="v2-pill-btn">关闭</button>
          </div>
        </div>
        <div class="v2-hot-grid" id="v2-hot-grid"></div>
        <div style="display:flex;align-items:center;justify-content:space-between;margin-bottom:12px;flex-wrap:wrap;gap:8px;">
          <h3 style="margin:0;font-size:16px;font-weight:800;">全球精选影视厂牌（16）</h3>
          <div id="v2-studio-cats" style="display:flex;gap:6px;flex-wrap:wrap;"></div>
        </div>
        <div class="v2-studio-grid" id="v2-studio-grid"></div>
      </div>
    `;
    document.body.appendChild(modal);

    const hotGrid = modal.querySelector('#v2-hot-grid');
    HOT_LISTS.forEach((list) => {
      const card = document.createElement('div');
      card.className = 'v2-hot-card';
      card.style.background = list.grad;
      card.innerHTML = `<h3>${list.title}</h3><p>${list.sub}</p>`;
      list.items.forEach((name, idx) => {
        const row = document.createElement('div');
        row.className = 'v2-hot-item';
        row.innerHTML = `<span><b>${idx + 1}.</b> ${name}</span><span style="opacity:0.75;">搜片 ›</span>`;
        row.addEventListener('click', () => triggerDesktopSearch(name));
        card.appendChild(row);
      });
      hotGrid.appendChild(card);
    });

    const cats = ['全部', '好莱坞', '日漫名社', '流媒体', '华语精品'];
    let activeCat = '全部';
    const catBox = modal.querySelector('#v2-studio-cats');
    const studioGrid = modal.querySelector('#v2-studio-grid');

    function renderStudios() {
      studioGrid.innerHTML = '';
      STUDIOS.filter((s) => activeCat === '全部' || s.cat === activeCat).forEach((s) => {
        const card = document.createElement('div');
        card.className = 'v2-studio-card';
        card.style.background = s.grad;
        card.innerHTML = `
          <div class="v2-studio-eng">${s.eng}</div>
          <div class="v2-studio-name">${s.name}</div>
          <div class="v2-studio-tag">${s.tag}</div>
          <div style="margin-top:8px;font-size:11px;opacity:0.9;">代表作：${s.works.join(' / ')}</div>
        `;
        card.addEventListener('click', () => triggerDesktopSearch(s.works[0] || s.name));
        studioGrid.appendChild(card);
      });
    }

    cats.forEach((c) => {
      const b = document.createElement('button');
      b.className = 'v2-pill-btn' + (c === activeCat ? ' active' : '');
      b.textContent = c;
      b.addEventListener('click', () => {
        activeCat = c;
        catBox.querySelectorAll('.v2-pill-btn').forEach((el) => el.classList.toggle('active', el.textContent === c));
        renderStudios();
      });
      catBox.appendChild(b);
    });
    renderStudios();

    const glassBtn = modal.querySelector('#v2-toggle-glass');
    const oledBtn = modal.querySelector('#v2-toggle-oled');
    function syncBtns() {
      glassBtn.classList.toggle('active', localStorage.getItem(PREF_GLASS) !== '0');
      oledBtn.classList.toggle('active', localStorage.getItem(PREF_OLED) === '1');
    }
    syncBtns();
    glassBtn.addEventListener('click', () => {
      const next = localStorage.getItem(PREF_GLASS) === '0' ? '1' : '0';
      localStorage.setItem(PREF_GLASS, next);
      applyVisualPrefs();
      syncBtns();
    });
    oledBtn.addEventListener('click', () => {
      const next = localStorage.getItem(PREF_OLED) === '1' ? '0' : '1';
      localStorage.setItem(PREF_OLED, next);
      applyVisualPrefs();
      syncBtns();
    });

    btn.addEventListener('click', () => modal.classList.add('open'));
    modal.querySelector('#v2-close-discover').addEventListener('click', () => modal.classList.remove('open'));
    modal.addEventListener('click', (e) => { if (e.target === modal) modal.classList.remove('open'); });
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', mountV2Ui);
  } else {
    mountV2Ui();
  }
})();
