# l 包开发文档

> 包路径：`app/src/main/java/l/`
> 包含 6 个 Java 文件，共 628 行
> 生成日期：基于源码阅读整理

---

## 一、包结构总览

```
l/
├── SteamEvent.java          (108 行)  数据模型 — Steam 活动实体
├── CalendarHelper.java      ( 39 行)  工具类 — 日历计算 & 区间判断
├── CalendarAdapter.java     (173 行)  适配器 — 月历网格 GridView
├── EventCardAdapter.java    (204 行)  适配器 — 活动卡片列表
├── EventStore.java          (111 行)  数据源 — 内置活动数据
└── NotificationReceiver.java(101 行)  广播接收器 — 活动提醒通知
```

---

## 二、SteamEvent.java — 数据模型

### 2.1 类说明
Steam 固定/大概率会有的节日活动数据模型，包含活动名称、日期区间、类型、颜色等字段，并提供日期文本生成、状态计算、复制口令等方法。

### 2.2 常量

| 常量 | 值 | 说明 |
|------|----|------|
| `TYPE_FIXED` | 0 | 日期相对固定（Valve 历年基本一致） |
| `TYPE_ESTIMATED` | 1 | 预计日期（每年浮动，以官方公告为准） |

### 2.3 字段

| 字段 | 类型 | 说明 |
|------|------|------|
| `name` | String | 中文名称 |
| `nameEn` | String | 英文名称 |
| `desc` | String | 活动说明 |
| `startMonth` | int | 开始月 (1-12) |
| `startDay` | int | 开始日 |
| `endMonth` | int | 结束月（可跨年，如冬促 12 月 - 次年 1 月） |
| `endDay` | int | 结束日 |
| `type` | int | `TYPE_FIXED` / `TYPE_ESTIMATED` |
| `color` | int | 标识颜色 ARGB |

### 2.4 构造方法

```java
SteamEvent(String name, String nameEn, String desc,
           int startMonth, int startDay, int endMonth, int endDay,
           int type, int color)
```

### 2.5 方法

| 方法 | 返回值 | 说明 |
|------|--------|------|
| `rangeText()` | String | 日期区间文本，如 `"6月25日 – 7月9日"` |
| `typeText()` | String | 类型标签：`"固定"` / `"预计"` |
| `copyText()` | String | 复制口令：活动名 + 英文名 + 时间 + 类型 + Steam 商店搜索链接（URL 编码） |
| `statusText()` | String | 状态文本：进行中显示剩余天数，已结束显示距明年还有多少天 |
| `isEnded()` | boolean | 是否已结束（跨年活动：结束月 < 开始月时结束日算次年） |
| `toMillis(year, month, day)` | long | [private] 日期转毫秒时间戳辅助方法 |

### 2.6 跨年处理逻辑

- `isEnded()`：当 `endMonth < startMonth`（跨年活动），结束日期按次年计算
- `statusText()`：已结束时计算明年活动开始日距今的天数（年份 +1）

---

## 三、CalendarHelper.java — 日历计算工具

### 3.1 类说明
纯静态工具类，提供月历网格所需的日期计算和活动区间判断，无状态、无副作用。

### 3.2 方法

| 方法 | 签名 | 说明 |
|------|------|------|
| `daysInMonth` | `static int daysInMonth(int year, int month)` | 某年某月的天数（month 为 1-12），用 `Calendar.getActualMaximum()` |
| `firstDayOfWeek` | `static int firstDayOfWeek(int year, int month)` | 某年某月 1 号是星期几：0=周日, 1=周一, ... 6=周六 |
| `inRange` | `static boolean inRange(int m, int d, SteamEvent e)` | 判断 (m,d) 是否落在活动日期区间内，**支持跨年区间** |
| `intersect` | `static boolean intersect(int a1, int a2, int b1, int b2)` | 两个闭区间 [a1,a2] 与 [b1,b2] 是否有交集 |

### 3.3 跨年区间判断逻辑（inRange）

将日期编码为整数 `m * 100 + d`（如 12 月 21 日 → 1221）：

```
若 start <= end（同年区间）：v >= s && v <= t
若 start >  end（跨年区间）：v >= s || v <= t
```

---

## 四、CalendarAdapter.java — 月历网格适配器

### 4.1 类说明
`BaseAdapter` 子类，负责渲染月历 GridView 的每一天格子。所有格子统一使用 `FrameLayout`，避免 `convertView` 复用时的类型冲突。

### 4.2 字段

| 字段 | 类型 | 说明 |
|------|------|------|
| `ctx` | Context | 上下文 |
| `year`, `month` | int | 当前显示的年月 |
| `events` | List\<SteamEvent\> | 当月活动列表 |
| `selectedYear/Month/Day` | int | 选中的日期（-1 表示未选中） |
| `todayYear/Month/Day` | int | 今天的日期（构造时固定） |

### 4.3 方法

| 方法 | 说明 |
|------|------|
| `CalendarAdapter(Context c)` | 构造方法，初始化今天日期 |
| `setData(int y, int m, List<SteamEvent> list)` | 设置年月和活动数据，清空选中状态，刷新 |
| `setSelected(int y, int m, int d)` | 设置选中日期 |
| `getDayAt(int position)` | 网格位置 → 天数号（位置 < firstDayOfWeek 返回 -1，即空白格） |
| `isEventDay(int m, int d, SteamEvent e)` | 判断 (m,d) 是否在活动区间内（含跨年处理） |
| `getCount()` | 网格总数 = firstDayOfWeek + daysInMonth |
| `getView(...)` | 构建/复用格子视图 |
| `dp(int v)` | dp → px 转换 |

### 4.4 getView() 渲染逻辑

1. **空白格**：位置 < firstDayOfWeek → 返回空 FrameLayout
2. **日期号**：TextView 居中显示天数
3. **今天**：蓝色描边（GradientDrawable，stroke 2dp #66C0F4）
4. **选中日**：橙色高亮背景
5. **活动日**：浅蓝底色 (#1A66C0F4) + 底部彩色圆点
   - 圆点最多显示 3 个
   - 每个圆点颜色对应该活动的 `color` 字段
   - 用 `GradientDrawable(OVAL)` 绘制，7×7dp
   - 不足 3 个活动时剩余圆点设为 INVISIBLE

### 4.5 格子尺寸

- 每格高度：54dp
- 内边距：2dp 四周

---

## 五、EventCardAdapter.java — 活动卡片适配器

### 5.1 类说明
`BaseAdapter` 子类，负责渲染活动列表中的每张卡片。纯代码构建视图（无 XML 布局），支持点击事件、长按复制、按压缩放动画。

### 5.2 回调接口

```java
public interface OnEventClickListener {
    void onEventClick(SteamEvent e);
}
```

### 5.3 字段

| 字段 | 类型 | 说明 |
|------|------|------|
| `ctx` | Context | 上下文 |
| `events` | List\<SteamEvent\> | 活动列表 |
| `listener` | OnEventClickListener | 点击回调 |
| `todayYear/Month/Day` | int | 今天日期 |

### 5.4 方法

| 方法 | 说明 |
|------|------|
| `EventCardAdapter(Context c)` | 构造方法 |
| `setData(List<SteamEvent> list)` | 设置活动列表并刷新 |
| `setOnEventClickListener(listener)` | 设置点击回调 |
| `getView(...)` | 构建/复用卡片视图 |
| `dp(int v)` | dp → px 转换 |
| `bindPressAnimation(View v)` | 绑定按压缩放动画 |

### 5.5 getView() 卡片结构

```
LinearLayout (horizontal, 圆角卡片)
├── View              ← 左侧彩色竖条 (3dp 宽, event.color)
└── LinearLayout (vertical, textBox)
    ├── LinearLayout (horizontal, titleRow)
    │   ├── TextView  ← 活动中文名 (15sp, 白色, 粗体)
    │   └── TextView  ← 类型标签 ("固定"/"预计", event.color 背景, 8dp 圆角)
    ├── TextView      ← 英文名 (12sp, #8BA3B8)
    ├── TextView      ← 时间区间 (13sp, #66C0F4)
    └── TextView      ← 状态文本 (12sp, 灰色)
```

### 5.6 视觉效果

| 状态 | 效果 |
|------|------|
| 已结束活动 | 卡片 alpha = 0.22（半透明） |
| 进行中活动 | 卡片 alpha = 1.0 |
| 按下 | scaleX/scaleY = 0.95, 90ms |
| 抬起/取消 | scaleX/scaleY = 1.0, 120ms |
| 长按 | 复制 `copyText()` 到剪贴板，Toast 提示 |

### 5.7 卡片样式

- 背景：`#2A475E`（Steam 深蓝），圆角 10dp
- 内边距：12dp 四周

---

## 六、EventStore.java — 活动数据源

### 6.1 类说明
内置离线数据源，`static` 块中初始化所有 Steam 年度活动，无需联网。

### 6.2 标识颜色

| 变量 | ARGB 值 | 用途 |
|------|---------|------|
| `red` | 0xFFFF6B6B | 农历新年等红色主题 |
| `orange` | 0xFFFFA500 | 夏促/万圣节等橙色主题 |
| `green` | 0xFFA4D007 | 春促/秋促等绿色主题 |
| `blue` | 0xFF66C0F4 | 冬促等蓝色主题 |
| `purple` | 0xFFB48ADB | 新品节等紫色主题 |

### 6.3 内置活动列表

| 活动名 | 英文名 | 日期区间 | 类型 | 颜色 |
|--------|--------|----------|------|------|
| 冬季特卖 | Winter Sale | 12/21 – 1/4 | 固定 | blue |
| 农历新年特卖 | Lunar New Year Sale | 1/28 – 2/9 | 预计 | red |
| 新品节·二月场 | Steam Next Fest Feb | 2/5 – 2/12 | 预计 | purple |
| 春季特卖 | Spring Sale | 3/14 – 3/21 | 预计 | green |
| 新品节·六月场 | Steam Next Fest Jun | 6/9 – 6/16 | 预计 | purple |
| 夏季特卖 | Summer Sale | 6/25 – 7/9 | 预计 | orange |
| 新品节·十月场 | Steam Next Fest Oct | 10/9 – 10/16 | 预计 | purple |
| 万圣节特卖 | Halloween Sale | 10/28 – 11/3 | 预计 | orange |
| 秋季特卖 | Autumn Sale | 11/26 – 12/3 | 预计 | green |
| 年度游戏大奖投票 | Steam Awards Voting | 11/20 – 12/1 | 预计 | purple |

### 6.4 方法

| 方法 | 签名 | 说明 |
|------|------|------|
| `all()` | `static List<SteamEvent> all()` | 返回全部活动（不可修改列表） |
| `inMonth(year, month)` | `static List<SteamEvent> inMonth(int year, int month)` | 返回覆盖某月的活动 |

### 6.5 inMonth() 跨年处理

对跨年活动（`startMonth > endMonth`），拆分为两段分别判断交集：
- `[start, 12/31]` 与目标月区间求交集
- `[1/1, end]` 与目标月区间求交集
- 任一命中即包含

---

## 七、NotificationReceiver.java — 通知提醒

### 7.1 类说明
`BroadcastReceiver` 子类，配合 `AlarmManager` 实现活动开始当天的本地通知提醒。

### 7.2 常量

| 常量 | 值 | 说明 |
|------|----|------|
| `CHANNEL_ID` | `"steam_event_reminder"` | 通知渠道 ID |
| `EXTRA_NAME` | `"event_name"` | Intent 额外数据：活动中文名 |
| `EXTRA_NAME_EN` | `"event_name_en"` | Intent 额外数据：活动英文名 |
| `EXTRA_START` | `"event_start"` | Intent 额外数据：开始日期文本（如 "6月25日"） |

### 7.3 方法

#### onReceive(Context, Intent)
收到闹钟广播后构建并显示通知：

1. **创建通知渠道**（Android 8.0+）
   - 渠道名：`"Steam活动提醒"`
   - 描述：`"活动开始当天上午提醒"`
   - 重要性：`IMPORTANCE_HIGH`

2. **构建 PendingIntent**
   - 目标：`MainActivity`
   - Flags：`FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP`
   - Immutable flag（API 23+）

3. **通知内容**
   - 标题：`"Steam 活动开始：{活动名}"`
   - 正文：`"{开始日期} 开始（{英文名}），记得去看看 Steam 商店！"`
   - 样式：BigTextStyle（长文本展开）
   - 点击跳转 MainActivity，自动消失
   - 优先级：HIGH
   - 通知 ID：`event_name.hashCode()`（同一活动覆盖旧通知）

#### schedule(Context, SteamEvent) [static]
预定提醒闹钟：

1. 构建 Intent → PendingIntent，requestCode = `e.hashCode()`
2. 计算触发时间：活动开始日当天 **上午 9:00**
3. 若触发时间已过 → 自动延到次年同一天
4. API 23+：`setExactAndAllowWhileIdle()`（Doze 模式下也能触发）
5. API < 23：`set()`

#### cancel(Context, SteamEvent) [static]
取消某活动的闹钟（预留方法，当前 UI 未使用）。

### 7.4 通知渠道与权限

| 项目 | 说明 |
|------|------|
| 通知渠道 | Android 8.0+ 必需，`IMPORTANCE_HIGH` 横幅通知 |
| 闹钟权限 | `SCHEDULE_EXACT_ALARM`（Android 12+ 需用户授权） |
| PendingIntent | API 23+ 必须指定 `FLAG_IMMUTABLE` 或 `FLAG_MUTABLE` |
| 覆盖机制 | 同一活动多次预定 → 相同 requestCode → 自动覆盖旧闹钟 |

---

## 八、类间依赖关系

```
EventStore ──持有──→ SteamEvent
     │                    │
     │ inMonth() 调用     │
     ↓                    ↓
CalendarHelper ←── CalendarAdapter (isEventDay 内联判断)
                         │
                         │ setData() 接收
                         ↓
                    EventStore.inMonth()
                         
EventCardAdapter ──持有──→ SteamEvent
     │
     │ 调用 rangeText() / typeText() / statusText() / isEnded() / copyText()
     ↓
   SteamEvent

NotificationReceiver ──持有──→ SteamEvent (schedule/cancel 参数)
     │
     │ 调用 startMonth / startDay / name / nameEn
     ↓
   SteamEvent

MainActivity ──使用──→ 以上所有类
```

---

## 九、注意事项

1. **跨年活动处理**：`SteamEvent.isEnded()`、`CalendarHelper.inRange()`、`EventStore.inMonth()`、`CalendarAdapter.isEventDay()` 四处均有独立的跨年逻辑，修改时需保持一致。

2. **日期编码方式**：`CalendarHelper` 和 `EventStore` 用 `month * 100 + day` 将日期编码为整数进行比较；`CalendarAdapter.isEventDay()` 用月份+天数分段比较。两种方式结果一致但实现不同。

3. **视图纯代码构建**：`CalendarAdapter` 和 `EventCardAdapter` 均不使用 XML 布局，所有 View 代码创建，修改样式时需在 Java 代码中操作。

4. **convertView 复用**：两个 Adapter 均用 `instanceof` 检查后 `removeAllViews()` 复用容器，避免类型冲突。

5. **通知时间**：`schedule()` 设定上午 9:00 触发，若当天 9:00 已过则延至次年。不会当天补发。

6. **EventStore 数据硬编码**：所有活动日期为内置静态数据，不联网更新。农历新年等浮动日期为估算值，需定期维护。

7. **圆点上限**：日历格子最多显示 3 个活动圆点，超过 3 个活动的日期只显示前 3 个的颜色。
