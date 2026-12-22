package no.fiskeappen;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Appikonet. Er widgeten koblet, åpnes Fiskeappen rett. Ellers vises én knapp: «Koble widgeten».
 * Fiskeappen sender oss tilbake hit med fiskeappen://koble?rt=… etter innlogging.
 */
public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        handle(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        handle(i);
    }

    private void handle(Intent i) {
        Uri u = i == null ? null : i.getData();
        if (u != null && "fiskeappen".equals(u.getScheme()) && "koble".equals(u.getHost())) {
            String rt = u.getQueryParameter("rt");
            if (rt != null && rt.length() > 20) {
                Store.saveToken(this, rt);
                FiskeWidget.refreshAll(this);
                show("Widgeten er koblet ✓", "Legg den på startskjermen: hold fingeren på en tom plass → Widgets → Fiskeappen.", true);
                return;
            }
        }
        if (Store.linked(this)) {
            openApp("");
            finish();
        } else {
            show("Fiskeappen", "Trykk på knappen og logg inn med Google, så får widgeten værdata.", false);
        }
    }

    private void openApp(String extra) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Store.APP_URL + extra)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) { }
    }

    private void show(String title, String text, boolean done) {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(Color.parseColor("#071a21"));
        int p = (int) (24 * d);
        l.setPadding(p, p, p, p);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(Color.WHITE);
        t.setTextSize(28);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        l.addView(t);
        TextView m = new TextView(this);
        m.setText(text);
        m.setTextColor(Color.parseColor("#9db2b8"));
        m.setTextSize(17);
        m.setGravity(Gravity.CENTER);
        m.setPadding(0, (int) (12 * d), 0, (int) (24 * d));
        l.addView(m);
        Button btn = new Button(this);
        btn.setText(done ? "Åpne Fiskeappen" : "Koble widgeten");
        btn.setTextSize(18);
        btn.setAllCaps(false);
        btn.setTextColor(Color.WHITE);
        btn.setBackgroundColor(Color.parseColor("#ff5a1f"));
        btn.setPadding(p, p / 2, p, p / 2);
        btn.setOnClickListener(v -> {
            openApp(done ? "" : "?koble=1");
            if (done) finish();
        });
        l.addView(btn);
        setContentView(l);
    }
}
