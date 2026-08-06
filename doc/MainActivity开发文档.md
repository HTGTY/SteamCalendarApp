# MainActivity.java 开发文档

> 项目：Steam日历  
> 文件：`MainActivity.java`（约 370 行）  
> 作用：应用主界面，负责日历月历展示、手势翻页、活动详情弹窗、系统日历写入及设置页跳转。

---

## 一、类结构总览

```
MainActivity extends AppCompatActivity
├── 字段声明
├── onCreate()
├── onTouchEvent()          // 手势：DOWN / MOVE / UP(CANCEL)
├── swipeFlip()             // 翻页动画
├── goToday()               // 回到今天
├── refresh()               // 刷新年月标题 + adapter
├── showEventDialog()       // 活动详情弹窗
├── writeToCalendar()       // 写入系统日历
├── showAllEvents()         // 全年活动一览
└── showSettingsMenu()      // 跳转设置页
```

---

## 二、字段声明（约 48–63 行）

| 字段 | 类型 | 说明 |
|------|------|------|
| `year` | int | 当前显示的年份 |
| `month` | int | 当前显示的月份（0–11） |
| `downX` / `downY` | float | onTouchEvent DOWN 时的原始坐标 |
| `draggingCalendar` | boolean | 标记当前是否正在拖动日历（区分点击与拖动） |
| `mDownX` | float | 拖动起始 X 坐标 |
| `mLastDragX` | float | 上一次 MOVE 事件的 X 坐标（用于计算增量） |
| `mDragOffset` | float | 当前累计拖动偏移量（像素） |
| `velocityTracker` | VelocityTracker | 速度追踪器，用于松手时判断快速滑动翻页 |

---

## 三、onCreate()（约 65–84 行）

### 职责
初始化布局、控件引用、日历数据、事件监听。

### 主要流程
1. `setContentView` 设置主布局
2. 获取 `GridView`（月历网格）、`TextView`（年月标题）等控件引用
3. 初始化 `year` / `month` 为当前日期
4. 创建 `CalendarAdapter` 并绑定到 GridView
5. 调用 `refresh()` 填充首次数据
6. 注册 GridView 的 `OnItemClickListener`：点击日期格 → 判断该日是否有 Steam 活动 → 有则调 `showEventDialog()`
7. 初始化 `velocityTracker`（`VelocityTracker.obtain()`）

---

## 四、onTouchEvent()（约 85–140 行）

### 概述
重写 Activity 的 `onTouchEvent`，实现月历的左右滑动翻页手势，包含跟手拖动、阻尼效果、松手翻页/回弹判断。

### 4.1 ACTION_DOWN（约 85–97 行）

```
触发时机：手指触碰屏幕
操作：
  - 记录 downX / downY
  - mDownX = event.getX()
  - mLastDragX = mDownX
  - mDragOffset = 0
  - draggingCalendar = true
  - velocityTracker.clear()
```

**关键点：** 每次 DOWN 都重置拖动状态，确保新一轮手势从零开始。

### 4.2 ACTION_MOVE（约 96–117 行）

```
触发时机：手指移动
操作：
  1. 计算本次增量：dx = event.getX() - mLastDragX
  2. 阻尼处理：dx *= 0.6
  3. 累加偏移：mDragOffset += dx
  4. 更新视图：grid.setTranslationX(mDragOffset)
  5. mLastDragX = event.getX()
  6. velocityTracker.addMovement(event)
```

**阻尼系数 0.6：** 拖动距离只有手指移动的 60%，营造"有阻力"的手感，避免过于灵敏。

### 4.3 ACTION_UP / ACTION_CANCEL（约 119–140 行）

```
触发时机：手指抬起或被系统取消
操作：
  1. draggingCalendar = false
  2. velocityTracker.computeCurrentVelocity(1000)
  3. 获取 X 轴速度：velocityX = velocityTracker.getXVelocity()
  4. 翻页判定（满足任一条件即翻页）：
     - |mDragOffset| > 屏幕宽度 * 0.3  （位移超过 30%）
     - |velocityX| > 800               （快速滑动）
  5. 翻页方向：
     - mDragOffset > 0 → 向右滑 → 上一月
     - mDragOffset < 0 → 向左滑 → 下一月
  6. 满足翻页条件 → 调用 swipeFlip(direction)
  7. 不满足 → 回弹动画（setTranslationX 归零）
```

**翻页阈值说明：**

| 条件 | 阈值 | 含义 |
|------|------|------|
| 位移 | 屏幕宽度 × 30% | 慢速拖动时需拖过三分之一才翻页 |
| 速度 | 800 px/s | 快速轻扫即可翻页，无需拖够距离 |

---

## 五、swipeFlip()（约 198–224 行）

### 职责
执行翻页动画：旧月份滑出屏幕 + 新月份从对侧滑入。

### 动画流程
```
1. 标记 mAnimating = true（防止动画期间重复触发）
2. 计算目标偏移：屏幕宽度（旧月完全滑出）
3. 动画属性：ObjectAnimator 或 ValueAnimator
   - 插值器：DecelerateInterpolator（先快后慢，自然减速）
   - Duration：约 250–300ms
4. 动画过程中：
   - 旧月 grid.setTranslationX(0 → ±width)
   - 新月 grid.setTranslationX(∓width → 0)
5. 动画结束 AnimatorListener.onAnimationEnd：
   - 更新 year / month（翻月/翻年边界处理）
   - 调用 refresh() 刷新数据
   - grid.setTranslationX(0)  // 复位
   - mDragOffset = 0
   - mAnimating = false
```

**边界处理：**
- 12月 → 下一月：year++，month = 0
- 1月 → 上一月：year--，month = 11

---

## 六、goToday()（约 226–235 行）

### 职责
快速回到当前真实日期所在的月份。

### 流程
```
1. 获取系统当前 Calendar 实例
2. year  = cal.get(Calendar.YEAR)
3. month = cal.get(Calendar.MONTH)
4. refresh()
5. Toast 提示"已回到今天"
```

---

## 七、refresh()（约 237–239 行）

### 职责
刷新界面显示，根据当前 `year` / `month` 重新生成日历数据并更新标题。

### 流程
```
1. 更新标题 TextView：yyyy年 mm月
2. 重新计算该月第一天是星期几
3. 重新计算该月天数（含闰年二月处理）
4. 更新 CalendarAdapter 的数据列表（前导空格 + 日期数字）
5. adapter.notifyDataSetChanged()
```

---

## 八、showEventDialog(SteamEvent e)（约 240–285 行）

### 职责
点击活动日期后，弹出详情对话框，展示活动信息并提供操作按钮。

### 对话框内容
| 区域 | 内容 |
|------|------|
| 标题 | 活动中文名（e.name） |
| 正文 | 活动英文名、日期范围（e.rangeText()）、活动类型（e.typeText()） |
| 按钮1 | 「写入日历」→ 调用 `writeToCalendar(e)` |
| 按钮2 | 「知道了」→ 关闭对话框 |

**调用时机：** GridView 的 OnItemClickListener 中，检测到点击日期有对应 SteamEvent 时触发。

---

## 九、writeToCalendar(SteamEvent e)（约 286–350 行）

### 职责
通过 Android 系统日历 API 将 Steam 活动写入用户日历，方便设置提醒。

### 实现细节

#### 9.1 查询可写日历
```
ContentResolver.query(
    CalendarContract.Calendars.CONTENT_URI,
    projection,
    CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL + " >= " + CAL_ACCESS_CONTRIBUTOR,
    ...
)
```
- 只查询用户有写入权限的日历
- 找不到可写日历 → Toast 提示"未找到可写入的日历"并返回

#### 9.2 构建事件 ContentValues
```
- CalendarContract.Events.CALENDAR_ID  → 查到的日历 ID
- CalendarContract.Events.TITLE        → 活动名称
- CalendarContract.Events.DESCRIPTION  → 活动描述
- CalendarContract.Events.DTSTART      → 活动开始时间（毫秒）
- CalendarContract.Events.DTEND        → 活动结束时间（毫秒）
- CalendarContract.Events.EVENT_TIMEZONE → 时区（TimeZone.getDefault().getID()）
```

#### 9.3 年份处理
- 如果活动月份已过（小于当前月），开始时间设为下一年
- 否则设为今年

#### 9.4 插入事件
```
Uri uri = cr.insert(CalendarContract.Events.CONTENT_URI, values);
if (uri != null) → Toast "已写入日历"
else             → Toast "写入失败"
```

#### 9.5 所需权限
```xml
<uses-permission android:name="android.permission.READ_CALENDAR" />
<uses-permission android:name="android.permission.WRITE_CALENDAR" />
```
运行时需动态申请 `WRITE_CALENDAR` 权限。

---

## 十、showAllEvents()（约 352–365 行）

### 职责
展示全年所有 Steam 固定活动的列表，方便用户总览。

### 实现流程
```
1. StringBuilder sb = new StringBuilder()
2. 遍历 EventStore.all()：
   - sb.append(e.name).append(" (").append(e.nameEn).append(")\n")
   - sb.append("  ").append(e.rangeText()).append("  [").append(e.typeText()).append("]\n\n")
3. 追加免责声明："「预计」日期每年浮动，具体以 Steam 官方公告为准。"
4. AlertDialog：
   - 标题："全年固定活动一览"
   - 消息：sb.toString().trim()
   - 主题：R.style.Theme_SteamAlertDialog
   - 按钮："知道了" → null（仅关闭）
```

---

## 十一、showSettingsMenu()（约 367–370 行）

### 职责
跳转到应用设置页面。

### 实现
```java
private void showSettingsMenu() {
    startActivity(new Intent(this, SettingsActivity.class));
}
```

---

## 十二、手势交互流程图

```
用户触摸
    │
    ▼
ACTION_DOWN ──→ 记录起点，重置状态
    │
    ▼
ACTION_MOVE ──→ 0.6 阻尼跟手，setTranslationX
    │              velocityTracker 收集运动
    ▼
ACTION_UP ────→ 计算速度 + 位移
    │
    ├── 位移 > 30% 宽度 ──┐
    │                      ├──→ 翻页 → swipeFlip()
    ├── 速度 > 800 px/s ──┘
    │
    └── 否则 ──→ 回弹动画 → setTranslationX(0)
```

---

## 十三、依赖与外部类

| 类/组件 | 作用 |
|---------|------|
| `CalendarAdapter` | GridView 适配器，负责渲染日历网格 |
| `EventStore` | 活动数据仓库，`all()` 返回全部 SteamEvent |
| `SteamEvent` | 活动数据模型，含 name/nameEn/rangeText()/typeText() |
| `SettingsActivity` | 设置页 Activity |
| `R.style.Theme_SteamAlertDialog` | 对话框主题样式 |

---

## 十四、注意事项

1. **线程安全**：所有 UI 操作在主线程执行，无异步任务
2. **动画冲突**：`mAnimating` 标志防止翻页动画期间重复触发
3. **点击与拖动区分**：`draggingCalendar` 用于区分用户是点击日期格还是拖动翻页
4. **闰年处理**：`refresh()` 中二月天数需根据 year 判断（366 天年 → 29 天）
5. **日历权限**：`writeToCalendar()` 调用前需确保已动态申请 `WRITE_CALENDAR` 权限
6. **年份边界**：翻页至 12月→1月 或 1月→12月 时需同步更新 year

---

*文档生成日期：基于源码阅读整理*
