package h.htgty386.steam.calendar;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.TranslateAnimation;
import android.view.animation.Animation;
import android.view.View;
import android.widget.AdapterView;
import android.widget.GridView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;

import l.CalendarAdapter;
import l.EventCardAdapter;
import l.EventStore;
import l.SteamEvent;
import l.NotificationReceiver;

/**
 * Steam 活动日历主界面。
 * 上方：月历（今天蓝色描边、活动日期浅蓝底 + 圆点）；
 * 下方：活动卡片列表，点击卡片弹出活动详情，可跳转日历或「预定提醒」写入系统日程；
 * 右上角：设置按钮 → 关于（作者、邮箱、免责声明）。
 */
public class MainActivity extends AppCompatActivity {

    private static final int REQ_CALENDAR = 100;

    private TextView tvYearMonth;
    private GridView grid;
    private ListView listEvents;
    private CalendarAdapter adapter;
    private GestureDetector gestureDetector;

    private int year, month;
    private SteamEvent pendingEvent; // 等待授权后写入日程的活动

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvYearMonth = findViewById(R.id.tv_year_month);
        grid = findViewById(R.id.grid_calendar);
        listEvents = findViewById(R.id.list_events);

        Calendar now = Calendar.getInstance();
        year = now.get(Calendar.YEAR);
        month = now.get(Calendar.MONTH) + 1;

        adapter = new CalendarAdapter(this);
        grid.setAdapter(adapter);
        // 左右滑动切换月份：左滑→下一月，右滑→上一月
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) return false;
                float dx = e2.getX() - e1.getX();
                float dy = e2.getY() - e1.getY();
                // 水平滑动占主导且位移足够大才翻月，避免干扰日历垂直滚动
                if (Math.abs(dx) > Math.abs(dy) * 1.5f && Math.abs(dx) > 100) {
                    if (dx < 0) changeMonth(1);   // 左滑 → 下一月
                    else changeMonth(-1);         // 右滑 → 上一月
                    return true;
                }
                return false;
            }
        });
        grid.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                return gestureDetector.onTouchEvent(event);
            }
        });


        findViewById(R.id.btn_prev).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { changeMonth(-1); }
        });
        findViewById(R.id.btn_next).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { changeMonth(1); }
        });
        findViewById(R.id.btn_today).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goToday(); }
        });
        findViewById(R.id.btn_all).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showAllEvents(); }
        });
        findViewById(R.id.btn_settings).setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showSettingsMenu(); }
        });

        // 点击日历某一天 → 弹出当天活动详情
        grid.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                int day = adapter.getDayAt(position);
                if (day > 0) showDayEvents(day);
            }
        });

        // 下方活动卡片列表：点击 → 活动详情弹窗（跳转日历 / 预定提醒）
        final List<SteamEvent> all = EventStore.all();
        listEvents.setAdapter(new EventCardAdapter(this, all, new EventCardAdapter.OnEventClickListener() {
            @Override public void onEventClick(SteamEvent e) { showEventDialog(e); }
        }));

        refresh();
    }

    /** 翻月 */
    private boolean mAnimating = false;

    /** 翻月（带左右滑出/滑入动画） */
    private void changeMonth(final int delta) {
        if (mAnimating) return;
        final int dir = delta > 0 ? 1 : -1;
        final int width = grid.getWidth() > 0 ? grid.getWidth() : 1080;
        mAnimating = true;
        Animation out = new TranslateAnimation(0, -dir * width, 0, 0);
        out.setDuration(150);
        out.setInterpolator(new DecelerateInterpolator());
        out.setAnimationListener(new Animation.AnimationListener() {
            @Override public void onAnimationStart(Animation a) { }
            @Override public void onAnimationRepeat(Animation a) { }
            @Override public void onAnimationEnd(Animation a) {
                month += delta;
                if (month < 1) {
                    month = 12;
                    year--;
                } else if (month > 12) {
                    month = 1;
                    year++;
                }
                refresh();
                grid.clearAnimation();
                Animation in = new TranslateAnimation(dir * width, 0, 0, 0);
                in.setDuration(150);
                in.setInterpolator(new DecelerateInterpolator());
                in.setAnimationListener(new Animation.AnimationListener() {
                    @Override public void onAnimationStart(Animation a) { }
                    @Override public void onAnimationRepeat(Animation a) { }
                    @Override public void onAnimationEnd(Animation a) {
                        mAnimating = false;
                    }
                });
                grid.startAnimation(in);
            }
        });
        grid.startAnimation(out);
    }

    /** 回到今天 */
    private void goToday() {
        Calendar now = Calendar.getInstance();
        year = now.get(Calendar.YEAR);
        month = now.get(Calendar.MONTH) + 1;
        refresh();
    }

    private void refresh() {
        tvYearMonth.setText(year + " 年 " + month + " 月");
        adapter.setData(year, month, EventStore.inMonth(year, month));
    }

    /** 点击活动卡片：弹出详情，可跳转日历或预定提醒 */
    private void showEventDialog(final SteamEvent e) {
        String msg = "英文名：" + e.nameEn
                + "\n时间：" + e.rangeText() + "  [" + e.typeText() + "]"
                + "\n\n" + e.desc;
        new AlertDialog.Builder(this, R.style.Theme_SteamAlertDialog)
                .setTitle(e.name)
                .setMessage(msg)
                .setPositiveButton("跳转日历", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { jumpToEvent(e); }
                })
                .setNegativeButton("预定提醒", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { addEventReminder(e); }
                })
                .setNeutralButton("取消", null)
                .show();
    }

    /** 预定提醒：写入系统日历日程（先检查 / 申请日历权限） */
    private void addEventReminder(SteamEvent e) {
        if (Build.VERSION.SDK_INT >= 23
                && (checkSelfPermission(Manifest.permission.WRITE_CALENDAR) != PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED)) {
            pendingEvent = e;
            requestPermissions(new String[]{Manifest.permission.WRITE_CALENDAR, Manifest.permission.READ_CALENDAR}, REQ_CALENDAR);
            return;
        }
        writeToCalendar(e);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CALENDAR) {
            if (grantResults.length >= 2
                        && grantResults[0] == PackageManager.PERMISSION_GRANTED
                        && grantResults[1] == PackageManager.PERMISSION_GRANTED) {
                if (pendingEvent != null) writeToCalendar(pendingEvent);
            } else {
                Toast.makeText(this, "未获得日历权限，无法写入日程", Toast.LENGTH_SHORT).show();
            }
            pendingEvent = null;
        }
    }

    /** 真正写入系统日历 */
    private void writeToCalendar(SteamEvent e) {
        ContentResolver cr = getContentResolver();
        Cursor c = null;
        long calId = -1;
        try {
            c = cr.query(CalendarContract.Calendars.CONTENT_URI,
                    new String[]{CalendarContract.Calendars._ID},
                    CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL + ">=?",
                    new String[]{String.valueOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR)},
                    null);
            if (c != null && c.moveToFirst()) {
                calId = c.getLong(0);
            }
        } finally {
            if (c != null) c.close();
        }

        if (calId < 0) {
            Toast.makeText(this, "未找到可写入的日历，请先在系统「日历」中登录账户", Toast.LENGTH_LONG).show();
            return;
        }

        // 开始日期：开始月份已过的视为下一年
        Calendar start = Calendar.getInstance();
        int nowMonth = start.get(Calendar.MONTH) + 1;
        int y = start.get(Calendar.YEAR);
        if (e.startMonth < nowMonth) y++;
        start.set(y, e.startMonth - 1, e.startDay, 0, 0, 0);
        start.set(Calendar.MILLISECOND, 0);

        ContentValues v = new ContentValues();
        v.put(CalendarContract.Events.CALENDAR_ID, calId);
        v.put(CalendarContract.Events.TITLE, "Steam活动：" + e.name);
        v.put(CalendarContract.Events.DESCRIPTION,
                e.nameEn + "\n" + e.desc + "\n（来源：Steam活动日历，预计日期以官方公告为准）");
        v.put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().getID());
        v.put(CalendarContract.Events.ALL_DAY, 1);
        v.put(CalendarContract.Events.DTSTART, start.getTimeInMillis());
        v.put(CalendarContract.Events.DURATION, "P1D");

        Uri uri = cr.insert(CalendarContract.Events.CONTENT_URI, v);
            NotificationReceiver.schedule(this, e, y);
        if (uri != null) {
            Toast.makeText(this,
                    "已写入系统日程并已设置当天9点通知：「" + e.name + "」" + y + "年" + e.startMonth + "月" + e.startDay + "日",
                    Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, "写入日程失败，请重试", Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * 点击活动卡片：日历跳转到该活动的开始日期并橙色高亮。
     * 若开始月份已过（如 6 月点春季特卖 3 月），则视为下一年，跳到最近一次。
     */
    private void jumpToEvent(SteamEvent e) {
        int targetYear = year;
        int nowMonth = Calendar.getInstance().get(Calendar.MONTH) + 1;
        if (e.startMonth < nowMonth) {
            targetYear = Calendar.getInstance().get(Calendar.YEAR) + 1;
        } else {
            targetYear = Calendar.getInstance().get(Calendar.YEAR);
        }
        year = targetYear;
        month = e.startMonth;
        adapter.select(year, month, e.startDay);
        refresh();
        Toast.makeText(this,
                "已跳转到「" + e.name + "」开始日：" + month + " 月 " + e.startDay + " 日",
                Toast.LENGTH_SHORT).show();
    }

    /** 点击某一天：弹出当天活动详情 */
    private void showDayEvents(int day) {
        List<SteamEvent> list = EventStore.on(year, month, day);
        StringBuilder sb = new StringBuilder();
        if (list.isEmpty()) {
            sb.append("这一天没有已知的固定活动。\n\n可关注 Steam 官 方公告获取临时活动信息。");
        } else {
            for (SteamEvent e : list) {
                sb.append("● ").append(e.name).append(" (").append(e.nameEn).append(")\n");
                sb.append("   时间：").append(e.rangeText()).append("  [").append(e.typeText()).append("]\n");
                sb.append("   说明：").append(e.desc).append("\n\n");
            }
        }
        new AlertDialog.Builder(this, R.style.Theme_SteamAlertDialog)
                .setTitle(year + "年" + month + "月" + day + "日 · Steam 活动")
                .setMessage(sb.toString().trim())
                .setPositiveButton("知道了", null)
                .show();
    }

    /** 全年活动一览 */
    private void showAllEvents() {
        StringBuilder sb = new StringBuilder();
        for (SteamEvent e : EventStore.all()) {
            sb.append(e.name).append(" (").append(e.nameEn).append(")\n");
            sb.append("  ").append(e.rangeText()).append("  [").append(e.typeText()).append("]\n\n");
        }
        sb.append("「预计」日期每年浮动，具体以 Steam 官 方公告为准。");
        new AlertDialog.Builder(this, R.style.Theme_SteamAlertDialog)
                .setTitle("全年固定活动一览")
                .setMessage(sb.toString().trim())
                .setPositiveButton("知道了", null)
                .show();
    }

    /** 右上角设置：目前一个选项「关于」 */
    private void showSettingsMenu() {
        new AlertDialog.Builder(this, R.style.Theme_SteamAlertDialog)
                .setTitle("设置")
                .setItems(new String[]{"关于"}, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        showAboutDialog();
                    }
                })
                .show();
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
}
