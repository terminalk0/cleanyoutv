package com.gathin.adbar;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class MainActivity extends Activity {
    private TextView status;
    private TextView heightLabel;
    private LinearLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        int pad = dp(40);
        root.setPadding(pad, pad, pad, pad);
        setContentView(root);

        TextView title = new TextView(this);
        title.setText("Полоса рекламы");
        title.setTextColor(Color.WHITE);
        title.setTextSize(32);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView hint = new TextView(this);
        hint.setText("Закрывает низ экрана чёрной полосой только во время плеера Кинопоиска.\nВ меню и на рабочем столе не мешает.\nПульт: двойное Громкость+ — вкл., двойное Громкость− — выкл.");
        hint.setTextColor(Color.LTGRAY);
        hint.setTextSize(20);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(16), 0, dp(32));
        root.addView(hint, lp);

        status = new TextView(this);
        status.setTextColor(Color.WHITE);
        status.setTextSize(24);
        root.addView(status);

        Button toggle = makeButton(root);
        toggle.setTag("toggle");
        toggle.setOnClickListener(v -> {
            SharedPreferences p = prefs();
            boolean next = !p.getBoolean(PlayerBarService.KEY_ENABLED, true);
            p.edit().putBoolean(PlayerBarService.KEY_ENABLED, next).apply();
            sync();
        });

        heightLabel = new TextView(this);
        heightLabel.setTextColor(Color.WHITE);
        heightLabel.setTextSize(24);
        heightLabel.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(0, dp(24), 0, dp(16));
        root.addView(heightLabel, hlp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(row);

        Button minus = makeButton(row);
        minus.setText("-10 px");
        minus.setOnClickListener(v -> changeHeight(-10));

        Button plus = makeButton(row);
        plus.setText("+10 px");
        plus.setOnClickListener(v -> changeHeight(10));

        sync();
    }

    private Button makeButton(LinearLayout parent) {
        Button b = new Button(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(8), dp(8), dp(8), dp(8));
        b.setLayoutParams(lp);
        b.setTextSize(22);
        parent.addView(b);
        return b;
    }

    private void changeHeight(int delta) {
        SharedPreferences p = prefs();
        int h = Math.max(40, Math.min(300, p.getInt(PlayerBarService.KEY_HEIGHT, 150) + delta));
        p.edit().putInt(PlayerBarService.KEY_HEIGHT, h).apply();
        sync();
    }

    private void sync() {
        SharedPreferences p = prefs();
        boolean enabled = p.getBoolean(PlayerBarService.KEY_ENABLED, true);
        int height = p.getInt(PlayerBarService.KEY_HEIGHT, 150);

        for (int i = 0; i < root.getChildCount(); i++) {
            android.view.View child = root.getChildAt(i);
            if (child instanceof Button && Boolean.TRUE.equals(child.getTag())) {
                ((Button) child).setText(enabled ? "Полоса: ВКЛ (нажмите, чтобы выкл.)" : "Полоса: ВЫКЛ (нажмите, чтобы вкл.)");
            }
        }
        status.setText("Высота полосы:");
        heightLabel.setText(height + " px");
        sendBroadcast(new Intent(PlayerBarService.ACTION_UPDATE).setPackage(getPackageName()));
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PlayerBarService.PREFS, MODE_PRIVATE);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
