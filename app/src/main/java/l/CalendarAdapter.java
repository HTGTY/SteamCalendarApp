package l;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * 月历网格适配器。所有格子统一 FrameLayout，避免 convertView 复用类型冲突。
 * 支持：今天蓝色描边、选中日期橙色高亮、活动日期浅蓝底 + 彩色圆点。
 */
public class CalendarAdapter extends BaseAdapter {

    private final Context ctx;
    private int year, month;
    private List<SteamEvent> events = new ArrayList<SteamEvent>();
    private int selectedYear = -1, selectedMonth = -1, selectedDay = -1;
    private final int todayYear, todayMonth, todayDay;

    public CalendarAdapter(Context c) {
        ctx = c;
        Calendar now = Calendar.getInstance();
        todayYear = now.get(Calendar.YEAR);
        todayMonth = now.get(Calendar.MONTH) + 1;
        todayDay = now.get(Calendar.DAY_OF_MONTH);
    }

    public void setData(int y, int m, List<SteamEvent> list) {
        year = y;
        month = m;
        events = (list != null) ? list : new ArrayList<SteamEvent>();
        notifyDataSetChanged();
    }

    /** 高亮选中指定日期（用于点击活动卡片后跳转）。 */
    public void select(int y, int m, int d) {
        selectedYear = y;
        selectedMonth = m;
        selectedDay = d;
        notifyDataSetChanged();
    }

    /** 当前网格中第 position 格对应的日期；空白格返回 0。 */
    public int getDayAt(int position) {
        int offset = CalendarHelper.firstDayOfWeek(year, month);
        int day = position - offset + 1;
        int dim = CalendarHelper.daysInMonth(year, month);
        if (day < 1 || day > dim) return 0;
        return day;
    }

    /** 事件 e 是否包含 (y,m,d)。 */
    private static boolean containsEvent(SteamEvent e, int y, int m, int d) {
        if (e.startMonth <= e.endMonth) {
            // 同一年内区间（如 2/5 – 2/12）
            return (m > e.startMonth || (m == e.startMonth && d >= e.startDay))
                    && (m < e.endMonth || (m == e.endMonth && d <= e.endDay));
        }
        // 跨年区间（如 12/21 – 1/4）
        if (m > e.startMonth || m < e.endMonth) return true;
        if (m == e.startMonth) return d >= e.startDay;
        if (m == e.endMonth) return d <= e.endDay;
        return false;
    }

    @Override public int getCount() {
        return CalendarHelper.firstDayOfWeek(year, month) + CalendarHelper.daysInMonth(year, month);
    }

    @Override public Object getItem(int position) { return null; }
    @Override public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        int day = getDayAt(position);

        FrameLayout cell;
        if (convertView instanceof FrameLayout) {
            cell = (FrameLayout) convertView;
            cell.removeAllViews();
        } else {
            cell = new FrameLayout(ctx);
        }
        cell.setLayoutParams(new GridView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(54)));
        cell.setPadding(dp(2), dp(2), dp(2), dp(2));

        if (day <= 0) return cell;

        // 当天活动
        List<SteamEvent> dayEvents = new ArrayList<SteamEvent>();
        for (SteamEvent e : events) {
            if (containsEvent(e, year, month, day)) dayEvents.add(e);
        }

        boolean isToday = (year == todayYear && month == todayMonth && day == todayDay);
        boolean isSelected = (year == selectedYear && month == selectedMonth && day == selectedDay);
        boolean hasEvents = !dayEvents.isEmpty();

        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setCornerRadius(dp(8));
        if (isSelected) {
            bg.setColor(0x33FFA500);
            bg.setStroke(dp(2), 0xFFFFA500);
        } else if (isToday) {
            bg.setColor(0x00000000);
            bg.setStroke(dp(1), 0xFF66C0F4);
        } else if (hasEvents) {
            bg.setColor(0x2266C0F4);
        } else {
            bg.setColor(0x00000000);
        }
        cell.setBackground(bg);

        // 日期数字
        TextView tv = new TextView(ctx);
        tv.setText(String.valueOf(day));
        tv.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        tv.setTextSize(14);
        tv.setTypeface(null, hasEvents ? Typeface.BOLD : Typeface.NORMAL);
        tv.setTextColor(hasEvents || isToday ? 0xFFFFFFFF : 0xFF8BA3B8);
        tv.setPadding(0, dp(3), 0, 0);
        cell.addView(tv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 底部活动圆点（最多 3 个）
        if (hasEvents) {
            LinearLayout dots = new LinearLayout(ctx);
            dots.setGravity(Gravity.CENTER_HORIZONTAL);
            dots.setOrientation(LinearLayout.HORIZONTAL);
            FrameLayout.LayoutParams dotsLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            dotsLp.bottomMargin = dp(4);
            dots.setLayoutParams(dotsLp);
            int show = Math.min(dayEvents.size(), 3);
            for (int i = 0; i < 3; i++) {
                View dot = new View(ctx);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(7), dp(7));
                dlp.rightMargin = (i < 2) ? dp(3) : 0;
                dot.setLayoutParams(dlp);
                if (i < show) {
                    GradientDrawable d = new GradientDrawable();
                    d.setShape(GradientDrawable.OVAL);
                    d.setColor(dayEvents.get(i).color);
                    dot.setBackground(d);
                } else {
                    dot.setVisibility(View.INVISIBLE);
                }
                dots.addView(dot);
            }
            cell.addView(dots);
        }

        return cell;
    }

    private int dp(int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }
}
