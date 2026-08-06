package h.htgty386.steam.calendar;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** 设置页：卡片式设置项，点击有按压缩放动画 */
public class SettingsActivity extends AppCompatActivity {

    /** 当前版本号（与 build.gradle versionName 一致） */
    private static final String VERSION = "1.0";

    private UpdateChecker updateChecker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        // 返回
        findViewById(R.id.btn_back).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });

        // 检测更新卡片
        LinearLayout cardUpdate = findViewById(R.id.card_update);
        bindPressAnimation(cardUpdate);
        cardUpdate.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { checkUpdate(); }
        });

        // 关于卡片
        LinearLayout cardAbout = findViewById(R.id.card_about);
        bindPressAnimation(cardAbout);
        cardAbout.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAboutDialog(); }
        });
    }

    /** 检测更新（调用 GitHub Releases API） */
    private void checkUpdate() {
        Toast.makeText(this, "正在检查更新...", Toast.LENGTH_SHORT).show();
        updateChecker = new UpdateChecker(this, VERSION);
        updateChecker.check();
    }

    /** 关于：作者、邮箱、免责声明 */
    private void showAboutDialog() {
        String msg = "作者：HTGT386（黄桃罐头吖386）\n"
                + "邮箱（QQ）：3975320058@qq.com\n\n"
                + "—— 免责声明 ——\n"
                + "本应用为个人兴趣爱好开发，与 Valve / Steam 官方无任何关联。\n"
                + "应用内活动日期部分为往年规律推算的「预计」时间，实际以 Steam 官方公告为准，仅供参考，不构成任何承诺。\n"
                + "请勿将本应用数据用于商业用途。";
        new AlertDialog.Builder(this, R.style.Theme_SteamAlertDialog)
                .setTitle("关于")
                .setMessage(msg)
                .setPositiveButton("知道了", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (updateChecker != null) {
            updateChecker.cleanup();
        }
    }

    /** 卡片按压缩放动画（按下缩小，抬起/取消恢复） */
    public static void bindPressAnimation(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                        break;
                }
                return false;
            }
        });
    }
}
