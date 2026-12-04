/* A1 Swaara — flagship build · vanilla JS, zero dependencies */
(function () {
  'use strict';

  const REPO_RAW = 'https://raw.githubusercontent.com/VarshuDev/A1Swaara_apk/main/';
  const REPO_GH_RAW = 'https://github.com/VarshuDev/A1Swaara_apk/raw/main/';
  const CACHE_KEY = 'a1swaara_live_release_v1';

  /* ───────── Baseline fallback release (kept current with v1.0.7) ───────── */
  let live = {
    version: '1.0.7',
    versionCode: 8,
    title: 'A1 Swaara v1.0.7 - Play Store-Style Background Auto-Update & Delta OTA',
    sizeBytes: 13584522,
    sizeLabel: '12.96 MB',
    minAndroid: 'Android 6.0+ (API 23)',
    sha256: '3649292b829619d7742f15626a0453d278226a92e75d4bd7ddebd7678c5d5f8a',
    changelog: '- Dual-Track Sovereign OTA System: Supports both Play Store-style background auto-updates and classic direct GitHub full APK downloads\n- Binary Delta Patching: Reconstructs new releases directly on-device from base.apk, cutting future update downloads by up to 65-85%\n- Android 12+ Silent Self-Updates: Background PackageInstaller sessions apply updates seamlessly without repetitive installer prompts\n- Autonomous Background Worker: Scheduled WorkManager OTA checks on unmetered Wi-Fi & healthy battery\n- Granular Settings Controls: Toggle Background Auto-Updates, Wi-Fi Only mode, and Silent Install permission inside Settings -> About',
    downloadUrl: REPO_GH_RAW + 'A1_Swaara_v1.0.7.apk',
    mirrorDownloadUrl: REPO_RAW + 'A1_Swaara_v1.0.7.apk',
    filename: 'A1_Swaara_v1.0.7.apk',
    date: '1 Dec 2026'
  };

  const FALLBACK_RELEASES = [
    {
      v: '1.0.7', date: '1 Dec 2026', size: '12.96 MB', current: true,
      sha: '3649292b829619d7742f15626a0453d278226a92e75d4bd7ddebd7678c5d5f8a',
      title: 'Play Store-Style Background Auto-Update & Delta OTA',
      notes: 'Dual-track sovereign OTA system with SWAARADIFF1 binary delta patching, Android 12+ silent self-updates via PackageInstaller, and autonomous WorkManager background checks.',
      file: 'A1_Swaara_v1.0.7.apk'
    },
    {
      v: '1.0.6', date: '25 Nov 2026', size: '12.94 MB',
      sha: 'c9d708a3d7f46cc5d773d257eca27266fc8d3eba72f25cf04e82facb7001a617',
      title: 'Live Jamming Firestore migration & real-time sync',
      notes: 'Live Jamming Firestore migration with real-time sync sovereignty and improved room stability.',
      file: 'A1_Swaara_v1.0.6.apk'
    },
    {
      v: '1.0.5', date: '22 Nov 2026', size: '12.94 MB',
      sha: '86e5c2fac2b7e32f46b981837a5bf53692a06afb83e5c79ecc714bfa6b31a0ba',
      title: 'Flagship editorial redesign',
      notes: 'Calm surfaces, universal flat artwork, streamlined EQ & Jam dialogs, and reactive stats telemetry.',
      file: 'A1_Swaara_v1.0.5.apk'
    },
    {
      v: '1.0.4', date: '20 Nov 2026', size: '12.84 MB',
      sha: '2ab0e8c35630271d801d730b75b578bc141f4073e6ef2839537abc40d950abd5',
      title: 'PC companion connect',
      notes: 'Pairing with the A1 Swaara Windows PC companion — playback follows you across devices.',
      file: 'A1_Swaara_v1.0.4.apk'
    },
    {
      v: '1.0.3', date: '13 Nov 2026', size: '12.81 MB',
      sha: 'e01626d384f1ffc8ce2ca3b08e97a61f47dcdc5875d3ced8f3483430bd7420cb',
      title: 'Android 16 stability',
      notes: 'Android 16 stability pass — background playback and media-button reliability.',
      file: 'A1_Swaara_v1.0.3.apk'
    },
    {
      v: '1.0.2', date: '12 Nov 2026', size: '12.81 MB',
      sha: '3fa4f777799619f32b8ffe76d22ada2dd9a2ed5314ac7288009f195078f5a7e1',
      title: 'R8 + SWR cache',
      notes: 'R8-optimised build; stale-while-revalidate stream cache for instant replays.',
      file: 'A1_Swaara_v1.0.2.apk'
    },
    {
      v: '1.0.1', date: '12 Nov 2026', size: '~12.8 MB',
      sha: '',
      title: 'Track-tap crash fix',
      notes: 'Crash fix when tapping a track row from search results. Source-only release.',
      file: null
    },
    {
      v: '1.0', date: '2 Nov 2026', size: '~12.8 MB',
      sha: '',
      title: 'The first cut',
      notes: 'The first public cut — 320 kbps streams, synced lyrics, 10-band EQ, offline downloads.',
      file: null
    }
  ];

  /* ───────── Reveal on scroll ───────── */
  const io = new IntersectionObserver(entries => {
    for (const entry of entries) {
      if (entry.isIntersecting) { entry.target.classList.add('in'); io.unobserve(entry.target); }
    }
  }, { threshold: 0.14, rootMargin: '0px 0px -6% 0px' });
  document.querySelectorAll('.reveal').forEach(el => io.observe(el));

  /* ───────── Ticker: duplicate for seamless loop ───────── */
  const ticker = document.getElementById('tickerTrack');
  if (ticker) ticker.innerHTML += ticker.innerHTML;

  /* ───────── Toast ───────── */
  const toastEl = document.getElementById('toast');
  let toastTimer = 0;
  function toast(msg) {
    if (!toastEl) return;
    toastEl.textContent = msg;
    toastEl.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toastEl.classList.remove('show'), 2800);
  }

  /* ───────── Download buttons → toast ───────── */
  document.querySelectorAll('.download-cta').forEach(btn =>
    btn.addEventListener('click', () => {
      const href = btn.getAttribute('href') || '';
      if (href.endsWith('.apk')) {
        toast('Downloading A1 Swaara v' + live.version + ' · ' + live.sizeLabel);
      }
    })
  );

  /* ───────── Copy SHA-256 ───────── */
  const shaBtn = document.getElementById('copySha');
  const shaText = document.getElementById('shaText');
  if (shaBtn) {
    shaBtn.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText((shaText ? shaText.textContent : live.sha256).trim());
        shaBtn.textContent = 'Copied';
        toast('SHA-256 fingerprint copied.');
      } catch (_) { toast('Copy blocked by the browser — select the hash text instead.'); }
      setTimeout(() => { shaBtn.textContent = 'Copy'; }, 1800);
    });
  }

  /* ───────── Equalizer demo ───────── */
  const eqDemo = document.getElementById('eqDemo');
  const EQ_FREQS = ['31', '62', '125', '250', '500', '1k', '2k', '4k', '8k', '16k'];
  const EQ_PRESETS = {
    flat:   [0.35, 0.35, 0.35, 0.35, 0.35, 0.35, 0.35, 0.35, 0.35, 0.35],
    bass:   [0.96, 0.86, 0.70, 0.48, 0.34, 0.30, 0.32, 0.38, 0.42, 0.46],
    vocal:  [0.28, 0.30, 0.36, 0.52, 0.80, 0.95, 0.88, 0.55, 0.36, 0.30],
    treble: [0.18, 0.20, 0.26, 0.34, 0.42, 0.50, 0.64, 0.78, 0.90, 0.98]
  };
  if (eqDemo) {
    const fills = EQ_FREQS.map(f => {
      const band = document.createElement('div'); band.className = 'eq-band';
      const fill = document.createElement('div'); fill.className = 'eq-fill'; fill.style.height = '34px';
      const lab = document.createElement('div'); lab.className = 'eq-freq'; lab.textContent = f;
      band.appendChild(fill); band.appendChild(lab); eqDemo.appendChild(band);
      return fill;
    });
    let baseHeights = EQ_PRESETS.bass.map(v => v * 118 + 10);
    const applyPreset = (name) => {
      const curve = EQ_PRESETS[name] || EQ_PRESETS.bass;
      baseHeights = curve.map(v => v * 118 + 10);
      fills.forEach((fill, i) => { fill.style.height = Math.round(baseHeights[i]) + 'px'; });
      document.querySelectorAll('.eq-preset').forEach(b => b.setAttribute('aria-pressed', String(b.dataset.preset === name)));
    };
    document.querySelectorAll('.eq-preset').forEach(b => b.addEventListener('click', () => applyPreset(b.dataset.preset)));
    applyPreset('bass');
    if (!window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
      let tick = 0;
      setInterval(() => {
        tick += 1;
        fills.forEach((fill, i) => { fill.style.height = Math.max(8, baseHeights[i] + Math.sin(tick * 0.55 + i * 1.7) * 4.5) + 'px'; });
      }, 130);
    }
  }

  /* ───────── Karaoke demo ───────── */
  const lineEl = document.getElementById('karaokeLine');
  const barEl = document.getElementById('karaokeBar');
  const timeEl = document.getElementById('karaokeTime');
  if (lineEl && barEl && timeEl) {
    const LINE = 'City lights are calling and the night is young';
    const DURATION = 24;
    lineEl.textContent = '';
    const words = LINE.split(' ').map(w => {
      const span = document.createElement('span');
      span.className = 'karaoke-word'; span.textContent = w + ' ';
      lineEl.appendChild(span); return span;
    });
    const POS = words.map((_, i) => (i / words.length) * 0.92 + 0.04);
    const fmt = t => Math.floor(t / 60) + ':' + String(Math.floor(t % 60)).padStart(2, '0');
    const start = performance.now();
    setInterval(() => {
      const t = ((performance.now() - start) / 1000) % (DURATION + 2.4);
      const progress = Math.min(1, t / DURATION);
      barEl.style.width = (progress * 100).toFixed(1) + '%';
      timeEl.textContent = fmt(Math.min(t, DURATION)) + ' / 0:' + DURATION;
      words.forEach((w, i) => w.classList.toggle('sung', progress >= POS[i]));
    }, 120);
  }

  /* ───────── Offline (airplane) demo ───────── */
  const planeToggle = document.getElementById('planeToggle');
  const planeLabel = document.getElementById('planeLabel');
  const planeCaption = document.getElementById('planeCaption');
  if (planeToggle) {
    planeToggle.addEventListener('click', () => {
      const off = planeToggle.getAttribute('aria-pressed') === 'true';
      const next = !off;
      planeToggle.setAttribute('aria-pressed', String(next));
      if (planeLabel) planeLabel.textContent = next ? 'INTERNET — OFF' : 'INTERNET — ON';
      if (planeCaption) planeCaption.textContent = next ? 'Offline · playing from storage' : 'Connected to InnerTube';
      toast(next ? 'Airplane mode on — saved songs keep playing.' : 'Back online — streams resume instantly.');
    });
  }

  /* ───────── Helpers for live version sync ───────── */
  function esc(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function compareVer(a, b) {
    const pa = String(a).replace(/^v/i, '').split('.').map(n => parseInt(n, 10) || 0);
    const pb = String(b).replace(/^v/i, '').split('.').map(n => parseInt(n, 10) || 0);
    const len = Math.max(pa.length, pb.length);
    for (let i = 0; i < len; i++) {
      const diff = (pa[i] || 0) - (pb[i] || 0);
      if (diff !== 0) return diff;
    }
    return 0;
  }

  function cleanTitle(rawTitle, version) {
    if (!rawTitle) return 'Latest release';
    const re = new RegExp('^A1\\s+Swaara\\s+v?' + String(version).replace(/\./g, '\\.') + '\\s*[-—:]\\s*', 'i');
    return rawTitle.replace(re, '').trim() || rawTitle;
  }

  function parseFilename(url, version) {
    if (url) {
      const m = url.match(/\/([^/?#]+\.apk)(?:[?#]|$)/i);
      if (m) return m[1];
    }
    return 'A1_Swaara_v' + version + '.apk';
  }

  function normalizeVersionJson(data) {
    if (!data || !data.version) return null;
    const version = String(data.version).replace(/^v/i, '').trim();
    const downloadUrl = data.downloadUrl || (REPO_GH_RAW + 'A1_Swaara_v' + version + '.apk');
    const filename = parseFilename(downloadUrl, version);
    const mirrorDownloadUrl = data.mirrorDownloadUrl || (REPO_RAW + filename);
    const sizeBytes = Number(data.sizeBytes) || live.sizeBytes;
    const sizeLabel = data.sizeLabel || (sizeBytes ? (sizeBytes / (1024 * 1024)).toFixed(2) + ' MB' : live.sizeLabel);
    return {
      version,
      versionCode: Number(data.versionCode) || 0,
      title: data.title || ('A1 Swaara v' + version),
      sizeBytes,
      sizeLabel,
      minAndroid: data.minAndroid || 'Android 6.0+ (API 23)',
      sha256: String(data.sha256 || '').trim().toLowerCase(),
      changelog: String(data.changelog || '').trim(),
      downloadUrl,
      mirrorDownloadUrl,
      filename,
      date: data.releaseDate || ''
    };
  }

  function parseReadmeReleases(md) {
    if (!md) return [];
    const rows = [];
    const lines = md.split(/\r?\n/);
    for (const line of lines) {
      if (!line.trim().startsWith('|')) continue;
      const cells = line.split('|').slice(1, -1).map(c => c.trim());
      if (cells.length < 6) continue;
      const vMatch = cells[0].match(/v?(\d+\.\d+(?:\.\d+)?)/i);
      if (!vMatch) continue;
      const v = vMatch[1];
      const size = cells[2].replace(/\*\*/g, '').trim();
      const linkMatch = cells[4].match(/\(([^)]+\.apk)\)/i);
      const file = linkMatch ? linkMatch[1].replace(/^.*\//, '') : ('A1_Swaara_v' + v + '.apk');
      const shaMatch = cells[5].match(/([a-f0-9]{64})/i);
      const sha = shaMatch ? shaMatch[1].toLowerCase() : '';
      rows.push({ v, size, file, sha });
    }
    return rows;
  }

  function mergeReleases(latest, readmeRows) {
    const byVer = new Map();
    for (const r of FALLBACK_RELEASES) {
      byVer.set(r.v, Object.assign({}, r, { current: false }));
    }
    for (const row of readmeRows) {
      const existing = byVer.get(row.v) || {};
      byVer.set(row.v, {
        v: row.v,
        date: existing.date || 'GitHub release',
        size: row.size || existing.size || '',
        sha: row.sha || existing.sha || '',
        title: existing.title || ('A1 Swaara v' + row.v),
        notes: existing.notes || ('Verified R8-optimised APK package (' + (row.size || '') + ').'),
        file: row.file || existing.file || ('A1_Swaara_v' + row.v + '.apk'),
        downloadUrl: existing.downloadUrl || (REPO_GH_RAW + (row.file || ('A1_Swaara_v' + row.v + '.apk'))),
        current: false
      });
    }
    if (latest && latest.version) {
      const existing = byVer.get(latest.version) || {};
      const shortNotes = latest.changelog
        ? latest.changelog.split(/\r?\n/).map(s => s.replace(/^-\s*/, '').trim()).filter(Boolean).slice(0, 2).join(' · ')
        : existing.notes;
      byVer.set(latest.version, {
        v: latest.version,
        date: latest.date || existing.date || 'Latest release',
        size: latest.sizeLabel || existing.size,
        sha: latest.sha256 || existing.sha || '',
        title: cleanTitle(latest.title, latest.version),
        notes: shortNotes || existing.notes || 'Latest production release.',
        changelog: latest.changelog || '',
        file: latest.filename || ('A1_Swaara_v' + latest.version + '.apk'),
        downloadUrl: latest.downloadUrl,
        current: true
      });
    }
    const list = Array.from(byVer.values()).sort((a, b) => compareVer(b.v, a.v));
    if (list.length && !list.some(r => r.current)) list[0].current = true;
    return list;
  }

  function applyLatestToDom(info) {
    live = Object.assign({}, live, info);
    const vStr = 'v' + live.version;
    const minShort = live.minAndroid.replace(/\s*\(API.*\)/i, '').trim() || 'Android 6.0+';
    const shortSha = live.sha256 ? (live.sha256.slice(0, 8) + '…' + live.sha256.slice(-8)) : '';
    const sizeNum = live.sizeLabel.replace(/\s*MB/i, '').trim();
    const bytesFmt = live.sizeBytes ? Number(live.sizeBytes).toLocaleString('en-US') : '';

    document.querySelectorAll('[data-live]').forEach(el => {
      const key = el.dataset.live;
      if (key === 'ver') el.textContent = vStr;
      else if (key === 'size-label') el.textContent = live.sizeLabel;
      else if (key === 'size-num') el.textContent = sizeNum;
      else if (key === 'apk-name') el.textContent = live.filename;
      else if (key === 'sha-short') el.textContent = shortSha;
      else if (key === 'sha-label') el.textContent = 'SHA-256 (' + vStr + ')';
      else if (key === 'sticky-meta') el.textContent = vStr + ' · Free · ' + live.sizeLabel;
      else if (key === 'dl-btn-label') el.textContent = 'Download ' + vStr;
      else if (key === 'dl-btn-sub') el.textContent = live.sizeLabel + ' · SHA-256 verified below';
      else if (key === 'hero-sub') el.textContent = vStr + ' · ' + live.sizeLabel + ' · APK';
      else if (key === 'cta-sub-android') el.textContent = vStr + ' · ' + minShort + ' · ' + live.sizeLabel;
      else if (key === 'cta-sub-size-android') el.textContent = live.sizeLabel + ' · ' + minShort;
      else if (key === 'cta-sub-latest') el.textContent = 'Latest · ' + live.sizeLabel;
      else if (key === 'cta-sub-free') el.textContent = vStr + ' · Free · ' + minShort;
      else if (key === 'dl-meta') el.textContent = (live.date ? ('Released ' + live.date) : ('Build ' + live.versionCode)) + ' · ' + live.sizeLabel + ' · ' + minShort + ' · R8-optimised';
      else if (key === 'dl-title') el.textContent = vStr + ' — ' + cleanTitle(live.title, live.version);
      else if (key === 'sha-cmd-unix') el.textContent = 'sha256sum ' + live.filename;
      else if (key === 'sha-cmd-win') el.textContent = 'certutil -hashfile ' + live.filename + ' SHA256';
      else if (key === 'pkg-spec') el.textContent = live.filename + ' · R8-optimised · ' + live.sizeLabel;
      else if (key === 'pkg-spec-full') el.textContent = live.filename + ' · R8-optimised release build · ' + live.sizeLabel + (bytesFmt ? ' (' + bytesFmt + ' bytes)' : '');
      else if (key === 'size-bytes-parens') el.textContent = live.sizeLabel + (bytesFmt ? ' = ' + bytesFmt + ' bytes' : '');
    });

    document.querySelectorAll('a[data-live="apk-href"]').forEach(a => {
      a.setAttribute('href', live.downloadUrl);
      a.setAttribute('data-version', vStr);
    });
    document.querySelectorAll('a[data-live="mirror-href"]').forEach(a => {
      a.setAttribute('href', live.mirrorDownloadUrl);
    });

    if (shaText && live.sha256) shaText.textContent = live.sha256;
  }

  /* ───────── Release archive rendering ───────── */
  const dlCell = r => {
    if (!r.file) {
      return '<span class="rel-src">Source only</span>';
    }
    const url = r.downloadUrl || (REPO_GH_RAW + r.file);
    return `<a class="rel-dl" href="${esc(url)}" download data-version="v${esc(r.v)}">APK<svg width="10" height="12" viewBox="0 0 10 12" fill="none" aria-hidden="true"><path d="M5 0v8m0 0L1.8 5M5 8l3.2-3M1 11h8" stroke="currentColor" stroke-width="1.3" stroke-linecap="round" stroke-linejoin="round"/></svg></a>`;
  };

  function renderReleases(list) {
    const tbody = document.getElementById('timeline');
    if (tbody) {
      tbody.innerHTML = list.map(r => `
        <tr class="${r.current ? 'current' : ''}">
          <td class="rel-ver">v${esc(r.v)}${r.current ? '<span class="current-flag">Current</span>' : ''}</td>
          <td class="rel-date">${esc(r.date)}</td>
          <td class="rel-size">${esc(r.size)}</td>
          <td class="rel-notes">${esc(r.notes)}</td>
          <td>${dlCell(r)}</td>
        </tr>`).join('');
    }

    const dlBody = document.getElementById('downloadReleasesBody');
    if (dlBody) {
      dlBody.innerHTML = list.map(r => {
        const url = r.file ? (r.downloadUrl || (REPO_GH_RAW + r.file)) : 'https://github.com/VarshuDev/A1Swaara_apk/commits/main';
        const shaCell = r.sha
          ? `<td class="sha-chip">${esc(r.sha.slice(0, 12))}</td>`
          : '<td class="rel-src">Source only</td>';
        const actionCell = r.file
          ? `<td><a class="rel-dl" href="${esc(url)}" download data-version="v${esc(r.v)}">APK ↓</a></td>`
          : `<td><a class="rel-src" style="text-decoration:none;color:var(--white-dim)" href="${esc(url)}">history →</a></td>`;
        return `<tr class="${r.current ? 'current' : ''}"><td class="rel-ver">v${esc(r.v)}${r.current ? '<span class="current-flag">Current</span>' : ''}</td><td class="rel-size">${esc(r.size)}</td>${shaCell}${actionCell}</tr>`;
      }).join('');
    }

    const relFullBody = document.getElementById('releasesFullBody');
    if (relFullBody) {
      relFullBody.innerHTML = list.map(r => {
        const url = r.file ? (r.downloadUrl || (REPO_GH_RAW + r.file)) : 'https://github.com/VarshuDev/A1Swaara_apk/commits/main';
        const shaCell = r.sha
          ? `<td><span class="sha-chip">${esc(r.sha)}</span></td>`
          : '<td class="rel-src">source-only</td>';
        const actionCell = r.file
          ? `<td><a class="rel-dl" href="${esc(url)}" download data-version="v${esc(r.v)}">APK ↓</a></td>`
          : `<td><a class="rel-src" style="color:var(--white-dim);text-decoration:none" href="${esc(url)}">commits →</a></td>`;
        return `<tr class="${r.current ? 'current' : ''}"><td class="rel-ver">v${esc(r.v)}${r.current ? '<span class="current-flag">Current</span>' : ''}</td><td class="rel-date">${esc(r.date)}</td><td class="rel-size">${esc(r.size)}</td>${shaCell}${actionCell}</tr>`;
      }).join('');
    }

    const cardsWrap = document.getElementById('releaseCards');
    if (cardsWrap) {
      cardsWrap.innerHTML = list.map(r => `
        <article class="rel-card">
          <div><h3>v${esc(r.v)}${r.current ? ' · <span style="color:var(--red)">current</span>' : ''}</h3>
          <p class="rel-card-meta">${esc(r.date)} · ${esc(r.size)}</p><p>${esc(r.notes)}</p></div>
          ${dlCell(r)}
        </article>`).join('');
    }

    const changelogsEl = document.getElementById('releaseChangelogs');
    if (changelogsEl) {
      changelogsEl.innerHTML = list.map((r, idx) => {
        const body = r.changelog
          ? r.changelog.split(/\r?\n/).map(s => esc(s.replace(/^-\s*/, '').trim())).filter(Boolean).join('<br>• ')
          : esc(r.notes);
        const bodyHtml = r.changelog ? ('• ' + body) : body;
        return `<details class="faq-simple" style="background:var(--black);border-color:var(--line)"${idx === 0 ? ' open' : ''}><summary style="color:var(--white)">v${esc(r.v)} — ${esc(r.title || 'Release')} (${esc(r.date)})</summary><div class="faq-simple-body" style="color:var(--white-dim);border-color:var(--line)">${bodyHtml}</div></details>`;
      }).join('');
    }

    document.querySelectorAll('.rel-dl').forEach(a =>
      a.addEventListener('click', () => toast('Downloading ' + (a.dataset.version || 'release') + ' from GitHub…'))
    );
  }

  /* Paint immediately with cached live release (if present) or baseline fallback */
  try {
    const cached = JSON.parse(sessionStorage.getItem(CACHE_KEY) || 'null');
    if (cached && cached.latest && compareVer(cached.latest.version, live.version) >= 0) {
      applyLatestToDom(cached.latest);
      renderReleases(mergeReleases(live, cached.readmeRows || []));
    } else {
      applyLatestToDom(live);
      renderReleases(mergeReleases(live, []));
    }
  } catch (_) {
    applyLatestToDom(live);
    renderReleases(mergeReleases(live, []));
  }

  /* Fetch latest manifest + README table directly from GitHub on every load */
  (async function syncLiveRelease() {
    const cb = '?cb=' + Date.now();
    try {
      const [verRes, mdRes] = await Promise.all([
        fetch(REPO_RAW + 'version.json' + cb, { cache: 'no-store' }),
        fetch(REPO_RAW + 'README.md' + cb, { cache: 'no-store' }).catch(() => null)
      ]);
      if (!verRes.ok) return;
      const verJson = await verRes.json();
      const parsed = normalizeVersionJson(verJson);
      if (!parsed) return;
      const mdText = mdRes && mdRes.ok ? await mdRes.text() : '';
      const readmeRows = parseReadmeReleases(mdText);

      /* Preserve known date for matching version if version.json doesn't specify one */
      if (!parsed.date) {
        const known = FALLBACK_RELEASES.find(r => r.v === parsed.version);
        if (known) parsed.date = known.date;
      }

      applyLatestToDom(parsed);
      renderReleases(mergeReleases(parsed, readmeRows));
      try {
        sessionStorage.setItem(CACHE_KEY, JSON.stringify({ latest: parsed, readmeRows }));
      } catch (_) {}
    } catch (_) {
      /* Offline or blocked — baseline fallback remains active */
    }
  })();

  /* ───────── FAQ ───────── */
  const FAQ = [
    { q: 'Is it really, actually free?', a: 'Yes — free forever, as in GPLv3 open source. No ads, no subscription tiers, no in-app purchases. The app is free because the source code is public and nobody is charging anybody.' },
    { q: 'Why isn’t it on the Play Store?', a: 'Google’s policies don’t permit apps that stream YouTube’s catalogue directly — hosted players must license every stream they play. That’s why distribution happens here and on GitHub: the official, hash-verifiable channel. The source is fully auditable.' },
    { q: 'Chrome says the download could be harmful. Really?', a: 'Chrome flags every APK that didn’t come from the Play Store — a default friction, not a verdict. You can verify the exact file against the published SHA-256 fingerprint (Features & install, above), or read every line of source on GitHub. Both checks are public and permanent.' },
    { q: 'Which Android versions will it run on?', a: 'Android 6.0 (Marshmallow) or newer — effectively every phone sold since 2015. The install is about 13 MB; streaming adapts from 128 kbps Data Saver to 320 kbps Ultra HQ.' },
    { q: 'Does it drain data or battery?', a: 'Streams run over HTTP/3 with a 240-second lookahead buffer, so brief signal drops never interrupt a song. An hour of music at 128 kbps costs roughly 60 MB. Background playback is native — the screen can sleep, the music cannot stop.' },
    { q: 'How do updates arrive?', a: 'The app checks a small version.json manifest over the air. When a new build ships, it shows a friendly note offering the update — never an interruption. You can also reinstall from this page any time; Android upgrades the existing install in place.' },
    { q: 'Who can see what I listen to?', a: 'Only you. Playlists, history and downloads live in the app’s private storage on your device. There is no telemetry, no analytics SDK, no advertising identifier — the only network traffic is the stream itself and the version check.' },
    { q: 'Is there a Windows version?', a: 'Yes — A1 Swaara for Windows exists as a companion edition with the same Jam rooms and a 40-bar spectrum visualizer. And if you’d rather not install anything at all, the browser edition runs at swaara.devs.li.' }
  ];
  const faqList = document.getElementById('faqList');
  if (faqList) {
    faqList.innerHTML = FAQ.map((item, i) => `
      <div class="faq-item${i === 0 ? ' open' : ''}">
        <button class="faq-q" aria-expanded="${i === 0}"><span>${item.q}</span><span class="faq-x" aria-hidden="true">+</span></button>
        <div class="faq-a"><div class="faq-a-inner"><p>${item.a}</p></div></div>
      </div>`).join('');
    faqList.querySelectorAll('.faq-q').forEach(btn => {
      btn.addEventListener('click', () => {
        const item = btn.closest('.faq-item');
        const open = item.classList.toggle('open');
        btn.setAttribute('aria-expanded', String(open));
      });
    });
  }
})();
