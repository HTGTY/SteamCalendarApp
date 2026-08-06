package l;

import java.util.ArrayList;
import java.util.List;

/** Steam 商店固定节日活动数据源（内置离线数据，无需联网） */
public class EventStore {

    private static final List<SteamEvent> EVENTS = new ArrayList<SteamEvent>();

    static {
        // 活动标识色（与界面配色一致）
        int red    = 0xFFFF6B6B;
        int orange = 0xFFFFA500;
        int green  = 0xFFA4D007;
        int blue   = 0xFF66C0F4;
        int purple = 0xFFB48ADB;

        EVENTS.add(new SteamEvent("冬季特卖", "Winter Sale",
                "Steam 年度最大折扣季，全场海量游戏打折，持续约两周并跨年。Valve 历年固定 12 月下旬开始。",
                12, 21, 1, 4, SteamEvent.TYPE_FIXED, blue));

        EVENTS.add(new SteamEvent("农历新年特卖", "Lunar New Year Sale",
                "配合农历新年举办，日期随春节浮动（约 1 月底至 2 月中），独立游戏与亚洲区作品折扣多。",
                1, 28, 2, 9, SteamEvent.TYPE_ESTIMATED, red));

        EVENTS.add(new SteamEvent("新品节 · 二月场", "Steam Next Fest Feb",
                "Steam 每年三次的新品试玩节之一，大量未发售游戏提供免费 Demo。",
                2, 5, 2, 12, SteamEvent.TYPE_ESTIMATED, purple));

        EVENTS.add(new SteamEvent("春季特卖", "Spring Sale",
                "四大季节性特卖之一，约 3 月中旬开启，持续一周左右。",
                3, 13, 3, 20, SteamEvent.TYPE_ESTIMATED, green));

        EVENTS.add(new SteamEvent("新品节 · 六月场", "Steam Next Fest Jun",
                "Steam 新品节第二场，夏季档 Demo 试玩集中放送。",
                6, 9, 6, 16, SteamEvent.TYPE_ESTIMATED, purple));

        EVENTS.add(new SteamEvent("夏季特卖", "Summer Sale",
                "与冬季特卖并列的年度大促，约 6 月底开始，持续约两周。",
                6, 25, 7, 9, SteamEvent.TYPE_ESTIMATED, orange));

        EVENTS.add(new SteamEvent("新品节 · 十月场", "Steam Next Fest Oct",
                "Steam 新品节第三场，秋季游戏试玩盛宴。",
                10, 9, 10, 16, SteamEvent.TYPE_ESTIMATED, purple));

        EVENTS.add(new SteamEvent("万圣节特卖", "Halloween Sale",
                "万圣节主题特卖，恐怖/惊悚题材游戏集中打折。",
                10, 28, 11, 3, SteamEvent.TYPE_ESTIMATED, orange));

        EVENTS.add(new SteamEvent("秋季特卖", "Autumn Sale",
                "感恩节档期特卖，约 11 月底开始，持续一周左右。",
                11, 26, 12, 3, SteamEvent.TYPE_ESTIMATED, green));

        EVENTS.add(new SteamEvent("年度游戏大奖投票", "Steam Awards Voting",
                "Steam 年度大奖提名与投票期，玩家可为喜欢的游戏投票，投票有奖励徽章。",
                11, 20, 12, 1, SteamEvent.TYPE_ESTIMATED, purple));
    }

    /** 全部活动 */
    /** 全部活动：未结束的按开始日期升序在前，已结束的置底 */
    public static List<SteamEvent> all() {
        List<SteamEvent> sorted = new ArrayList<SteamEvent>(EVENTS);
        java.util.Collections.sort(sorted, new java.util.Comparator<SteamEvent>() {
            @Override
            public int compare(SteamEvent a, SteamEvent b) {
                boolean aEnd = a.isEnded();
                boolean bEnd = b.isEnded();
                if (aEnd != bEnd) return aEnd ? 1 : -1; // 已结束置底
                int ka = a.startMonth * 100 + a.startDay;
                int kb = b.startMonth * 100 + b.startDay;
                return ka - kb; // 未结束的按开始时间升序
            }
        });
        return sorted;
    }

    /** 某一天进行中的活动 */
    public static List<SteamEvent> on(int year, int month, int day) {
        List<SteamEvent> out = new ArrayList<SteamEvent>();
        for (SteamEvent e : EVENTS) {
            if (CalendarHelper.inRange(month, day, e)) {
                out.add(e);
            }
        }
        return out;
    }

    /** 覆盖某月的活动（用于日历圆点；跨年活动在 12 月与 1 月都算） */
    public static List<SteamEvent> inMonth(int year, int month) {
        int mStart = month * 100 + 1;
        int mEnd = month * 100 + CalendarHelper.daysInMonth(year, month);
        List<SteamEvent> out = new ArrayList<SteamEvent>();
        for (SteamEvent e : EVENTS) {
            int s = e.startMonth * 100 + e.startDay;
            int t = e.endMonth * 100 + e.endDay;
            boolean hit;
            if (s <= t) {
                hit = CalendarHelper.intersect(s, t, mStart, mEnd);
            } else {
                // 跨年：拆成 [s,12/31] 和 [1/1,t] 两段
                hit = CalendarHelper.intersect(s, 1231, mStart, mEnd)
                        || CalendarHelper.intersect(101, t, mStart, mEnd);
            }
            if (hit) {
                out.add(e);
            }
        }
        return out;
    }
}
