# 1.1.8.0 · 看得见的操作记录

**中文 | [English](#english)**

更新级别：强烈建议

发布时间：2026-12-03 13:55（北京时间）· 适用于 Android（minSdk 26）

## 这次改了什么

### 一、日志从“开机记录”变成“操作流水”

以前的历史日志只有一行启动信息：机型、系统版本、API、启动时间、版本号。出了问题只能知道“什么时候装的”，看不出“点了什么、发生了没有”。

现在每条日志都带齐七个字段：

```
2026-12-03 13:52:41.318 I/翻页    执行滑动 | 参数: 来源=自定义顺序 第2/3步 方向=左滑 轨迹=我录的 时长=380ms | 结果: 第 17 次，手势已派发 | 状态: 正常
```

时间、功能模块、操作类型、关键参数、执行结果、状态、异常与上下文，一行读完。

状态固定为六种：**正常 / 异常 / 取消 / 拒绝 / 超时 / 未完成**。排查时先扫状态，异常和拒绝一目了然。

### 二、覆盖到每一个功能入口

- **首页**：开始、暂停、显示/隐藏小球、打开官网与两个仓库、查看日志
- **权限**：无障碍与悬浮窗的每次申请、跳转、回读结果，状态从“未开启 → 已开启”的变化都会记一条
- **无障碍服务**：连接（附带屏幕尺寸与 DPI）、被系统中断、解绑、销毁
- **翻页循环**：进入循环时的完整参数快照、每一次滑动的来源/方向/轨迹/时长、被跳过的原因、手势被系统取消、限额触发的停止原因、停止时的总页数与运行时长
- **悬浮球**：服务启动、挂载成功或失败、点击、收起、销毁
- **设置**：方向、轨迹来源、自定义顺序（含每一步用哪个轨迹）、滑动速度、每页停留、限时限次、随机抖动、语言、息屏暂停——全部记录「旧值 → 新值」
- **录制**：打开白板、保存（识别方向 vs 当前所选、点数、时长）、方向不一致时的自动归类提示、撤销归类、删除、恢复、重录覆盖、取消
- **更新**：检查更新的发起与结果、拉取失败、下载开始与完成（含大小）、安装权限被拒、拉起安装器失败

### 三、仍然是本地日志

不上传、不联网、不申请存储权限；按天一个文件存在应用私有目录，保留 365 天，设置里可以按日期区间查看、复制、导出 TXT、删除。

## 同时包含 1.1.7.0 之后的全部改动

- 录制时自动识别真实滑向，按上/下/左/右归类；与当前所选不一致时提示 3 秒并可撤销
- 「滑动」页新增轨迹来源三选一（系统默认 / 我录的 / 自定义顺序），选择会被记住
- 自定义顺序：1/2/3/4 代表上/下/左/右，如 `134`＝上滑→左滑→右滑；每一步可单独指定手动轨迹或系统默认；某个方向没录过时“手动”不可选并给出提示
- 滑动速度支持固定与随机（最小/最大），滑杆按档位走，最高 15×

## 升级方式

设置 → 关于与开源信息 → 检查更新，或直接下载附件覆盖安装。数据与录制轨迹不会丢失。

---

<h2 id="english">English</h2>

# 1.1.8.0 · Every action, on the record

Update level: strongly recommended

Published 2026-12-03 13:55 (Beijing time) · Android (minSdk 26)

## What changed

### 1. Logs became an action trail, not a boot stamp

The old history had a single line per launch: model, Android version, API level, start time, app version. That told you *when* the app ran, never *what you did* or *whether it worked*.

Every entry now carries seven fields: timestamp, module, action, key parameters, result, status, and error/context:

```
2026-12-03 13:52:41.318 I/Swipe   Swipe executed | params: source=sequence step 2/3 dir=left path=mine 380ms | result: #17, gesture dispatched | status: OK
```

Status is one of six fixed values: **OK / Error / Cancelled / Denied / Timeout / Incomplete**, so triage starts by scanning that column.

### 2. Coverage down to every entry point

- **Home**: start, pause, show/hide the floating ball, open the site and both repositories, open logs
- **Permissions**: every request, jump to system settings and read-back for accessibility and overlay, including “off → on” transitions
- **Accessibility service**: connected (with screen size and DPI), interrupted, unbound, destroyed
- **Swipe loop**: full parameter snapshot when starting, per-swipe source/direction/path/duration, skipped beats and why, gestures cancelled by the system, the reason a limit stopped the run, total swipes and elapsed time on stop
- **Floating ball**: service start, attach success or failure, tap, hide, destroy
- **Settings**: direction, path source, custom sequence (including per-step path choice), swipe speed, dwell time, time/swipe limits, jitter, language, screen-off pause — all logged as old → new
- **Recording**: opening the board, saving (detected vs selected direction, point count, duration), the auto-classification notice, undoing it, delete, restore, re-record overwrite, cancel
- **Updates**: check start and result, fetch failures, download start and completion with size, install permission denied, installer launch failure

### 3. Still local-only

No uploads, no network, no storage permission. One file per day in the app's private directory, kept for 365 days, viewable/copyable/exportable/deletable by date range in Settings.

## Also included since 1.1.7.0

- Recording detects the real swipe direction and files it accordingly; a 3-second notice with Undo appears when it differs from your selection
- The Swipe tab gained a three-way path source (built-in / mine / custom sequence) that is remembered
- Custom sequence: 1/2/3/4 mean up/down/left/right, e.g. `134` = up → left → right; each step can use your recorded path or the built-in one; “Mine” is blocked with a hint when that direction was never recorded
- Swipe speed supports fixed and random (min/max) with a stepped slider, up to 15×

## How to update

Settings → About & open source → Check for updates, or install the attached APK over the current one. Data and recorded paths are preserved.

