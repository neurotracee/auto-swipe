# 官网 SEO / GEO 资产说明

本站是 AutoSwipe（自动滑屏器）的项目主页，纯静态、单仓库、零预算。
目标：国内引擎（百度 / 搜狗 / 360 / 头条）能被正确抓取与描述；AI 助手引用时不吹牛。

- 中文站：<https://neurotracee.github.io/auto-swipe/>
- 英文页：<https://neurotracee.github.io/auto-swipe/en/>
- 发布方式：`deploy.sh` 把 `site/` 推到 `gh-pages`，GitHub Pages 直接吃这个分支，无构建步骤。

> 内容说明：本页与站点文案由 AI 生成、部分内容经 AI 辅助整理；版本与功能信息以发布页说明和安装后的实际界面为准。

---

## 一、仓库里有哪些资产

| 文件 | 放在哪 | 作用 |
| --- | --- | --- |
| `index.html` | `site/` | 中文首页。正文 + canonical + OG/Twitter 卡 + `SoftwareApplication` / `FAQPage` 结构化数据 |
| `en/index.html` | `site/en/` | 英文页。与中文页同结构同源生成，独立 canonical 与 hreflang |
| `sitemap.xml` | `site/` | 两条 URL（`/`、`/en/`），带 `hreflang` 交替与 `lastmod` |
| `robots.txt` | `site/` | 显式放行主要搜索引擎与 AI 爬虫，声明 Sitemap |
| `llms.txt` | `site/` | 给 AI 的简报（**低优先级**，已声明低于正文与结构化数据） |
| `og-cover.png` | `site/assets/` | 1200×630 分享封面，被两页的 `og:image` / `twitter:image` 引用 |
| `<32 位 hex>.txt` | `site/` | IndexNow 站点归属校验文件，文件名即 key，内容也是 key |
| `seo.py` | `site/` | 一处改、全站同步：canonical / og:url / hreflang / sitemap / robots |
| `indexnow.py` | `site/` | 内容更新后通知 Bing / Yandex / Seznam 来抓 |

这些文件放在 `site/` 下是有意的：`site/` 就是发布根，`llms.txt`、校验文件必须能从站点根直接访问；`seo.py` / `indexnow.py` 与它们操作的文件同目录，`cd site && python seo.py --check` 就能跑。

---

## 二、canonical 与多语言：只有一个权威地址

站点同时存在中文与英文两个地址，如果各自声明自己是权威页，搜索引擎会在两条 URL 之间二选一。约定：

- 中文页 canonical = `https://neurotracee.github.io/auto-swipe/`
- 英文页 canonical = `https://neurotracee.github.io/auto-swipe/en/`
- 两页都带三条 hreflang：`zh-CN` / `en` / `x-default`（x-default 指向中文首页）
- sitemap 里每条 URL 也带同一组 `xhtml:link` 交替

**不要手改这四类标签**，统一走脚本：

```bash
cd site
python seo.py --check        # 只检查，不一致返回码 1
python seo.py --base https://新域名/   # 切换权威地址（四类标签 + sitemap + robots 一起改）
```

换镜像域名时尤其要用它：手改必然漏掉英文页或 hreflang 的某一条。

> 已知坑（已在脚本里修掉）：`<loc>` 不能用「全局替换第一条」的写法，否则多页站点会被压成一条；中英两页的 hreflang 书写顺序不同，必须逐条按语言改写，不能整块匹配。

---

## 三、IndexNow：免账号通知 Bing 系

1. 站点根放 `<32 位十六进制>.txt`，文件名即 key，内容也是 key（已随仓库发布）。
2. `python indexnow.py` 把 `host` / `key` / `keyLocation` / `urlList` POST 到两个端点。
3. 返回 200 或 202 = 已接受，不等于已收录。

- 百度、搜狗、360 **都不支持** IndexNow，只能登录各自站长平台后台提交。
- `python indexnow.py --dry` 可以先看要提交什么，不发请求。

---

## 四、llms.txt 的定位

`/llms.txt` 是给 AI 助手与检索型爬虫的「快速框架」：一句话是什么、适合谁、不适用什么、关键事实、页面清单。

它明确写了**优先级低于正文与结构化数据**——AI 摘要时应以首页正文、`SoftwareApplication`、`FAQPage` 为准。这样做的原因很实际：简报写短了必然丢条件，丢条件就会被摘成「能自动刷视频的万能工具」，那比不被引用更糟。

---

## 五、每次改站点后的自查清单

```bash
python build.py              # 重建中英两页（改模板后必须跑）
cd site && python seo.py --check
```

- [ ] `python build.py` 输出里「英文页仍含中文」只应剩两类：语言按钮「中文」、必须保留的署名原文；多一条就是漏译
- [ ] `seo.py --check` 全绿（两页 canonical / og / hreflang、sitemap、robots 一致）
- [ ] `sitemap.xml` 的 `lastmod` 是否更新为实际修改日期
- [ ] 390px 宽下无横向溢出（`scrollWidth == clientWidth`）
- [ ] 页头细条、页脚「内容说明」是否还在（AI 生成说明不能丢）
- [ ] `robots.txt` 仍是放行状态，不要为了「防抄袭」把爬虫挡在门外
- [ ] 部署后手动访问一次 `/robots.txt`、`/sitemap.xml`、`/llms.txt`，确认 200 且不是 GitHub 的 404 页
- [ ] `site/index.html` 是否仍在 125 KB 以内（超了就先看有没有把图内联回去）

---

## 五点五、页面体积：为什么要拆文件（必应口径）

必应给 HTML 一个约 **125 KB** 的软限制：超过会在站长后台提示「HTML size is too long」，
风险是爬虫可能不缓存全部内容与链接（Googlebot 则是 2 MB 硬截断，超过直接不看）。
本站曾经把 7 张截图 base64 内联进 HTML，单页 945 KB，正是这个提示的来源。

现在的构建策略是**一套模板、两种产物**：

| 产物 | 图片来源 | 样式/脚本 | 体积 |
| --- | --- | --- | --- |
| `site/index.html`、`site/en/index.html`（网站版） | `assets/web/*` 外链 | 外链 `assets/css/site.css`、`assets/js/app-*.js` | 约 44 KB / 59 KB |
| `index.html`、`…_v2.html`、M 盘副本（单文件版） | base64 内联 | 内联 | 约 944 KB |

要点：

- 外链图片能被 CDN 缓存，手机首屏不必等整页 HTML 下载完才看到图，**普通访问反而更快**；
- 每个文件各占一份抓取预算：CSS 36 KB、JS 14 KB、单张图 35–160 KB，任何单个文件都远低于上限；
- 单文件版仍然保留，用于「发给别人、双击即看」，不依赖目录结构；
- 结构化数据（`SoftwareDisplay`/`FAQPage` 的 JSON-LD）**保持内联**，那是给抓取方直接读的，不能外链。

改图或改样式后必须 `python build.py` 再部署，否则 `site/assets/` 里是旧文件。

---

## 五点六、对照必应 2026 版准则（逐条体检结果）

准则原文：https://www.bing.com/webmasters/help/webmaster-guidelines-30fba23a
（该页是 JS 渲染，抓正文要么用浏览器、要么走 `/webmasters/api/help/articles/versions/*`。）

| 准则 | 我们的状态 | 处理 |
| --- | --- | --- |
| §2 可发现性（IndexNow / sitemap / 内链 / 外链） | IndexNow 可用；仓库 README 已链到本站（唯一外部入链） | sitemap 需在站长后台手填一次，见下 |
| §3 sitemap 的 lastmod 要准 | 原来两条 URL 都写死同一天 | `build.py` 的 `stamp_sitemap()` 取「模板 / en_map.py 里较新的修改时间」写入，不再每次部署刷成当下 |
| §6 合并重复 URL | `/`、`/index.html` 都是 200，靠 canonical 收敛 | 保持 canonical，不额外屏蔽 |
| §8 允许高效抓取与渲染 | 图片/CSS/JS 全部外链，正文是静态 HTML | 达标 |
| §10 robots.txt 与 meta 指令 | 无 NOINDEX / NOSNIPPET / NOARCHIVE / NOCACHE | 达标 |
| §12 图片要能被理解 | 7 张图全部有 alt | 达标 |
| §13 标题层级要合逻辑 | **原来 h2 直接跳 h4、页脚跳 h5** | 已把 `.param/.term` 的 h4 与页脚的 h5 统一为 h3，两页现在单 H1、零跳级 |
| §13 title / description 不能过短过长 | 英文描述原来 287 字符 | 收到 157 字符 |
| §16 实体命名一致 | 英文页作者区标题原来中文打头 | 改成英文打头、中文作小字对照 |
| §17 一个 URL 一个主题 | 首页是产品介绍页，主题明确 | 达标 |
| §19 内容准确且不过时 | 版本号由 `version-sync.js` 运行时读取 | 达标 |
| §20 URL 稳定 | 不轻易改路径 | 达标 |
| **§198 AI 批量生成内容** | 页面自称「由 AI 生成」容易被当成无人看管的批量产出 | 说明改成「AI 起草 + 作者逐条审校后发布」，明确不是 unattended bulk-generated content |

### 两个托管层面的硬限制（GitHub Pages 项目站点的固有约束）

1. **robots.txt 不会被采纳。** 爬虫只读主机根 `https://neurotracee.github.io/robots.txt`，
   而它是 404。`/auto-swipe/robots.txt` 只能当意图说明，里面的 `Sitemap:` 也没人读。
   → 所以 sitemap 必须在必应站长后台「站点地图」里手动提交一次：
   `https://neurotracee.github.io/auto-swipe/sitemap.xml`
2. **IndexNow 的 key 文件不在主机根。** 走的是官方 Option 2（子目录 + `keyLocation`），
   `indexnow.py` 已经带上该字段；限制是「key 放哪个目录，就只为该目录下的 URL 担保」，
   正好覆盖 `/auto-swipe/` 全部页面。要在 github.io 根上担保别的路径，就得新建
   `neurotracee.github.io` 仓库把 key 放到根。

### 查「为什么不收录」的顺序

1. `site:neurotracee.github.io` —— 一条都没有 = 整站未收录，不是单页问题；
2. 站长后台「URL 检查」看它给的具体原因（robots / noindex / 重复 / 内容质量）；
3. 用 `curl -I` 确认返回 200 且没有意外的 `X-Robots-Tag`；
4. 新站 + 只有一个外部入链，收录慢是常态，靠 sitemap 提交 + IndexNow + 时间。

## 六、边界与暂不处理

- 站点托管在 `neurotracee.github.io`（境外），头条搜索站长平台要求 ICP 备案，这条线只能靠被动收录。
- 必应站长后台的站点归属验证（`BingSiteAuth.xml` 一类）**暂不处理**：需要微软账号，且 IndexNow 已能覆盖「内容更新后立刻来抓」这一诉求。
- 不做的事：不刷量、不堆关键词、不买外链、不为收录拆薄页；页面上的数字只写项目实测得到的。
