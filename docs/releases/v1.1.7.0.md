**中文** | [English](#english)

发布时间：2026-12-02 23 时（北京时间）

# 自动滑屏器 1.1.7.0

> 先说一句抱歉：从 12 月 2 日到 3 日凌晨，这一版反复打了三次包，中间还短暂出现过一次 1.1.7.1。如果你这两天已经装过，可能还得再更新一次 APK，给你添麻烦了。原因是这类交互改动牵一发动全身，凭现在的技术条件和模型能力，很难一次做到位，也有我们自己没考虑周全的地方。往后会先在内部把改动攒齐、确认无误，再一次性发版，不再让你跟着来回升级。

按你选的方向、按你录的划法，替你滑一屏。全程离线，不读屏幕、不点按钮、不需要 root。

## 界面

<p align="center">
  <img src="https://raw.githubusercontent.com/neurotracee/auto-swipe/main/docs/img/shots-1.1.6.0/tabs-zh.png" width="70%" alt="底部四个菜单：首页 / 滑动 / 轨迹 / 设置">
</p>

## 录制改成一块整屏大白板

- 点「开始录制」不再在页面里的小框中划，而是单独弹出一块接近整屏的白板：顶部「取消 / 录制一条轨迹 / 已录 N / 5」，底部一行说明。
- 在白板上按你平时刷视频的幅度和速度划一下，松手即存。白板只录不滑，不会真的翻你的屏幕。
- 存的是白板上的相对位置；白板的宽高比会一起记下来，预览和回放都按同一个比例等比放大。你画多大弯就还是多大弯，不会被拉直，也不会被拧成大弧。
- 录完立刻提示「已存第 N 条，接着录下一条」；点「保存」提示「已保存 N 条轨迹，关掉应用也不会丢」，并回到第一步，底部直接露出「继续录制（已有 N 条）」。
- 「重录」不先删旧的：白板里录完才顶替原位置，中途点取消，原来那条原样保留。
- 每录一条、撤销、恢复都立刻落盘，退出应用再进来不用重录。

## 顺手修掉的三处

- 点「重录」不会再卡在「录制中」而没有窗口——原来只改了状态、没打开白板。
- 「随机抖动」「用录制的轨迹」两个开关从右边缘挪成靠左的胶囊，避开悬浮球默认停靠的位置，不再出现「点了没反应」。
- 「重录」按钮移到左侧，同样避开悬浮球。

## 预览不再被压成一小段

- 轨迹预览原来铺在一块横向画布上，等比缩放时竖向轨迹被压成很短一段、还偏在上半区，跟录制时看到的完全不像。
- 现在预览按白板的宽高比画成「一整屏」：高度撑满，宽度按比例收，轨迹的长短和位置跟你划的一模一样。

## 提示只出现一次

- 风险告知：只在第一次打开时出现一次，此后升级、重启都不再弹。
- 「这次能自己定滑法了」的新功能说明：同样只出现一次，不再每升级一个版本就弹。
- 以后需要再看，去「设置」里手动打开即可。

## 变更

- 版本号 1.1.6.0 → 1.1.7.0（功能级改动，按四段式只动第三段）。
- 同一个版本号重复发包时，安装包版本名仍是 1.1.7.0，内部构建号递增，覆盖安装不会被判成降级。
- 新增偏好项 `pathAspect`：录制白板的宽高比，回放按它等比放大。
- 轨迹数据的归一化方式不变，旧轨迹仍可读。

## 说明

- 全程离线：不联网、不上传、不收集数据、不申请存储权限、不读取屏幕内容；录制的轨迹只存在本机，卸载即删除。
- 只通过系统无障碍服务派发滑动手势，不点赞、不关注、不评论、不碰账号。
- **风险自负**：部分平台会把固定节奏的连续滑动判定为自动化行为，可能限流、清收益甚至封号。是否使用、用在哪些 App 由你判断并承担全部后果。
- 覆盖安装即可，无需卸载；升级后录制历史与各项设置保留。

## English

Published: Dec 2, 2026, 23:00 CST

> A quick apology: between Dec 2 and the early hours of Dec 3 we rebuilt this release three times, and a 1.1.7.1 briefly existed in between. If you installed it in the last day, you may need to update the APK once more — sorry for the trouble. The reason is honest: changes like this touch the whole flow, and with current tooling and model capabilities we can't always get it right in one pass — and we didn't think everything through either. From now on we'll collect changes internally, confirm them, and ship once.

Swipe a screen for you — in the direction you pick, along the path you record. Fully offline: no screen reading, no tapping, no root.

## Screens

<p align="center">
  <img src="https://raw.githubusercontent.com/neurotracee/auto-swipe/main/docs/img/shots-1.1.6.0/tabs-en.png" width="70%" alt="Four tabs: Home / Swipe / Path / Settings">
</p>

## Recording is now a full-screen board

- "Start" no longer means drawing inside a small box on the page — it opens a near-full-screen board with "Cancel / Record a path / N of 5" on top and one line of guidance below.
- Draw the swipe at the amplitude and speed you normally scroll; release to save. The board only records — it never swipes your screen.
- Only relative positions are kept, together with the board's aspect ratio, and both preview and playback scale by that same ratio. A curve stays the curve you drew — not straightened, not stretched.
- After each save you get "Saved path N — keep going"; tapping "Save" shows "Saved N paths — they stay after you close the app" and returns to step one, where "Continue recording (N saved)" is right there.
- "Re-record" no longer deletes first: the new stroke replaces the old slot only after you finish; cancelling mid-way keeps the original.
- Every record, undo and redo is written to disk immediately, so restarting the app doesn't lose anything.

## Three bugs fixed along the way

- "Re-record" no longer sits on "Recording…" with no window — it used to flip the state without opening the board.
- "Random jitter" and "Use recorded" moved from the right edge to left-aligned pills, out from under the floating ball, so they no longer look unresponsive.
- "Re-record" moved to the left as well, for the same reason.

## Preview no longer squeezed into a stub

- The path preview used to sit on a wide canvas; with equal scaling a vertical swipe got squeezed into a short stub near the top, nothing like what you drew.
- It now draws at the board's aspect ratio as one whole screen: full height, width scaled to match, so the length and position match your stroke exactly.

## Notices appear once

- Risk notice: shown once, on first launch only — never again on updates or restarts.
- The "Now you set the rules" intro: also once, no longer on every version bump.
- Need to read them again? Open them manually in Settings.

## Changes

- Version 1.1.6.0 → 1.1.7.0 (feature-level change, only the third segment moved).
- Re-releasing the same version keeps the displayed name at 1.1.7.0 while the internal build number goes up, so a normal overwrite install is never rejected as a downgrade.
- New preference `pathAspect`: the recording board's aspect ratio, used for proportional playback.
- Path data normalisation is unchanged; existing paths stay readable.

## Notes

- Fully offline: no network, no uploads, no data collection, no storage permission, no screen reading. Recorded paths live only on your device and are deleted on uninstall.
- Swipes are dispatched only through the system accessibility service — no likes, follows, comments, and no account access.
- **Use at your own risk**: some platforms treat steady, regular swiping as automation and may throttle, void rewards or even ban accounts. Whether and where you use it is your call, and your responsibility.
- Overwrite install is enough — no uninstall needed; recorded history and settings are preserved.
