# -*- coding: utf-8 -*-
import io

def read(p):
    with io.open(p, encoding='utf-8') as f:
        return f.read()

def write(p, s):
    with io.open(p, 'w', encoding='utf-8') as f:
        f.write(s)

def rep(s, old, new, tag):
    if old not in s:
        print('!! NOT FOUND [%s]' % tag)
        return s
    return s.replace(old, new, 1)

p1 = 'main/java/l/EventCardAdapter.java'
s = read(p1)
s = rep(s,
    '        final SteamEvent e = events.get(position);',
    '        final SteamEvent e = events.get(position);\n        final boolean ended = e.isEnded();',
    'ended-var')
s = rep(s, '        bg.setColor(0xFF2A475E);',
        '        bg.setColor(ended ? 0x002A475E : 0xFF2A475E);', 'bg')
s = rep(s, '        barBg.setColor(e.color);',
        '        barBg.setColor(ended ? dim(e.color) : e.color);', 'bar')
s = rep(s, '        name.setTextColor(e.isEnded() ? 0xFF7B8B99 : 0xFFFFFFFF);',
        '        name.setTextColor(ended ? 0x557B8B99 : 0xFFFFFFFF);', 'name')
s = rep(s, '        tagBg.setColor(e.color);',
        '        tagBg.setColor(ended ? dim(e.color) : e.color);', 'tagBg')
s = rep(s, '        nameEn.setTextColor(0xFF8BA3B8);',
        '        nameEn.setTextColor(ended ? 0x558BA3B8 : 0xFF8BA3B8);', 'nameEn')
s = rep(s, '        range.setTextColor(0xFF66C0F4);',
        '        range.setTextColor(ended ? 0x5566C0F4 : 0xFF66C0F4);', 'range')
s = rep(s, '        countdown.setTextColor(e.isEnded() ? 0xFF7B8B99 : 0xFFFFCC4D);',
        '        countdown.setTextColor(ended ? 0x557B8B99 : 0xFFFFCC4D);', 'countdown')
s = rep(s, '        desc.setTextColor(0xFFC7D5E0);',
        '        desc.setTextColor(ended ? 0x55C7D5E0 : 0xFFC7D5E0);', 'desc')
s = rep(s, '        hint.setTextColor(0xFF7B8B99);',
        '        hint.setTextColor(ended ? 0x557B8B99 : 0xFF7B8B99);', 'hint')
s = rep(s, '        arrow.setTextColor(0xFF66C0F4);',
        '        arrow.setTextColor(ended ? 0x5566C0F4 : 0xFF66C0F4);', 'arrow')
dimh = '''
    /** 已结束卡片内容淡化（约 33% 不透明度） */
    private int dim(int color) {
        return (0x55 << 24) | (color & 0xFFFFFF);
    }
'''
s = rep(s, '    private int dp(int v) {', dimh + '\n    private int dp(int v) {', 'dim-helper')
write(p1, s)
print('PATCHED', p1)

p2 = 'main/java/h/htgty386/steam/calendar/MainActivity.java'
s = read(p2)
s = rep(s,
    'import android.view.GestureDetector;',
    'import android.view.VelocityTracker;\nimport android.view.ViewConfiguration;',
    'import')
s = rep(s,
    '    private GestureDetector gestureDetector;',
    '    private float downX, downY;\n    private boolean draggingCalendar;\n    private VelocityTracker velocityTracker;',
    'fields')

lines = s.split('\n')
si = None
for i, ln in enumerate(lines):
    if '左右滑动切换月份：左滑→下一月，右滑→上一月' in ln:
        si = i; break
if si is None:
    print('!! NOT FOUND: gesture anchor')
else:
    ti = None
    for j in range(si, len(lines)):
        if 'grid.setOnTouchListener(new View.OnTouchListener()' in lines[j]:
            ti = j; break
    ei = None
    if ti is not None:
        for j in range(ti + 1, len(lines)):
            if lines[j].rstrip() == '        });':
                ei = j; break
    if ti is None or ei is None:
        print('!! NOT FOUND: setOnTouchListener block')
    else:
        nb = '''        // 日历手势：手指拖动跟手，松手后按手势速度滑出/滑入翻月
        grid.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (mAnimating) return false;
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getX();
                        downY = event.getY();
                        draggingCalendar = false;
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
                            grid.setTranslationX(dx);
                            return true;
                        }
                        return false;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (!draggingCalendar) {
                            if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
                            return false;
                        }
                        float fx = event.getX() - downX;
                        float vel = velocityTracker != null ? velocityTracker.getXVelocity() : 0;
                        if (velocityTracker != null) { velocityTracker.recycle(); velocityTracker = null; }
                        int w = grid.getWidth() > 0 ? grid.getWidth() : 1080;
                        boolean flip = Math.abs(fx) > w * 0.25f || Math.abs(vel) > 600;
                        if (event.getActionMasked() == MotionEvent.ACTION_CANCEL) flip = false;
                        if (flip && Math.abs(fx) > 20) {
                            swipeFlip(fx < 0 ? 1 : -1, vel);
                        } else {
                            grid.animate().translationX(0).setDuration(150)
                                    .setInterpolator(new DecelerateInterpolator()).start();
                        }
                        draggingCalendar = false;
                        return true;
                }
                return false;
            }
        });'''
        lines[si:ei + 1] = nb.split('\n')
        s = '\n'.join(lines)
        print('gesture block replaced')

lines = s.split('\n')
si = None
for i, ln in enumerate(lines):
    if '翻月（带左右滑出/滑入动画）' in ln:
        si = i; break
if si is None:
    print('!! NOT FOUND: changeMonth anchor')
else:
    ei = None
    for j in range(si, len(lines)):
        if lines[j].strip() == 'grid.startAnimation(out);':
            ei = j; break
    if ei is None:
        print('!! NOT FOUND: grid.startAnimation(out)')
    else:
        nb = '''    /** 翻月（带左右滑出/滑入动画）：按钮点击走默认动画 */
    private void changeMonth(final int delta) {
        if (mAnimating) return;
        swipeFlip(delta, 0);
    }

    /** 手势/按钮翻月：按手势速度决定动画时长，旧月滑出后新月滑入 */
    private void swipeFlip(final int delta, float velocityX) {
        final int dir = delta > 0 ? 1 : -1;
        final int width = grid.getWidth() > 0 ? grid.getWidth() : 1080;
        mAnimating = true;
        long dur = 250;
        if (Math.abs(velocityX) > 100) {
            dur = (long) Math.max(120, Math.min(400, 280000.0 / Math.abs(velocityX)));
        }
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
    }'''
        lines[si:ei + 2] = nb.split('\n')
        s = '\n'.join(lines)
        print('changeMonth replaced')

write(p2, s)
print('PATCHED', p2)
print('ALL DONE')
