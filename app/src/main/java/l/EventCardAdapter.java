package l;

import android.view.MotionEvent;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * 活动卡片列表适配器：深色圆角卡片，左侧色条 + 标题/英文名/时间/说明 + 右侧箭头。
 * 点击卡片通过 OnEventClickListener 回调（主界面据此跳转日历）。
 */
public class EventCardAdapter extends BaseAdapter {

    public interface OnEventClickListener {
        void onEventClick(SteamEvent event);
    }

    private final Context ctx;
    private final List<SteamEvent> events;
    private final OnEventClickListener listener;

    public EventCardAdapter(Context c, List<SteamEvent> list, OnEventClickListener l) {
        ctx = c;
        events = list;
        listener = l;
    }

    @Override public int getCount() { return events.size(); }
    @Override public Object getItem(int position) { return events.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override
    public View getView(final int position, View convertView, ViewGroup parent) {
        final SteamEvent e = events.get(position);

        LinearLayout card;
        if (convertView instanceof LinearLayout) {
            card = (LinearLayout) convertView;
            card.removeAllViews();
        } else {
            card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
        }
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(8);
        card.setLayoutParams(cardLp);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF2A475E);
        bg.setCornerRadius(dp(10));
        card.setBackground(bg);
        card.setClickable(true);
        // 单击：弹详情对话框（跳转日历 / 预定提醒）
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (listener != null) listener.onEventClick(e);
            }
        });
        // 长按：复制活动口令到剪贴板
        card.setOnLongClickListener(new View.OnLongClickListener() {
            @Override public boolean onLongClick(View v) {
                ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("steam_event", e.copyText()));
                Toast.makeText(ctx, "已复制活动口令：" + e.name, Toast.LENGTH_SHORT).show();
                return true;
            }
        });

        // 左侧色条
        View bar = new View(ctx);
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(dp(5), ViewGroup.LayoutParams.MATCH_PARENT);
        bar.setLayoutParams(barLp);
        GradientDrawable barBg = new GradientDrawable();
        barBg.setColor(e.color);
        barBg.setCornerRadius(dp(3));
        bar.setBackground(barBg);
        card.addView(bar);

        // 中间文本区
        LinearLayout textBox = new LinearLayout(ctx);
        textBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        textLp.leftMargin = dp(10);
        textBox.setLayoutParams(textLp);

        // 标题行：中文名 + 类型标签
        LinearLayout titleRow = new LinearLayout(ctx);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView name = new TextView(ctx);
        name.setText(e.name);
        name.setTextColor(e.isEnded() ? 0xFF7B8B99 : 0xFFFFFFFF);
        name.setTextSize(16);
        name.setTypeface(null, Typeface.BOLD);
        titleRow.addView(name);

        TextView typeTag = new TextView(ctx);
        typeTag.setText(" " + e.typeText() + " ");
        typeTag.setTextSize(11);
        typeTag.setTextColor(0xFF1B2838);
        LinearLayout.LayoutParams tagLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tagLp.leftMargin = dp(8);
        typeTag.setLayoutParams(tagLp);
        GradientDrawable tagBg = new GradientDrawable();
        tagBg.setColor(e.color);
        tagBg.setCornerRadius(dp(8));
        typeTag.setBackground(tagBg);
        titleRow.addView(typeTag);
        textBox.addView(titleRow);

        // 英文名
        TextView nameEn = new TextView(ctx);
        nameEn.setText(e.nameEn);
        nameEn.setTextColor(0xFF8BA3B8);
        nameEn.setTextSize(12);
        textBox.addView(nameEn);

        // 时间区间
        TextView range = new TextView(ctx);
        range.setText("时间：" + e.rangeText());
        range.setTextColor(0xFF66C0F4);
        range.setTextSize(13);
        textBox.addView(range);

        // 倒计时
        TextView countdown = new TextView(ctx);
        countdown.setText(e.countdownText());
        countdown.setTextColor(e.isEnded() ? 0xFF7B8B99 : 0xFFFFCC4D);
        countdown.setTextSize(13);
        countdown.setTypeface(null, Typeface.BOLD);
        textBox.addView(countdown);

        // 说明（最多两行）
        TextView desc = new TextView(ctx);
        desc.setText(e.desc);
        desc.setTextColor(0xFFC7D5E0);
        desc.setTextSize(12);
        desc.setMaxLines(2);
        desc.setEllipsize(TextUtils.TruncateAt.END);
        textBox.addView(desc);
        // 操作提示（不占位置的小字）
        TextView hint = new TextView(ctx);
        hint.setText("点击看详情 · 长按复制口令");
        hint.setTextColor(0xFF7B8B99);
        hint.setTextSize(10);
        hint.setPadding(0, dp(2), 0, 0);
        textBox.addView(hint);

        card.addView(textBox);

        // 右侧箭头
        TextView arrow = new TextView(ctx);
        arrow.setText("›");
        arrow.setTextColor(0xFF66C0F4);
        arrow.setTextSize(24);
        LinearLayout.LayoutParams arrowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arrowLp.leftMargin = dp(8);
        arrow.setLayoutParams(arrowLp);
        card.addView(arrow);

        bindPressAnimation(card);
        return card;
    }

    private int dp(int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    /** 卡片按压缩放动画（按下缩小，抬起/取消恢复） */
    private void bindPressAnimation(final View v) {
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().scaleX(0.95f).scaleY(0.95f).setDuration(90).start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                        break;
                }
                return false;
            }
        });
    }
}