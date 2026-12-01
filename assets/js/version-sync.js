/* ===== 站点版本号自动注入（AutoSwipe） =====
 * 目的：发新版本时，官网不需要改任何 HTML —— 页面里的版本号由这份脚本在运行时从发布页读取后写入。
 *
 * 页面侧只需在元素上加这些属性，值随便写一个占位即可：
 *   <span data-app-version>v1.1.3.0</span>        显示成 v1.1.3.0
 *   <span data-app-version-plain>1.1.3.0</span>   显示成 1.1.3.0
 *   <span data-app-release-date>2026-12-01</span> 显示成发布日期（取发布页时间）
 *
 * 另外会自动把 <script type="application/ld+json"> 里的 softwareVersion 改成当前版本。
 * 取不到（断网 / API 限流）就保持 HTML 里的静态值，并把 <html data-version-source="static">。
 */
(function () {
  var GH = 'https://api.github.com/repos/neurotracee/auto-swipe/releases/latest';
  var GT = 'https://gitee.com/api/v5/repos/bio234/auto-swipe/releases/latest';
  var CACHE = 'autoswipe_version_sync_v1';
  var TTL = 10 * 60 * 1000;

  function setAll(sel, val) {
    document.querySelectorAll(sel).forEach(function (el) { el.textContent = val; });
  }

  function paint(info) {
    if (!info || !info.version) { return false; }
    var plain = String(info.version).replace(/^v/i, '');
    setAll('[data-app-version]', 'v' + plain);
    setAll('[data-app-version-plain]', plain);
    if (info.date) { setAll('[data-app-release-date]', info.date); }

    document.querySelectorAll('script[type="application/ld+json"]').forEach(function (ld) {
      try {
        var data = JSON.parse(ld.textContent);
        if (data && typeof data === 'object' && 'softwareVersion' in data) {
          data.softwareVersion = plain;
          ld.textContent = JSON.stringify(data);
        }
      } catch (e) { /* 不是合法 JSON-LD 就跳过，不阻断页面 */ }
    });

    document.documentElement.setAttribute('data-app-version', plain);
    document.documentElement.setAttribute('data-version-source', 'release-api');
    return true;
  }

  function readCache() {
    try {
      var c = JSON.parse(sessionStorage.getItem(CACHE) || 'null');
      if (c && c.at && Date.now() - c.at < TTL && c.info) { return c.info; }
    } catch (e) {}
    return null;
  }

  function writeCache(info) {
    try { sessionStorage.setItem(CACHE, JSON.stringify({ at: Date.now(), info: info })); } catch (e) {}
  }

  function getJSON(url, ms) {
    return new Promise(function (resolve, reject) {
      var ctl = typeof AbortController !== 'undefined' ? new AbortController() : null;
      var timer = setTimeout(function () { if (ctl) { ctl.abort(); } reject(new Error('timeout')); }, ms || 6000);
      fetch(url, {
        headers: { Accept: 'application/json' },
        signal: ctl ? ctl.signal : undefined,
        cache: 'no-store'
      }).then(function (r) {
        clearTimeout(timer);
        if (!r.ok) { throw new Error('HTTP ' + r.status); }
        return r.json();
      }).then(resolve, function (e) { clearTimeout(timer); reject(e); });
    });
  }

  function toInfo(tag, date) {
    if (!tag) { return null; }
    return { version: tag, date: date ? String(date).slice(0, 10) : '' };
  }

  var cached = readCache();
  if (cached && paint(cached)) { return; }

  getJSON(GH, 6000)
    .then(function (d) { return toInfo(d.tag_name || d.name, d.published_at); })
    .catch(function () {
      return getJSON(GT, 6000).then(function (d) { return toInfo(d.tag_name || d.name, d.created_at); });
    })
    .then(function (info) {
      if (info && paint(info)) { writeCache(info); }
    })
    .catch(function () {
      document.documentElement.setAttribute('data-version-source', 'static');
    });
})();
