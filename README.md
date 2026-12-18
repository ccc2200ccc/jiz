# 一记 · GitHub 打包 Android APK

把现有单文件记账 App 用 Capacitor 8 套成 Android 工程，推送到 GitHub 后由 Actions 自动出 APK。
**最后一次装 APK 之后，日常更新不再需要 GitHub**：在「灵境工具台」发布台「③ 发布记账 App」
拖进 INDEX.HTML、写版本号发布，手机切回前台自动弹窗，点「立即更新」即换到新版。

## 发布通道（与生图发布台共用一个密钥）

**APK 是本地壳：不配 `server.url`**，WebView 加载包内 `www/index.html`，离线可用、打开即正常界面。
早期版本曾把 `server.url` 指向通道根地址，实测该地址返回的不是 HTML（真机显示为模型列表 JSON），
已撤回；不要把任何页面地址写进 `server.url`。

```
发布台「③ 发布记账 App」拖 INDEX.HTML + 写版本号 + 更新说明
  → POST /api/app/publish  {token, version, notes, html}
      token 与①连接、控制台完全共用（CREDITS_ADMIN / APP_PUBLISH_TOKEN）
      发布时用 stampVer 写入 <meta name="app-version">，并注入归属标记 yiji-channel-app
  → 手机 App 启动 / 切回前台  GET /api/app/version（公开，不需要密钥）
      通道 build > 本机 build → GET /api/app/latest 确认归属标记 → 弹「发现新版本」
  → 点「立即更新」：新版 HTML 暂存 localStorage → location.reload()
      <head> 最前置引导脚本在 DOMContentLoaded 后 document.open/write/close 换页
      不换 origin：账单 localStorage、Capacitor 原生振动桥全保留
```

换页实现两个已验证的硬约束：主数据脚本顶层声明统一为 `var`（`document.write` 到同一 Realm
不会抛 `Identifier ... has already been declared`）；引导脚本等文档加载完再 `open`，旧 DOM 不残留重复节点。

- 弹窗纯白 16px 卡、蓝色主按钮，带「稍后（24h）」「不再提示」，每次点击单段震动 `[[30]]`。
- 通道若被生图 APP 占着（无 `yiji-channel-app` 标记），静默跳过，绝不误弹或换错 App。
- 「仅更新工具台」按钮只改工具台内嵌板块，不调用 `/api/app/publish`，手机不会弹窗。
- 面板另带本机 5 份历史、回滚（走 `/api/app/rollback`）、下载当前版、全屏打开。

**注意**：通道只有一份「线上当前版」，发布记账 App 会替换该通道里原来下发的生图 APP。
装好这一版 APK 后，日常改 App 只需拖 INDEX.HTML 发布，不用再打包；
通道不可用（断网 / Worker 挂）时本地壳照常使用，只是收不到更新弹窗。

## 目录

```
www/index.html                 完整 App（通道版更新弹窗 + 最前置的换页引导脚本）
yiji_update_snippet.html        更新弹窗源码片段（便于单独修改）
capacitor.config.json           appId / appName / webDir / server.url（发布通道）
package.json / package-lock.json
android/                       已生成的 Android 工程（含 gradle wrapper，直接提交）
.github/workflows/build-apk.yml 打包 + 发 Release
```

## ⚠️ Actions 页显示「No workflows found / There are no workflow runs yet」

这不是打包失败，而是 **GitHub 根本没读到 workflow 文件，构建一次都没开始**。
按下面四条依次核对，99% 卡在第一条：

1. **文件必须在仓库根目录的 `.github/workflows/` 下，不能多套一层文件夹。**
   zip 解压后如果得到 `一记-GitHub打包APK工程/.github/...`，要**把里面那一层的内容**推上去，
   而不是把这个文件夹整个放进仓库。正确结果：仓库 Code 页第一层就能看到 `.github`、`www`、`android`。
2. **`.github` 是隐藏文件夹**，用 GitHub 网页「Add file → Upload files」上传时经常漏选。
   最稳的是用命令行 `git add .`（它连隐藏目录一起加），推完在仓库 Code 页确认
   `.github/workflows/build-apk.yml` 存在。
3. **文件要在默认分支上**（通常是 `main`）。传到别的分支，Actions 左侧不会列出 workflow。
   本工作流已改成「任何分支 push 都触发」，不挑分支名。
4. **仓库要允许 Actions**：Settings → Actions → General → 「Allow all actions and reusable workflows」；
   同一页的 Workflow permissions 选 **Read and write permissions**（发 Release 需要写权限）。

确认后在仓库做一次新提交（哪怕改一下 README），或到 Actions 页点 **Run workflow** 手动触发；
左侧出现「打包 Android APK」且中间出现运行记录，才算真正开始跑。

## 三步出 APK

1. GitHub 新建**公开仓库**（公开仓库 Actions 免费额度最宽松），把本目录全部推上去：
   ```bash
   git init && git add . && git commit -m "init 一记"
   git branch -M main
   git remote add origin https://github.com/<你的用户名>/<仓库名>.git
   git push -u origin main
   ```
2. 打开仓库 **Actions** 页，等「打包 Android APK」跑完（首次约 3–6 分钟）。
3. 在该次运行的 **Artifacts** 里下载 `一记-APK-v0.0.<run_number>`，解压得到 `一记-v0.0.x.apk`，
   手机上允许「安装未知来源」即可安装。也可以在 Actions 页点 **Run workflow** 手动触发。

## 空账本主数字
「本月尚未记账」时 ¥ 0.00 固定近黑 `#1D1D1F`（旧版 `.balance` 直接取 `--expense` 会飘红）；
有支出 `.has-expense` 仍为橙红 `#EA7F5B`，超预算 `#D96A43`、统计页配色均不变。
以 `html body #homePage .summary-card .balance:not(...)` 高特异性兜底，压住历史样式。

## 装 APK 后振动反馈消失 / 长按弹复制菜单 / 统计数额配色

- **振动**：Android System WebView 没有 `navigator.vibrate`，所以浏览器里正常、装 APK 后静默。
  已接入 `@capacitor/haptics@8.0.2`，`Haptic.tap()` 优先走原生
  `Capacitor.nativeCallback('Haptics','vibrate',{duration})`，浏览器 / PWA 仍降级回
  `navigator.vibrate`，两者只触发其一。`AndroidManifest.xml` 已加 `VIBRATE` 权限；
  `cap sync` 会自动注册插件（`capacitor.settings.gradle` / `capacitor.build.gradle` /
  `capacitor.plugins.json`），不要手改这几个生成文件。
  强度口径不变：选择 / 14 个键 `[[30]]`，切页 `[[40]]`，60ms 去重。
- **长按复制文字**：全站 `user-select:none` + `-webkit-touch-callout:none` +
  拦截 `contextmenu` / `selectstart`。输入框仍可正常输入、账单 500ms 长按「修改 / 删除」不受影响。
- **统计页数额**：大总额、日均、趋势合计、图表数值、分类金额统一为 `#EA7F5B`
  （与首页支出金额同色）；「N 笔」等说明文字仍为浅灰，其它页面配色未动。

## 装到手机后背景「乌漆麻黑」（系统开了深色模式）

现象：白卡、金额、导航都正常，只有卡片之间的页面底色变成纯黑，深色文字看不清。
原因不在网页 CSS（实测浅色/深色 `prefers-color-scheme` 下 `body` 都是 `rgb(244,244,244)`），
而在 Android 原生层：Capacitor 模板的 `AppTheme.NoActionBar` 继承
`Theme.AppCompat.DayNight.NoActionBar` 且 `android:background=@null`，系统深色模式下窗口背景变黑，
WebView 又被 Force Dark 反色，底色就透成黑的。

本工程已三处加固，不需要关手机的深色模式：

- `android/app/src/main/res/values/styles.xml`：主题改 `Theme.AppCompat.Light.NoActionBar`，
  加 `android:windowBackground` 与 `android:forceDarkAllowed=false`
- `android/app/src/main/res/values/colors.xml`：`yiji_window_bg = #F4F4F4`，窗口与网页同色
- `www/index.html`：加 `<meta name="color-scheme" content="light">` +
  `:root { color-scheme: light }` + 不依赖 `#liquidStage` canvas 的纯 CSS 底色兜底

`capacitor.config.json` 的 `android.backgroundColor: #F4F4F4` 保持不变。
改完重新 push 触发 CI，新 APK 在任何系统主题下都是浅灰底 + 纯白卡。

## 发正式版（同时触发应用内更新弹窗）

```bash
git tag v1.0.1 && git push --tags
```

Actions 会用 tag 号 `1.0.1` 作为版本，构建后自动创建 GitHub Release 并附上
`一记-v1.0.1.apk`。已安装的 App 启动时查 `/releases/latest`，发现版本更高就弹
「发现新版本 → 立即下载 / 稍后 / 不再提示」；点「立即下载」直接打开 Release 页或 APK 直链。

版本号不用手改：`build-apk.yml` 会自动把 `www/index.html` 里的
`__APP_VERSION__`（tag 去 v；普通 push 用 `0.0.<run_number>`）和
`__GITHUB_REPO__`（`github.repository`）替换掉，然后再 `cap sync`。

## 几个必须知道的坑

- **包名固定 `com.yiji.ledger`，别改**。账单全在 WebView 的 localStorage，改 appId 等于换存储区，
  用户升级后账本会「消失」。
- **浏览器 / PWA 的账单不会自动迁移到 APK**（不同 origin、不同存储区）。第一版上线前想清楚入口。
- 产物是 **debug 签名** APK，适合自用和小范围分发；上应用商店需要 release 签名（见下）。
- 更新弹窗走 GitHub 公开 API，匿名限流 60 次/小时/IP；已做 6 小时缓存 + 7 秒超时，
  请求失败静默跳过，不影响 App 使用。`draft` / `prerelease` 不会弹。
- iOS 的 PWA/混合壳不支持 `navigator.vibrate`，弹窗的震动反馈会静默降级，视觉反馈仍在。
- `android/app/src/main/assets/public/` 被 Capacitor 的 `.gitignore` 忽略，
  CI 里由 `cap sync` 重新生成，不要手动改那份副本。

## 可选：正式签名发布

在仓库 Settings → Secrets 加 `ANDROID_KEYSTORE_BASE64`（`base64 -w0 release.jks`）、
`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`，然后在 `android/app/build.gradle` 加签名配置，
把 workflow 里 `assembleDebug` 换成 `assembleRelease`，产物路径换成
`android/app/build/outputs/apk/release/app-release.apk`。keystore 千万别提交进仓库。

## 本地调试

```bash
npm ci
npx cap sync android
npx cap open android      # 需要 Android Studio + JDK 21 + SDK 36
```
浏览器直接看 Web 层：`python3 -m http.server -d www`（此时未注入版本号，更新检查会自动跳过）。

## 发布节奏（可选）

想照 NeriPlayer 那样每天出 Nightly，在 workflow 里加 `schedule: - cron: '0 14 * * *'`
（UTC 14:00 = 北京时间 22:00），并把该次产物发成一个 prerelease；正式版仍由 `v*` tag 触发。


## 发布失败排查（诊断版工具台）
发布台「记账 App」频道点「发布到手机（通道）」失败时，`yjOut` 会直接给出：
目标地址 / HTTP 状态 / 服务返回原文 / 对照探测（GET `/api/app/version` 通不通）/ 排查建议。

按状态分支：
- **无响应（Failed to fetch）**：地址不通、网关策略拦截、https 页面请求 http 地址。先确认①连接里的「发布台地址」是真正部署了 `worker_版本自愈版.js` 的 Worker 根地址，且浏览器能打开 `地址/api/app/version`。
- **403 + `policy_default_denied` / `No policy rule matched`**：网关（如 Netlify main-policy）没放行 `/api/app/*` 的 POST，不是密钥问题；需放行 GET 与 POST（POST 用 `Content-Type: text/plain`，不走预检）。
- **401**：密钥不对。核对①连接密钥与 tupian → Settings → CREDITS_ADMIN / APP_PUBLISH_TOKEN 一致；**云岚版连接设置是弹窗，填完必须点「应用」**，密钥才会同步进发布台 iframe。
- **404**：Worker 是旧版，没有 `/api/app/publish` 路由，部署新版 Worker。
- **5xx**：Worker 内部报错，看 Cloudflare 日志与 KV 绑定。
- **前端校验**：`请先拖入或选择 INDEX.HTML` / `请填版本号` / `所选文件不是完整 HTML` / `请拖入 .html 文件` —— 文件需是完整 HTML（含 `<html` 标签）且扩展名 `.html/.htm`。

通道暂时修不好时，点「仅更新工具台」可先让工具台内嵌板块用上新版（手机不会弹窗）。


## 发布了但手机没有更新弹窗（按顺序自查）
1. **在「我的」页下拉刷新一次**：这是最常用的检查方式。下拉超过阈值松手即**强制检查**——
   会清掉 6 小时静默缓存 / 24 小时「稍后」/「本版本不再提示」，有新 build 直接弹窗；
   无更新显示「已是最新版本」后自动收起。下拉跟手提示为「下拉检查更新 / 松开检查更新」。
2. **先确认手机里是哪版 APK**：看「版本与更新」卡是否**只剩一个版本号**。
   - 卡里还有「更新通道」输入框或「测试连接 / 检查更新 / 重置状态」按钮 → 是上一版，重发新版即可（不用重出 APK）。
   - 连这张卡都没有 → 手机装的还是查 GitHub Releases 的旧版 APK，通道发布对它完全无效；
     推 `一记-仓库根目录版.zip` 重出一次 APK 装上，这是最后一次装 APK。
3. **通道地址自动对齐**：发布台发布时会把①连接地址写进 HTML 的 `yiji-channel` meta，
   手机更新一次后自动对齐到同一个通道；不需要在 App 里手动填地址。
   控制台可用 `window.YijiUpdate.setChannel('https://...')` 覆盖（手动地址优先级最高），
   `window.YijiUpdate.status()` 看版本号 / 通道 / 本机 build / 上次检查 / 稍后与忽略状态。
4. **切回前台不查的问题已修**：旧版启动检查写 6 小时静默缓存，切前台也被挡住；现在只有启动检查吃 6h 缓存，
   切前台与下拉检查都直接查（切前台由 60s 节流防抖）。
5. 通道被生图 APP 占着时手机静默跳过（归属标记 `yiji-channel-app` 判定），发布记账 App 会替换通道里原来的生图 APP。

诊断面：控制台 `window.YijiUpdate.status()` 给出版本号 / 通道 / 本机 build / 上次检查 / 稍后与忽略状态，
`window.YijiUpdate.check('force')` 可强制检查。界面上不显示任何通道与检查按钮。
