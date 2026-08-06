package l;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.core.app.NotificationCompat;

import java.util.Calendar;

import h.htgty386.steam.calendar.MainActivity;

/**
 * 本地通知提醒：
 * 预定提醒时用 AlarmManager 在活动开始当天上午 9:00 弹出系统通知。
 * 同一活动多次预定会覆盖（requestCode = e.hashCode()）。
 */
public class NotificationReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID = "steam_event_reminder";
    private static final String EXTRA_NAME = "event_name";
    private static final String EXTRA_NAME_EN = "event_name_en";
    private static final String EXTRA_START = "event_start"; // 如 "6月25日"

    @Override
    public void onReceive(Context context, Intent intent) {
        String name = intent.getStringExtra(EXTRA_NAME);
        String nameEn = intent.getStringExtra(EXTRA_NAME_EN);
        String start = intent.getStringExtra(EXTRA_START);
        if (name == null) return;

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Steam活动提醒",
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("活动开始当天上午提醒");
            nm.createNotificationChannel(ch);
        }

        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

        String text = start + " 开始" + (nameEn != null && nameEn.length() > 0 ? "（" + nameEn + "）" : "")
                + "，记得去看看 Steam 商店！";
        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Steam 活动开始：" + name)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH);

        nm.notify((int) (System.currentTimeMillis() & 0x7fffffff), b.build());
    }

    /** 预定活动开始当天 9:00 的通知；已过期则顺延到明年同日。 */
    public static void schedule(Context ctx, SteamEvent e, int year) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(ctx, NotificationReceiver.class);
        i.putExtra(EXTRA_NAME, e.name);
        i.putExtra(EXTRA_NAME_EN, e.nameEn);
        i.putExtra(EXTRA_START, e.startMonth + "月" + e.startDay + "日");
        PendingIntent pi = PendingIntent.getBroadcast(ctx, e.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

        Calendar c = Calendar.getInstance();
        c.set(year, e.startMonth - 1, e.startDay, 9, 0, 0);
        c.set(Calendar.MILLISECOND, 0);
        long trigger = c.getTimeInMillis();
        if (trigger <= System.currentTimeMillis()) {
            c.add(Calendar.YEAR, 1);
            trigger = c.getTimeInMillis();
        }

        if (Build.VERSION.SDK_INT >= 23) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, trigger, pi);
        }
    }

    /** 取消某个活动的通知（预留，暂未在 UI 使用）。 */
    public static void cancel(Context ctx, SteamEvent e) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(ctx, NotificationReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, e.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        am.cancel(pi);
    }
}
