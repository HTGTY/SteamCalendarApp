package h.htgty386.steam.calendar;

import android.Manifest;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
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
    private float downX, downY;
    private boolean draggingCalendar;
    private float mDownX;          // 手指按下 X（跟手起点）
    private float mLastDragX;      // 最近一次 MOVE 的 X
    private float mDragOffset;     // 拖拽累计位移（0.6 阻尼）
    private VelocityTracker velocityTracker;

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
        // 日历手势：手指拖动跟手，松手后按手势速度滑出/滑入翻月
        grid.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (mAnimating) return false;
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getX();
                        downY = event.getY();
                        draggingCalendar = false;
            mDownX = downX;
            mLastDragX = mDownX;
            mDragOffset = 0f;
                        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
                        else velocityTracker.clear();
                        velocityTracker.addMovement(event);
                        return false; // 先交给 GridView（点击 / 纵向滚动）
                    case MotionEvent.ACTION_MOVE:
                        if (velocityTracker == null) return false;
                        velocityTracker.addMovement(event);
                        velocityTracker.computeCurrentVelocity(1000);
                        float dx = event.getX() - downX;
                        float dy = event.getY() - downY;
                        if (!draggingCalendar) {
                            int slop = ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
                            if (Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy) * 1.2f) {
                                draggingCalendar = true;
                                grid.setPressed(false);
                                if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                            }
                        }
                        if (draggingCalendar) {
                // 跟手拖动：0.6 阻尼累计位移，日历实时跟随手指
                float step = event.getX() - mLastDragX;
                mLastDragX = event.getX();
                mDragOffset += step * 0.6f;
                grid.setTranslationX(mDragOffset);
                return true;
            }
                        return false;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (!draggingCalendar) {
                            if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
                            return false;
                        }
                        float fx = mDragOffset;
                        float vel = 0;
                        if (velocityTracker != null) {
                            velocityTracker.addMovement(event);
                            velocityTracker.computeCurrentVelocity(1000);
                            vel = velocityTracker.getXVelocity();
                            velocityTracker.recycle();
                            velocityTracker = null;
                        }
                        int w = grid.getWidth() > 0 ? grid.getWidth() : 1080;
                        boolean flip = Math.abs(fx) > w * 0.30f || Math.abs(vel) > 800;
                        if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) flip = false;
                        if (flip && Math.abs(fx) > 20) {
                            swipeFlip(fx < 0 ? 1 : -1, vel);
                        } else {
                            mAnimating = true;
            grid.animate().translationX(0).setDuration(150)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override public void run() { mAnimating = false; }
                }).start();
                        }
                        draggingCalendar = false;
                        return true;
                }
                return false;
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

    /** 翻月（带左右滑出/滑入动画）：按钮点击走默认动画 */
    private void changeMonth(final int delta) {
        if (mAnimating) return;
        swipeFlip(delta, 0);
    }

    /** 手势/按钮翻月：按手势速度决定动画时长，旧月滑出后新月滑入 */
    private void swipeFlip(final int delta, float velocityX) {
        final int dir = delta > 0 ? 1 : -1;
        final int width = grid.getWidth() > 0 ? grid.getWidth() : 1080;
        mAnimating = true;
        long dur; float v = Math.abs(velocityX);
        if (v >= 800) { dur = 100; } else if (v <= 120) { dur = 450; } else { dur = (long) (450 - (v - 120) * (350.0 / 680)); }
        grid.animate().translationX(-dir * width)
                .setDuration(dur)
                .setInterpolator(new DecelerateInterpolator())
                .withEndAction(new Runnable() {
                    @Override public void run() {
                        month += delta;
                        if (month < 1) { month = 12; year--; }
                        else if (month > 12) { month = 1; year++; }
                        refresh();
                        grid.setTranslationX(dir * width);
                        grid.animate().translationX(0)
                                .setDuration(dur)
                                .setInterpolator(new DecelerateInterpolator())
                                .withEndAction(new Runnable() {
                                    @Override public void run() { mAnimating = false; }
                                })
                                .start();
                    }
                })
                .start();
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

    /** 右上角设置：跳转到设置页 */
    private void showSettingsMenu() {
        startActivity(new Intent(this, SettingsActivity.class));
    }


}
