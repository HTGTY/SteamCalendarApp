package l;

/**
 * Steam 固定/大概率会有的节日活动数据模型。
 */
public class SteamEvent {

    /** 日期相对固定（Valve 历年基本一致） */
    public static final int TYPE_FIXED = 0;
    /** 预计日期（每年浮动，如农历新年，具体以官方公告为准） */
    public static final int TYPE_ESTIMATED = 1;

    public String name;    // 中文名称
    public String nameEn;  // 英文名称
    public String desc;    // 说明
    public int startMonth; // 开始月 1-12
    public int startDay;   // 开始日
    public int endMonth;   // 结束月（可跨年，如冬促 12 月 - 次年 1 月）
    public int endDay;     // 结束日
    public int type;       // TYPE_FIXED / TYPE_ESTIMATED
    public int color;      // 标识颜色 ARGB

    public SteamEvent(String name, String nameEn, String desc,
                      int startMonth, int startDay, int endMonth, int endDay,
                      int type, int color) {
        this.name = name;
        this.nameEn = nameEn;
        this.desc = desc;
        this.startMonth = startMonth;
        this.startDay = startDay;
        this.endMonth = endMonth;
        this.endDay = endDay;
        this.type = type;
        this.color = color;
    }

    /** 日期区间文本，如 "6月25日 - 7月9日" */
    public String rangeText() {
        return startMonth + "月" + startDay + "日 – " + endMonth + "月" + endDay + "日";
    }

    /** 类型标签 */
    public String typeText() {
        return type == TYPE_FIXED ? "固定" : "预计";
    }

    /** 复制口令：活动名 + Steam 商店搜索链接 */
    public String copyText() {
        return "【Steam 活动】" + name
                + "（" + nameEn + "）\n"
                + "时间：" + rangeText() + "  [" + typeText() + "]\n"
                + "Steam 商店搜索：" + "https://store.steampowered.com/search/?term=" + urlEncode(name);
    }

    private static String urlEncode(String s) {
        try {
            return java.net.URLEncoder.encode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    /** 倒计时文本 */
    public String countdownText() {
        java.util.Calendar now = java.util.Calendar.getInstance();
        int y = now.get(java.util.Calendar.YEAR);
        int m = now.get(java.util.Calendar.MONTH) + 1;
        int d = now.get(java.util.Calendar.DAY_OF_MONTH);
        long today = toMillis(y, m, d);
        long start = toMillis(y, startMonth, startDay);
        int endY = y;
        if (endMonth < startMonth) endY = y + 1; // 跨年活动
        long end = toMillis(endY, endMonth, endDay);
        final long DAY = 86400000L;

        if (today < start) {
            long days = (start - today) / DAY;
            return "还剩 " + days + " 天开始";
        } else if (today <= end) {
            long days = (end - today) / DAY;
            if (days == 0) return "今天最后一天";
            return "进行中，剩 " + days + " 天";
        } else {
            long days = (toMillis(y + 1, startMonth, startDay) - today) / DAY;
            return "已结束 · 明年还有 " + days + " 天";
        }
    }

    /** 是否已结束（跨年活动：结束月<开始月时结束日算次年） */
    public boolean isEnded() {
        java.util.Calendar now = java.util.Calendar.getInstance();
        int y = now.get(java.util.Calendar.YEAR);
        int m = now.get(java.util.Calendar.MONTH) + 1;
        int d = now.get(java.util.Calendar.DAY_OF_MONTH);
        long today = toMillis(y, m, d);
        int endY = y;
        if (endMonth < startMonth) endY = y + 1; // 跨年活动
        long end = toMillis(endY, endMonth, endDay);
        return today > end;
    }

    private long toMillis(int year, int month, int day) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.clear();
        c.set(year, month - 1, day, 0, 0, 0);
        return c.getTimeInMillis();
    }
}
