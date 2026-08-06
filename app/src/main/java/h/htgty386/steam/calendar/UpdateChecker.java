package h.htgty386.steam.calendar;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * 检查 GitHub Releases 更新，下载并安装 APK。
 * 使用 HttpURLConnection + DownloadManager，无需第三方依赖。
 */
public class UpdateChecker {

    /** GitHub Releases API（公开仓库免认证） */
    private static final String GITHUB_API_URL =
            "https://api.github.com/repos/HTGTY/SteamCalendarApp/releases/latest";

    private final Activity activity;
    private final String currentVersion; // 如 "1.0"
    private long downloadId = -1;
    private BroadcastReceiver downloadReceiver;

    public UpdateChecker(Activity activity, String currentVersion) {
        this.activity = activity;
        this.currentVersion = currentVersion;
    }

    /** 启动检查（子线程网络请求，回调自动切回主线程） */
    public void check() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection conn = null;
                try {
                    URL url = new URL(GITHUB_API_URL);
                    conn = (HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setRequestProperty("Accept", "application/vnd.github+json");
                    conn.setConnectTimeout(15000);
                    conn.setReadTimeout(15000);
                    conn.connect();

                    int code = conn.getResponseCode();
                    if (code != 200) {
                        postError("服务器返回 " + code);
                        return;
                    }

                    BufferedReader reader = new BufferedReader(
                            new InputStreamReader(conn.getInputStream(), "UTF-8"));
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        sb.append(line);
                    }
                    reader.close();

                    JSONObject json = new JSONObject(sb.toString());
                    String tagName = json.getString("tag_name"); // 如 "v1.1"
                    String latestVersion = tagName.replaceFirst("(?i)^v", ""); // "1.1"
                    String releaseNotes = json.optString("body", "无更新说明");

                    String apkUrl = null;
                    String apkName = "SteamCalendar.apk";

                    // 查找第一个 APK asset
                    if (json.has("assets") && json.getJSONArray("assets").length() > 0) {
                        JSONObject asset = json.getJSONArray("assets").getJSONObject(0);
                        apkUrl = asset.getString("browser_download_url");
                        apkName = asset.optString("name", apkName);
                    }

                    if (apkUrl == null) {
                        postError("未找到下载文件");
                        return;
                    }

                    if (compareVersions(latestVersion, currentVersion) > 0) {
                        postUpdateFound(latestVersion, releaseNotes, apkUrl, apkName);
                    } else {
                        postNoUpdate();
                    }
                } catch (Exception e) {
                    postError(e.getMessage() != null ? e.getMessage() : "网络请求失败");
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        }).start();
    }

    /**
     * 版本号比较（支持 "1.0" vs "1.1" 等格式）
     * 返回 >0 表示 v1 > v2，0 相等，<0 v1 < v2
     */
    private int compareVersions(String v1, String v2) {
        String[] p1 = v1.split("\\.");
        String[] p2 = v2.split("\\.");
        int len = Math.max(p1.length, p2.length);
        for (int i = 0; i < len; i++) {
            int n1 = i < p1.length ? Integer.parseInt(p1[i].trim()) : 0;
            int n2 = i < p2.length ? Integer.parseInt(p2[i].trim()) : 0;
            if (n1 != n2) return n1 - n2;
        }
        return 0;
    }

    // ---- 主线程回调 ----

    private void postUpdateFound(final String newVersion, final String releaseNotes,
                                  final String downloadUrl, final String apkName) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                if (activity.isFinishing()) return;
                new AlertDialog.Builder(activity, R.style.Theme_SteamAlertDialog)
                        .setTitle("发现新版本 V" + newVersion)
                        .setMessage(releaseNotes)
                        .setPositiveButton("立即更新", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int w) {
                                downloadAndInstall(downloadUrl, apkName, newVersion);
                            }
                        })
                        .setNegativeButton("稍后再说", null)
                        .show();
            }
        });
    }

    private void postNoUpdate() {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                if (activity.isFinishing()) return;
                Toast.makeText(activity, "当前已是最新版本 V" + currentVersion,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void postError(final String message) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                if (activity.isFinishing()) return;
                Toast.makeText(activity, "检查更新失败：" + message, Toast.LENGTH_LONG).show();
            }
        });
    }

    // ---- 下载与安装 ----

    /**
     * 通过 DownloadManager 下载 APK，完成后自动弹出安装界面。
     */
    public void downloadAndInstall(String downloadUrl, String fileName, String newVersion) {
        // Android 8+：检查安装权限
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!activity.getPackageManager().canRequestPackageInstalls()) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES);
                intent.setData(Uri.parse("package:" + activity.getPackageName()));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(intent);
                Toast.makeText(activity, "请先允许「安装未知应用」权限，然后再次点击更新",
                        Toast.LENGTH_LONG).show();
                return;
            }
        }

        // 清理旧 APK
        File apkFile = new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                fileName);
        if (apkFile.exists()) apkFile.delete();

        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(downloadUrl));
        request.setTitle("Steam日历 V" + newVersion + " 更新");
        request.setDescription("正在下载更新...");
        request.setDestinationInExternalFilesDir(activity, Environment.DIRECTORY_DOWNLOADS,
                fileName);
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE);

        DownloadManager dm = (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
        downloadId = dm.enqueue(request);
        Toast.makeText(activity, "开始下载更新...", Toast.LENGTH_SHORT).show();

        // 注册下载完成广播
        downloadReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
                if (id == downloadId) {
                    installApk(apkFile);
                    cleanup();
                }
            }
        };
        activity.registerReceiver(downloadReceiver,
                new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE));
    }

    /** 调用系统安装器 */
    private void installApk(File apkFile) {
        if (!apkFile.exists()) {
            Toast.makeText(activity, "下载文件不存在", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW);
        Uri uri;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            uri = FileProvider.getUriForFile(activity,
                    activity.getPackageName() + ".fileprovider", apkFile);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } else {
            uri = Uri.fromFile(apkFile);
        }
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        activity.startActivity(intent);
    }

    /** 清理广播注册（在 Activity onDestroy 或下载完成后调用） */
    public void cleanup() {
        if (downloadReceiver != null) {
            try {
                activity.unregisterReceiver(downloadReceiver);
            } catch (Exception ignored) {
            }
            downloadReceiver = null;
        }
    }
}
