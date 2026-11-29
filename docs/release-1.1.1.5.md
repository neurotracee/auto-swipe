更新级别：建议

> **一句话**：中文名从「自动翻页」改成「自动滑屏器」，英文名 AutoSwipe、包名与功能都不动。

## 1. 改名范围

- **桌面与系统**：图标下面的名字、系统设置 → 无障碍 → 已安装的服务里显示的服务名，都变成「自动滑屏器」。
- **应用内**：首页小标、关于页的应用名、悬浮球相关的几处提示语，统一成「自动滑屏器」。
- **文档**：README 标题、安装路径说明、NOTICE、附加条款、使用说明同步改名。

## 2. 刻意没动的东西

- 包名 `com.neurotracee.autoswipe`、仓库名 `auto-swipe`、英文名 `AutoSwipe`、图标、权限与所有功能，一个都没改。
- 所以这次是**直接覆盖安装**，不用卸载；桌面图标位置、数据、日志都保留。
- 法律文件里写作「自动滑屏器（曾用名『自动翻页』）」，是为了让旧版本的授权表述也有落点，不是笔误。

## 3. 为什么改这个名字

- 搜「自动翻页」，头部结果基本是浏览器网页的翻页脚本（滚到底自动加载下一页），和「在安卓 App 里模拟手指上滑」根本不是一个需求。
- 名字取「自动滑屏器」，核心词仍是用户会搜的「自动滑屏」，加「器」字更像一个工具；名字对上说法，才可能被搜到，也才不会被装完发现不对的人给差评。

## English · Release Notes

Update level: recommended

> **In one line**: the Chinese display name changes from 自动翻页 to 自动滑屏器; the English name `AutoSwipe`, the package id and every feature stay exactly as they were.

- **Where the name appears**: the launcher label, the accessibility service listed in system settings, the home screen caption, the About page and the few floating-ball prompts.
- **What did not change**: package id `com.neurotracee.autoswipe`, repository name `auto-swipe`, English name `AutoSwipe`, the icon, the permissions and all behaviour. This is a plain over-the-top update — no uninstall, no data loss.
- **Why**: searching "自动翻页" mostly returns browser page-turning scripts, which solve a different problem from simulating a swipe inside an Android app. "自动滑屏器" is what Android users actually say.

---

**标签**（tags）：`android`、`jetpack-compose`、`accessibility-service`、`auto-scroll`、`screen-scroll`、`offline` · 最低 Android 8.0（minSdk 26）· 版本 `1.1.1.5`

**下载与仓库 · Downloads & repos**

- GitHub 仓库：https://github.com/neurotracee/auto-swipe
- GitHub 本次 Release：https://github.com/neurotracee/auto-swipe/releases/tag/v1.1.1.5
- Gitee 镜像仓库：https://gitee.com/bio234/auto-swipe
- Gitee 本次 Release（国内下载更快）：https://gitee.com/bio234/auto-swipe/releases/tag/v1.1.1.5

> Gitee 用户：主仓库在 GitHub，Issue 与 PR 请优先提到 GitHub；GitHub 访问不畅时再用 Gitee 镜像。
> GitHub users: the mirror lives on Gitee for mainland China; file issues on GitHub first.
