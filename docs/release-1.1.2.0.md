更新级别：建议

> **一句话**：滑动节奏交给你自己定（随机区间或固定秒数），更新弹窗里翻到哪一版就下哪一版，中文名统一成「自动滑屏器」。

## 1. 滑动节奏由你定

- **首次启动先问一次**：装好后第一次打开，会先让你选节奏，两种任选。
  - **随机区间**：自己填最小 / 最大秒数，每次在区间里重新抽一个，节奏更像人。
  - **固定秒数**：每次间隔完全一样，适合要稳定速度的场景。
- **选完直接进首页**，不再拦第二次；默认是 2–30 秒随机，不改也能直接用。
- **随时能改**：设置 → 滑动节奏。正在自动滑的时候改，下一次就按新节奏走。
- **范围 1–3600 秒**（1 秒到 1 小时）。填错会当场说清哪里不对，不会悄悄改成你没输入的值。
- 首页徽章、底部说明、开始提示里的间隔都跟着你的设置变，不再写死「2–30 秒」。

## 2. 更新弹窗：翻到哪一版就下哪一版

- **下载跟着当前页走**：说明翻到哪一版，点「立即更新」下的就是哪一版，列表和下载共用同一个翻页状态。
- 弹窗底部会实时写清「现在停在 vX，点立即更新下的就是它」，不用猜。
- **翻到比已装版本更旧的一版**会直接说明：安卓不允许覆盖降级，应用内装不上；确实要用旧版，只能用「用浏览器下载」拿到安装包，先卸载当前版本再装（设置会一起清掉）。不再假装能装。

## 3. 中文名：自动翻页 → 自动滑屏器

- **桌面与系统**：图标下面的名字、系统设置 → 无障碍 → 已安装的服务里显示的服务名，都变成「自动滑屏器」。
- **应用内**：首页小标、关于页的应用名、悬浮球相关的几处提示语，统一成「自动滑屏器」。
- **文档**：README 标题、安装路径说明、NOTICE、附加条款、使用说明同步改名。
- **刻意没动**：包名 `com.neurotracee.autoswipe`、仓库名 `auto-swipe`、英文名 `AutoSwipe`、图标、权限。所以这次仍是**直接覆盖安装**，不用卸载，数据与日志都保留。
- 法律文件里写作「自动滑屏器（曾用名『自动翻页』）」，是为了让旧版本的授权表述也有落点，不是笔误。
- 改名原因：搜「自动翻页」，头部结果基本是浏览器网页的翻页脚本，和「在安卓 App 里模拟手指上滑」根本不是一个需求；「自动滑屏器」才是安卓用户自己的说法。

## English · Release Notes

Update level: recommended

> **In one line**: you now set the swipe pace yourself (random range or a fixed interval), the update dialog installs whatever version you browse to, and the Chinese display name is now 自动滑屏器.

- **Pace is yours**: on first launch the app asks once — a **random range** (your own min / max, drawn again each time) or a **fixed interval** (same gap every time). Default 2–30 s at random; change it any time under Settings → Swipe pace, 1–3600 s. Edits apply from the next swipe, and the home badge, footer and start toast all follow your setting.
- **Update dialog follows the page**: the release notes pager and the download button share one state, so "Update now" installs the version you are currently reading. The small print names that version. If you browse to a build older than the installed one, the dialog says plainly that Android refuses in-app downgrades and that the only route is browser download plus uninstall-then-install (settings are lost).
- **Rename**: the launcher label, the accessibility service name, in-app captions and all docs now say 自动滑屏器. Package id, repository name, English name `AutoSwipe`, icon and permissions are untouched — a plain over-the-top update, no uninstall, no data loss. The legal files keep 「自动滑屏器（曾用名『自动翻页』）」 so the older grants still have a referent.
- **Why**: searching "自动翻页" mostly returns browser page-turning scripts, a different problem from simulating a swipe inside an Android app. "自动滑屏器" is what Android users actually say.

---

**标签**（tags）：`android`、`jetpack-compose`、`accessibility-service`、`auto-scroll`、`screen-scroll`、`offline` · 最低 Android 8.0（minSdk 26）· 版本 `1.1.2.0`

**下载与仓库 · Downloads & repos**

- GitHub 仓库：https://github.com/neurotracee/auto-swipe
- GitHub 本次 Release：https://github.com/neurotracee/auto-swipe/releases/tag/v1.1.2.0
- Gitee 镜像仓库：https://gitee.com/bio234/auto-swipe
- Gitee 本次 Release（国内下载更快）：https://gitee.com/bio234/auto-swipe/releases/tag/v1.1.2.0

> Gitee 用户：主仓库在 GitHub，Issue 与 PR 请优先提到 GitHub；GitHub 访问不畅时再用 Gitee 镜像。
> GitHub users: the mirror lives on Gitee for mainland China; file issues on GitHub first.
