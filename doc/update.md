# 更新机制文档

## 更新源

使用 GitHub Releases API 作为唯一更新源。

- 仓库：`HTGTY/SteamCalendarApp`
- 接口：`https://api.github.com/repos/HTGTY/SteamCalendarApp/releases/latest`
- 公开仓库免认证，直接 GET 即可

---

## 更新流程

### 1. App 内检查更新

```
用户点击「检查更新」
  → 请求 GitHub Releases API
  → 解析最新版本号 (tag_name)
  → 与本地 BuildConfig.VERSION_NAME 比较
  → 有新版本则弹窗提示，展示更新说明
  → 用户确认后下载 APK 并安装
```

### 2. 返回数据结构

```json
{
  "tag_name": "v1.0.0",
  "name": "首个发行版",
  "body": "更新说明内容",
  "assets": [
    {
      "name": "SteamCalendar-v1.0-signed.apk",
      "browser_download_url": "https://github.com/HTGTY/SteamCalendarApp/releases/download/v1.0.0/SteamCalendar-v1.0-signed.apk",
      "size": 5242880
    }
  ]
}
```

### 3. 版本号比对规则

- GitHub Release 标签格式：`v1.0.0`
- App 内 `versionName`：`1.0.0`
- 比较时统一去掉 `v` 前缀，按语义化版本号逐段比较

---

## 发版流程（开发者操作）

### 前置准备

```bash
# 项目根目录
REPO="HTGTY/SteamCalendarApp"
```

### 步骤

```bash
# 1. 修改版本号 (app/build.gradle)
#    versionCode 递增
#    versionName "1.1.0"

# 2. 构建签名 APK
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk

# 3. 重命名为规范文件名
cp app/build/outputs/apk/release/app-release.apk \
   SteamCalendar-v1.1.0-signed.apk

# 4. 提交代码并打标签
git add -A
git commit -m "v1.1.0 更新说明"
git tag -a v1.1.0 -m "v1.1.0 更新说明"
git push origin main
git push origin v1.1.0

# 5. 创建 GitHub Release 并上传 APK
#    方式一：GitHub 网页操作
#    方式二：curl 命令（见下方脚本）
```

### curl 创建 Release 脚本

```bash
TOKEN="your_github_token"
REPO="HTGTY/SteamCalendarApp"
TAG="v1.1.0"
APK_FILE="SteamCalendar-v1.1.0-signed.apk"

# 创建 Release
CREATE_RESP=$(curl -s -X POST \
  -H "Authorization: token $TOKEN" \
  -H "Content-Type: application/json" \
  -d "{\"tag_name\":\"$TAG\",\"name\":\"$TAG\",\"body\":\"更新说明\"}" \
  "https://api.github.com/repos/$REPO/releases")

# 提取 upload_url 中的 release id
RELEASE_ID=$(echo "$CREATE_RESP" | grep -o '"id":[0-9]*' | head -1 | cut -d: -f2)

# 上传 APK
curl -s -X POST \
  -H "Authorization: token $TOKEN" \
  -H "Content-Type: application/vnd.android.package-archive" \
  --data-binary @"$APK_FILE" \
  "https://uploads.github.com/repos/$REPO/releases/$RELEASE_ID/assets?name=$APK_FILE"
```

---

## App 端实现要点

### 所需权限

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />
<uses-permission android:name="android.permission.DOWNLOAD_WITHOUT_NOTIFICATION" />
```

### FileProvider 配置

```xml
<!-- AndroidManifest.xml -->
<provider
    android:name="androidx.core.content.FileProvider"
    android:authorities="${applicationId}.fileprovider"
    android:exported="false"
    android:grantUriPermissions="true">
    <meta-data
        android:name="android.support.FILE_PROVIDER_PATHS"
        android:resource="@xml/file_paths" />
</provider>
```

```xml
<!-- res/xml/file_paths.xml -->
<paths>
    <external-cache-path name="apk" path="." />
</paths>
```

### 核心逻辑

```kotlin
data class UpdateInfo(
    val version: String,       // tag_name，如 "v1.1.0"
    val downloadUrl: String,   // assets[0].browser_download_url
    val releaseNotes: String,  // body 更新说明
    val fileSize: Long         // assets[0].size
)

// 1. 检查更新
suspend fun checkUpdate(): UpdateInfo? {
    val resp = okHttpClient.newCall(
        Request.Builder()
            .url("https://api.github.com/repos/HTGTY/SteamCalendarApp/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .build()
    ).execute()
    if (!resp.isSuccessful) return null

    val json = JSONObject(resp.body!!.string())
    val latestTag = json.getString("tag_name")          // "v1.1.0"
    val currentTag = "v${BuildConfig.VERSION_NAME}"     // "v1.0.0"

    if (compareVersions(latestTag, currentTag) <= 0) return null

    val asset = json.getJSONArray("assets").getJSONObject(0)
    return UpdateInfo(
        version = latestTag,
        downloadUrl = asset.getString("browser_download_url"),
        releaseNotes = json.optString("body", ""),
        fileSize = asset.optLong("size", 0)
    )
}

// 2. 版本号比较（语义化版本）
fun compareVersions(v1: String, v2: String): Int {
    val parts1 = v1.removePrefix("v").split(".").map { it.toInt() }
    val parts2 = v2.removePrefix("v").split(".").map { it.toInt() }
    for (i in 0 until maxOf(parts1.size, parts2.size)) {
        val a = parts1.getOrElse(i) { 0 }
        val b = parts2.getOrElse(i) { 0 }
        if (a != b) return a - b
    }
    return 0
}

// 3. 下载 APK（使用 DownloadManager）
fun downloadApk(context: Context, updateInfo: UpdateInfo): Long {
    val request = DownloadManager.Request(Uri.parse(updateInfo.downloadUrl)).apply {
        setTitle("Steam 日历更新 ${updateInfo.version}")
        setDescription(updateInfo.releaseNotes)
        setMimeType("application/vnd.android.package-archive")
        setDestinationInExternalFilesDir(context, null, "update.apk")
        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
    }
    return (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager)
        .enqueue(request)
}

// 4. 安装 APK
fun installApk(context: Context) {
    val apkFile = File(context.getExternalFilesDir(null), "update.apk")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
```

---

## 版本规范

| 项目 | 格式 | 示例 |
|------|------|------|
| Git Tag | `v{major}.{minor}.{patch}` | `v1.0.0` |
| versionName | `{major}.{minor}.{patch}` | `1.0.0` |
| versionCode | 递增整数 | `1, 2, 3...` |
| APK 文件名 | `SteamCalendar-v{version}-signed.apk` | `SteamCalendar-v1.0.0-signed.apk` |

---

## 注意事项

1. **GitHub API 限流**：未认证 60 次/小时/IP，App 端正常使用足够。如需提高可传 `Authorization` header
2. **下载路径**：使用 `externalCacheDir` 或 `getExternalFilesDir`，避免存储权限问题
3. **Android 8+**：必须声明 `REQUEST_INSTALL_PACKAGES` 权限，用户需手动允许「安装未知应用」
4. **Release 说明**：建议使用 Markdown 格式，App 端可用 Markdown 渲染库展示
5. **ProGuard/R8**：若开启混淆，对 JSON 解析相关的数据类保持 `@Keep` 或添加混淆规则
