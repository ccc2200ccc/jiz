# 一记 · GitHub 打包 Android APK

把现有单文件记账 App 用 Capacitor 8 套成 Android 工程，推送到 GitHub 后由 Actions 自动出 APK，
并带一个**应用内更新弹窗**（查 GitHub Releases，发现新版本就提示下载）。

## 目录

```
www/index.html                 完整 App（已注入更新弹窗）
yiji_update_snippet.html        更新弹窗源码片段（便于单独修改）
capacitor.config.json           appId / appName / webDir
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
