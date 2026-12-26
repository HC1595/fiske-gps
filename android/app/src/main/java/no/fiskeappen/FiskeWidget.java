package no.fiskeappen;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.widget.RemoteViews;

/** Widgeten. Oppdateres hver 30. min av Android, og når den endrer størrelse. */
public class FiskeWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        PendingResult pr = goAsync();
        new Thread(() -> {
            try {
                Store.refresh(c);
                for (int id : ids) draw(c, m, id);
            } finally {
                pr.finish();
            }
        }).start();
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) {
        draw(c, m, id);
    }

    static void refreshAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, FiskeWidget.class));
        new Thread(() -> {
            Store.refresh(c);
            for (int id : ids) draw(c, m, id);
        }).start();
    }

    static void draw(Context c, AppWidgetManager m, int id) {
        Bundle o = m.getAppWidgetOptions(id);
        float d = c.getResources().getDisplayMetrics().density;
        // Stående: bredden er minste bredde, høyden er største høyde.
        int wDp = Math.max(180, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320));
        // 36 dp øverst er telefonens klokke og dato.
        int hDp = Math.max(110, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 260) - 36);
        Bitmap bmp = Render.draw(c, Store.cached(c), Store.linked(c), Store.lastError(c),
                Math.round(wDp * d), Math.round(hDp * d), d);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setImageViewBitmap(R.id.img, bmp);
        Intent open = new Intent(Intent.ACTION_VIEW, Uri.parse(Store.APP_URL + (Store.linked(c) ? "#idag" : "?koble=1")), c, Launcher.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        v.setOnClickPendingIntent(R.id.open, PendingIntent.getActivity(c, 1, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(id, v);
    }
}
