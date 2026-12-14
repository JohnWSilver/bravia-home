package com.local.bravialauncher;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

public class AllAppsActivity extends Activity {
  static final int COLS = 6;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    int sw = getResources().getDisplayMetrics().widthPixels;
    int margin = Ui.dp(this, 48), gap = Ui.dp(this, 18);
    int w = (sw - 2 * margin - (COLS - 1) * gap) / COLS;
    int h = w * 9 / 16;

    ScrollView sv = new ScrollView(this);
    sv.setBackground(Ui.background());
    sv.setVerticalScrollBarEnabled(false);
    sv.setClipChildren(false);
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setClipChildren(false);
    col.setClipToPadding(false);
    col.setPadding(margin, Ui.dp(this, 32), margin, Ui.dp(this, 40));
    sv.addView(col);

    TextView title = Ui.text(this, "All apps", 30, Ui.TEXT, true);
    col.addView(title);

    List<Ui.App> apps = Ui.allApps(this);
    LinearLayout row = null;
    View first = null;
    for (int i = 0; i < apps.size(); i++) {
      if (i % COLS == 0) {
        row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
        rp.topMargin = Ui.dp(this, i == 0 ? 24 : 14);
        col.addView(row, rp);
      }
      final Ui.App a = apps.get(i);
      View v = Ui.card(this, a.banner, a.icon, a.label, null, w, h, () -> Ui.launch(this, a));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
      if (i % COLS != 0) lp.leftMargin = gap;
      row.addView(v, lp);
      if (first == null) first = v;
    }
    setContentView(sv);
    if (first != null) first.requestFocus();
  }
}
