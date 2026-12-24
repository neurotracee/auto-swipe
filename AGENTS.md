# AGENTS.md — 本项目分工作业准则

> 给在本仓库工作的 AI 助手看。每次开工先读这一页，尤其「四、绝对禁止」和「六、发版自检」。
> 项目：自动滑屏器 AutoSwipe（`com.neurotracee.autoswipe`）。

## 〇、分工（2026-12-24 起：官网 Agent 已并入本项目 Agent）

| 角色 | 负责范围 |
| --- | --- |
| **本项目 Agent（APP + 官网）** | APP 代码开发与修 bug、README、Release 发布、**版本号（唯一权威来源）**；以及官网设计、页面内容、`softwareVersion`、gh-pages 托管部署 |
| SEO Agent（豆包） | 域名与跳转、主机根站点 `robots.txt`/`sitemap.xml`/`home-sitemap.xml`/`index.html`、必应提交与抓取诊断 |

两方彼此看不到对方的对话，用户是唯一信息交汇点。因此**结论必须写进文件**（本文件、CHANGELOG、Release 正文），不能只停在会话里；每次发版按第五节输出交接说明。

> 2026-12-24 变更：用户明确「以后官网 Agent 的活合并给你了」。原文的「官网 Agent（腾讯 WorkBuddy）」职责现由本项目 Agent 承担；改 AutoSwipe 的 `gh-pages` 须遵守 `docs/站点部署清单.md`（保留根目录验证文件、部署前后跑 `tools/check_site.py`、禁止 force push）。`pdf-privacy-masker` 的 `site/` 与主机根站点仍不在本仓库职责内。

## 〇之二、主机根站点（`neurotracee.github.io`）的文件归属

主机根是独立仓库 `neurotracee/neurotracee.github.io`，不属于本仓库，但两个项目站（`/auto-swipe/`、`/pdf-privacy-masker/`）都挂在它下面，所以它同时影响三方。

| 文件 | 作用 | 维护方 |
| --- | --- | --- |
| `robots.txt` | 主机根爬虫规则，**唯一会被爬虫读取的那份** | SEO Agent |
| `sitemap.xml` | sitemap index，汇总两个项目站的地图 | SEO Agent |
| `home-sitemap.xml` | 根首页单独成图，由上面的 index 汇总 | SEO Agent |
| `index.html` | 根站点枢纽页，列出两个项目 | SEO Agent |

规则：

1. 上述四个文件归 SEO Agent 维护，其他两方**只允许核对在线状态，不允许改内容**。
2. 主机根是独立仓库、独立发布源（`main` 根目录）。任何部署都不要把它混进本仓库的构建流程。
3. 项目站 `/auto-swipe/robots.txt` 仍然存在，但爬虫只读主机根那份，它里面的 `Sitemap:` 声明无效；真正的规则以主机根 `robots.txt` 为准。
4. 根站点上线时间 2026-12-02，含枢纽页与地图索引；若发现主机根 `/` 变回 404，属部署回退，需报给 SEO Agent。

## 一、版本号（唯一权威来源，责任也最大）

1. 版本号只有一个来源：`app/build.gradle.kts` 里的 `val appVersionName`（`versionCode` 由它算出）。
   README、Release tag、官网页面、APP 内「检查更新」，全部从它派生，不得各写各的。
2. 四段式（如 `1.4.1.1032`）：小修小改只递增最后一段，功能级改动才动第三段，不得跳级，不得为了好看改前两段。
3. 改版本号时必须同时完成以下同步（四端）：
   a) README 里的版本描述
   b) GitHub Release 的 tag 与标题
   c) Gitee Release
   d) CNB Release
   e) AtomGit Release
   少一处就是没做完。
4. 官网页面上显示的 `softwareVersion` 与下载链接由本项目 Agent（2026-12-24 起含官网职责）在发版后同步：`git fetch github gh-pages` → 在工作树里跑 `python tools\patch_site.py <站点目录> --version <版本号>` → 本地/线上 `tools/check_site.py` → 提交并 `git push github HEAD:gh-pages`。页面上的运行时同步脚本只兜底，静态值仍要跟着发版更新。

## 二、发版

5. 每次改动必须四端同步发布：GitHub + Gitee + CNB + AtomGit，缺一不可；除非用户明确说这次不用同步。
6. 必须同步更新本地部署副本（`D:\android-build\AutoSwipe\`：APK、release md、llms.txt）。
7. Release 资产文件名格式保持稳定：`AutoSwipe-<版本号>.apk`。外部（README、官网）可能引用了文件名，改名会断链；必须改名时先确认所有引用点同步。
8. Release 说明要写清这次改了什么，不要只写「更新」。正文**第一行必须是** `更新级别：建议` 或 `更新级别：强烈建议`，否则 APP 内更新弹窗解析失效。

## 三、README

9. 所有下载链接一律指向 `releases/latest`，**禁止写死具体版本号**。
10. 不要为了「顺手更新版本号」改动 README 的其他内容。
11. 修改 README 只做增量，没有要求时不重写全文、不删段落。
11.1 README 置顶的仓库链接后保留「（创建于 YYYY年M月D日）」日期（北京时间）：GitHub/Gitee 为 2026年11月18日，CNB/AtomGit 为 2026年12月21日；新增仓库时按当日日期补写，严格用「YYYY年M月D日」，不改无关历史日期。
11.2 README 图片统一写 CNB raw 绝对地址 `https://cnb.cool/neurotracee/auto-swipe/-/git/raw/main/docs/img/...`，不写相对 `docs/img/...`（AtomGit/GitCode 不会重写相对路径，会裂图）。

## 四、绝对禁止（会直接影响线上生产页面）

12. 禁止触碰以下位置（2026-12-24 起合并官网职责后，**本仓库的 `gh-pages` 已解禁**，可按「站点部署清单」维护；下列仍禁止）：
    - `pdf-privacy-masker` 仓库的 `site/` 目录（Pages 发布源，推 main 即触发线上部署，仍归对方）
    - 主机根站点 `neurotracee/neurotracee.github.io` 的 `robots.txt`、`sitemap.xml`、`home-sitemap.xml`、`index.html`（归 SEO Agent）
    - 任何站点根目录的 `BingSiteAuth.xml`（必应所有权验证文件）与 `CNAME`：**只可原样保留/补回，禁止修改或删除**
    - 主机根 `sitemap.xml`、`robots.txt`
    这些是网页与 SEO 资产，其中主机根与 pdf-privacy-masker 仍不归本项目管；确实需要改，先告知用户并等确认。
    唯一例外见下方「[已决] 自动补文件工作流」，且只在文件完全缺失时补白名单四项。
13. 禁止伪造下载量、评分数、安装量等任何数据。
14. 禁止 `git push --force` / `--force-with-lease`。
15. 禁止在落后于远端的基线上开工：动手前先从 GitHub、Gitee、CNB、AtomGit 四端 `git fetch`，确认本地没有落后。

### [已决] 自动补文件工作流保留，受六条约束

`.github/workflows/ensure-gh-pages-verify-files.yml`（显示名 `auto-heal-gh-pages-assets`）**保留，不要删**——它兜住的是部署方整分支重建时丢文件的风险，关掉等于拆掉唯一的安全网。但只能按下面六条改：

1. **白名单硬编码**，只允许补：`BingSiteAuth.xml`、`robots.txt`、`CNAME`、`404.html`。
2. 补写内容**必须从仓库内固定源读取**（main 分支 `deploy-keep/` 目录），**禁止**把验证码、robots 规则硬编码进 yml。
3. **只在文件完全缺失时写入**；文件存在但内容异常，只报告、不覆盖。
4. `sitemap.xml` 特殊对待：它由 SEO 侧维护 `lastmod` 与 URL 列表，本工作流**只报告缺失、绝不自动补**。
5. 加 `if: github.actor != 'github-actions[bot]'`，防止自动提交再触发自己形成循环。
6. 提交信息统一前缀 `[auto-heal] restore <文件名>`，便于人工区分。

> 这条工作流的边界就是「补缺失的静态验证文件」。它**不是**发布工具：页面内容、版本号、更新日志一律不在这里改（旧版的 `sync-version` 作业已按此原则移除）。

## 四之二、关于「顺手」这个动作（优先级高于版本号一致性）

真正的风险不在改某个 `softwareVersion` 字段，而在**「顺手」这个动作本身**：看到页面上版本号旧了、文字不对，就顺手改掉。`pdf-privacy-masker` 的 `site/` 目录是 Pages 发布源，**推 main 即上线**，改一个字符就影响生产页面；gh-pages 同理。

因此：主机根站点与 `pdf-privacy-masker` 页面上的版本号、文案、链接不对，**只做两件事** —— ① 在交接说明里点名；② 需要留痕就写进本文件。**不要动手改，哪怕只是改一个数字。** AutoSwipe 官网现由本项目负责，发版后按第一节第 4 条主动同步，但非发版不要「顺手」改线上页面。

> 记录（2026-12-01）：发 1.1.4.0 时曾顺手跑过一次站点版本归一化（改 gh-pages 的 `softwareVersion` 与 `llms.txt`）。当日用户判定「上报是对的，做法停止」；2026-12-24 起官网职责并入本项目，发版后同步 AutoSwipe 官网改为正式流程。
>
> 记录（2026-12-02）：用户明确 sitemap 与 IndexNow **暂不更新、不推送**，等 12 月 3 日统一处理；页面内容变更随常规抓取自然生效，无需额外动作。

## 五、交接说明（每次完成后必做，不能省）

16. 完成版本变更或发版后，必须输出这句固定说明供用户转达：

    > 版本 X.Y.Z.W 已发布到 GitHub / Gitee / CNB / AtomGit，本地副本已更新。
    > AutoSwipe 官网的 softwareVersion 与下载链接已同步（gh-pages 已推送并过 check_site）。
    > 请 SEO Agent 视需要更新 sitemap 与推送 IndexNow。

    （2026-12-24 起官网由本项目自己同步；若官网同步失败，必须在交接说明里写明未同步原因，不得报成已完成。）

17. 只完成四端中的某一个时，必须在交接说明里写明**哪个平台没发、原因是什么**，不得报成「已完成」。

## 六、每次发版前的自检清单（不跑不发布）

- [ ] 版本号四段式递增正确，只动了该动的那一段
- [ ] APP 内版本常量与 Release tag 一致
- [ ] GitHub、Gitee、CNB 与 AtomGit 都有对应 Release，内容一致
- [ ] 本地部署副本已更新
- [ ] README 下载链接仍指向 `latest`
- [ ] Release 资产文件名与之前格式一致
- [ ] 官网 `softwareVersion`/下载链接已同步，gh-pages 已推送且线上 `check_site.py` 通过
- [ ] `BingSiteAuth.xml`、IndexNow key、`sitemap.xml`、`robots.txt` 等根目录资产完好（未被覆盖或删除）
- [ ] 未触碰主机根站点与 `pdf-privacy-masker` 的 `site/`
- [ ] 已输出交接说明

## 七、常用命令（本机）

```powershell
# 构建（发布页用 github 渠道）
$env:JAVA_HOME="C:\Users\YB\.workbuddy\toolchains\android\jdk-17"
$env:ANDROID_HOME="C:\Users\YB\.workbuddy\toolchains\android\sdk"
& "C:\Users\YB\.workbuddy\toolchains\android\gradle\bin\gradle.bat" assembleGithubRelease --console=plain

# 发版自检（版本、包名、体积）
python tools\check_release.py --flavor github <版本号>
```

- 发布页只有 `github` 一个渠道。`app/build.gradle.kts` 里的 `fdroid` 口味（`SELF_UPDATE=false` +
  `app/src/fdroid/AndroidManifest.xml` 移除 `REQUEST_INSTALL_PACKAGES`）**保留但不启用、不出产物**，
  F-Droid 渠道 2026-12-10 已决定不做；对外文档里不要再提它。
- 官方版装前会比对签名，不一致时用人话解释「换个签名的包得先卸载」。

- 构建前先 `gradle.bat --stop` 并删 `app\build`，脏编译会出现「清单写新版、dex 还是旧版」。
- 推送：`github` = GitHub，`origin` = Gitee；CNB 与 AtomGit 的推送地址及令牌见仓库外本地备忘 `C:\Users\YB\Doubao\projects\发布平台凭据与接口.md`（不要把令牌写进仓库）；推送加 `-c http.schannelCheckRevoke=false`。
