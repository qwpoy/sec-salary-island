# 秒薪岛 · SecSalaryIsland

一个安卓端的「秒薪」灵动岛。挂在屏幕顶部，把你的工资按秒滚出来——看着数字往上跳，比看余额治愈。

适配机型：**Redmi K80 至尊版**（6.83" 1.5K 2772×1280 / 144Hz / HyperOS 2）为默认调优目标，其他安卓 8.0+ 机型同样可用。

## 它长什么样

- **收起态**：一颗黑色胶囊，`¥12.34  +0.0192`，绿色呼吸点在跳，全屏只有它一个存在感
- **展开态**：点一下铺开成卡片，显示今日已赚、进度条、每秒/每分/每时、距离下班倒计时、今日目标
- 8 秒无操作自动收回；拖动胶囊可以上下挪位置；全程不挡状态栏、不抢焦点

## 功能

| 能力 | 说明 |
| --- | --- |
| 三种计薪基准 | 月薪 / 年薪 / 时薪 互相折算 |
| 秒薪算法 | 月薪 ÷ 计薪天数 ÷ 日工时 ÷ 3600 |
| 上下班时间 | 自定义，支持扣除午休（午休不计薪） |
| 悬浮窗 | `TYPE_APPLICATION_OVERLAY`，`FLAG_NOT_FOCUSABLE` 不抢触摸焦点 |
| 前台服务 | 常驻通知，锁屏、切后台都还在跳 |
| 开机自启 | 重启后自动恢复（HyperOS 需手动放开自启动） |
| 外观调节 | 0.8×–1.4× 缩放、顶部位置 0–160dp、省电模式（0.5s 刷新） |
| 隐私 | 全部数据存本机 SharedPreferences，无网络权限 |

## 安装

1. 下载 `app-debug.apk`（或自行编译），安装时允许「安装未知来源应用」
2. 打开秒薪岛，点开关 → 授权悬浮窗
3. 允许通知（前台服务需要常驻通知）
4. 建议开启「电池不受限制」

### 红米 / 小米 必做四步

HyperOS 会清理后台，不做这几步岛会在息屏后消失：

1. 设置 → 应用设置 → 应用管理 → 秒薪岛 → **自启动：允许**
2. 同一页 → **省电策略：无限制**
3. 最近任务列表里长按本应用 → **加锁**
4. 如果岛被中置挖孔挡住 → 用「顶部位置」滑杆往下挪 8–12dp

## 自己编译

需要 JDK 17 + Android SDK 35。

```bash
git clone https://github.com/qwpoy/sec-salary-island.git
cd sec-salary-island
gradle assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

用 Android Studio 直接打开根目录也行，它会自己同步 Gradle 与 SDK 35。

也可以直接推送到 GitHub，`.github/workflows/build.yml` 会自动打包并在 Actions 里给出 APK。

## 代码结构

```
app/src/main/java/com/miaoxin/island/
├── MainActivity.kt              设置页（Compose）
├── data/
│   ├── SalaryConfig.kt          薪资模型 + 秒薪/进度/倒计时算法
│   ├── AppPrefs.kt              SharedPreferences 读写
│   ├── Fmt.kt                   金额与时间格式化
│   └── TimeUtil.kt              当前时刻秒数
├── service/
│   ├── IslandService.kt         前台服务 + 悬浮窗 + 50ms 刷新节拍
│   ├── OverlayRootView.kt       给 Compose 造一个 LifecycleOwner
│   └── BootReceiver.kt          开机自启
└── ui/
    ├── IslandCard.kt            岛的两种形态（UI 本体）
    ├── IslandHost.kt            点击展开 / 拖动 / 自动收起
    ├── IslandState.kt           跨界面共享的实时状态
    └── Theme.kt                 深色配色
```

## 设计取舍

- **刷新节拍 50ms**：2K 144Hz 屏上金额看起来是连续滚动而不是跳变；觉得费电就开省电模式降到 500ms。
- **不用 Compose `Modifier.scale` 做缩放**：悬浮窗是 `WRAP_CONTENT`，缩放会把内容裁掉，所以改的是 `LocalDensity`，布局尺寸跟着一起变。
- **拖动直接改 WindowManager 的 y**：比套一层手势动画顺手，松手才落盘 dp。
- **通知不按秒刷新**：每 30 秒同步一次，避免通知栏抖动。

## License

MIT
