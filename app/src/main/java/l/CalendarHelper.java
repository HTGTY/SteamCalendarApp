package l;

import java.util.Calendar;

/** 日历计算工具 */
public class CalendarHelper {

    /** 某年某月的天数，month 为 1-12 */
    public static int daysInMonth(int year, int month) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month - 1, 1);
        return c.getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    /** 某年某月 1 号是星期几：0=周日 1=周一 ... 6=周六 */
    public static int firstDayOfWeek(int year, int month) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(year, month - 1, 1);
        return c.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
    }

    /** 判断 (m,d) 是否落在活动的日期区间内（支持跨年区间，如 12/21 - 1/4） */
    public static boolean inRange(int m, int d, SteamEvent e) {
        int v = m * 100 + d;
        int s = e.startMonth * 100 + e.startDay;
        int t = e.endMonth * 100 + e.endDay;
        if (s <= t) {
            return v >= s && v <= t;
        }
        return v >= s || v <= t; // 跨年
    }

    /** 两个闭区间 [a1,a2] 与 [b1,b2] 是否有交集 */
    static boolean intersect(int a1, int a2, int b1, int b2) {
        return a1 <= b2 && b1 <= a2;
    }
}
