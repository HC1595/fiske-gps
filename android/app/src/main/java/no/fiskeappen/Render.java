package no.fiskeappen;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Tegner widgeten som ett bilde med HELT gjennomsiktig bakgrunn.
 * Tekst har skygge så den kan leses over bakgrunnsbildet. Radene har fast høyde.
 */
final class Render {
    private static final int WHITE = Color.WHITE, MUTE = Color.parseColor("#D0DDE1"),
            YEL = Color.parseColor("#FFD54A"), AMB = Color.parseColor("#FFB13B"), RED = Color.parseColor("#FF6B5E");
    private static final TimeZone OSL = TimeZone.getTimeZone("Europe/Oslo");

    // Høyden widgeten er tegnet for, i dp. Er widgeten mindre, skaleres alt ned.
    private static final float DESIGN_H = 296f, DESIGN_W = 340f;

    static Bitmap draw(Context c, JSONObject data, boolean linked, String err, int W, int H, float density) {
        Bitmap b = Bitmap.createBitmap(Math.max(W, 1), Math.max(H, 1), Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b); // starter helt gjennomsiktig
        float s = density * Math.min(1f, Math.min(H / (DESIGN_H * density), W / (DESIGN_W * density)));
        float pad = 10 * s, top = 4 * s;
        if (!linked || data == null) {
            Paint p = text(18 * s, WHITE, true, s);
            cv.drawText(!linked ? "Trykk her for å koble" : "Henter værdata …", pad, top + 22 * s, p);
            Paint q = text(14 * s, MUTE, false, s);
            cv.drawText(!linked ? "widgeten til Fiskeappen" : (err != null ? err : ""), pad, top + 44 * s, q);
            return b;
        }
        long now = System.currentTimeMillis();
        float y = top;

        // ---- Øverst: neste flo/fjære (stort klokkeslett) + sjøtemp ----
        JSONArray tide = data.optJSONArray("tide");
        JSONArray next = null;
        if (tide != null) for (int i = 0; i < tide.length(); i++) {
            JSONArray e = tide.optJSONArray(i);
            if (e != null && e.optLong(0) > now) { next = e; break; }
        }
        Paint big = text(34 * s, YEL, true, s);
        String clock = next != null ? hm(next.optLong(0)) : "--:--";
        cv.drawText(clock, pad, y + 38 * s, big);
        float cw = big.measureText(clock);
        if (next != null) {
            Paint lab = text(15 * s, MUTE, true, s);
            cv.drawText(next.optInt(1) == 1 ? "neste flo" : "neste fjære", pad + cw + 8 * s, y + 18 * s, lab);
            cv.drawText(next.optInt(2) + " cm", pad + cw + 8 * s, y + 37 * s, text(15 * s, MUTE, false, s));
        }
        Paint right = text(15 * s, WHITE, true, s);
        right.setTextAlign(Paint.Align.RIGHT);
        if (!data.isNull("sea")) cv.drawText("Sjø " + num(data.optDouble("sea"), 1) + "°", W - pad, y + 18 * s, right);
        Paint small = text(12 * s, MUTE, false, s);
        small.setTextAlign(Paint.Align.RIGHT);
        String at = data.optString("at", "");
        String upd = "";
        try {
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT);
            iso.setTimeZone(TimeZone.getTimeZone("UTC"));
            upd = "oppdatert " + hm(iso.parse(at).getTime());
        } catch (Exception ignored) { }
        cv.drawText(upd, W - pad, y + 37 * s, small);
        y += 50 * s;

        // ---- Tidevannskurve: fra 3 t siden til 27 t fram ----
        float ch = 40 * s;
        if (tide != null && tide.length() >= 2) drawTide(cv, tide, now, pad, y, W - 2 * pad, ch, s);
        y += ch + 6 * s;

        // ---- De neste tre flo/fjære-tidene ----
        if (tide != null) {
            Paint t3 = text(13 * s, MUTE, false, s);
            StringBuilder sb = new StringBuilder();
            int n = 0;
            for (int i = 0; i < tide.length() && n < 3; i++) {
                JSONArray e = tide.optJSONArray(i);
                if (e == null || e.optLong(0) <= now) continue;
                if (n > 0) sb.append("   ·   ");
                sb.append(e.optInt(1) == 1 ? "Flo " : "Fjære ").append(hm(e.optLong(0))).append(" ").append(e.optInt(2));
                n++;
            }
            cv.drawText(sb.toString(), pad, y + 13 * s, t3);
        }
        y += 26 * s;

        // ---- Én linje per plass: vind (kast) + pil · bølger + periode + pil · lufttemp ----
        float xW = pad + (W - 2 * pad) * 0.33f, xB = pad + (W - 2 * pad) * 0.60f, xT = W - pad;
        Paint hd = text(12 * s, MUTE, false, s);
        cv.drawText("Sted", pad, y + 12 * s, hd);
        cv.drawText("Vind m/s (kast)", xW, y + 12 * s, hd);
        cv.drawText("Bølger", xB, y + 12 * s, hd);
        Paint hdR = text(12 * s, MUTE, false, s);
        hdR.setTextAlign(Paint.Align.RIGHT);
        cv.drawText("Luft", xT, y + 12 * s, hdR);
        y += 18 * s;

        JSONArray places = data.optJSONArray("places");
        float rowH = 30 * s;
        if (places != null) for (int i = 0; i < places.length(); i++) {
            JSONObject pl = places.optJSONObject(i);
            if (pl == null) continue;
            JSONArray h = nearest(pl.optJSONArray("h"), now);
            if (h == null) continue;
            float base = y + 20 * s;
            cv.drawText(pl.optString("n"), pad, base, text(16 * s, WHITE, true, s));
            // vind
            int ws = h.optInt(1), gust = h.optInt(2);
            int wc = (ws >= 12 || gust >= 17) ? RED : (ws > 8 || gust > 12) ? AMB : WHITE;
            Paint wp = text(16 * s, wc, true, s);
            String wt = ws + " (" + gust + ")";
            cv.drawText(wt, xW, base, wp);
            arrow(cv, xW + wp.measureText(wt) + 10 * s, base - 6 * s, h.optDouble(3), 7 * s, wc, s);
            // bølger
            if (!h.isNull(5)) {
                double hs = h.optDouble(5);
                int bc = hs >= 2.5 ? RED : hs > 1.5 ? AMB : WHITE;
                Paint bp = text(16 * s, bc, true, s);
                String bt = num(hs, 1) + " m";
                cv.drawText(bt, xB, base, bp);
                float bx = xB + bp.measureText(bt) + 5 * s;
                if (!h.isNull(6)) {
                    Paint per = text(13 * s, MUTE, false, s);
                    String pt = h.optInt(6) + " s";
                    cv.drawText(pt, bx, base, per);
                    bx += per.measureText(pt) + 10 * s;
                } else bx += 5 * s;
                if (!h.isNull(7)) arrow(cv, bx, base - 6 * s, h.optDouble(7), 7 * s, bc, s);
            } else {
                cv.drawText("–", xB, base, text(16 * s, MUTE, false, s));
            }
            // lufttemp
            Paint tp = text(16 * s, WHITE, true, s);
            tp.setTextAlign(Paint.Align.RIGHT);
            cv.drawText(Math.round(h.optDouble(4)) + "°", xT, base, tp);
            y += rowH;
        }
        return b;
    }

    /** Verdien nærmest nå (data kommer hver 3. time). */
    private static JSONArray nearest(JSONArray h, long now) {
        if (h == null) return null;
        JSONArray best = null;
        long bd = Long.MAX_VALUE;
        for (int i = 0; i < h.length(); i++) {
            JSONArray e = h.optJSONArray(i);
            if (e == null) continue;
            long dd = Math.abs(e.optLong(0) - now);
            if (dd < bd) { bd = dd; best = e; }
        }
        return best;
    }

    private static void drawTide(Canvas cv, JSONArray tide, long now, float x0, float y0, float w, float h, float s) {
        long t0 = now - 3 * 3600_000L, t1 = now + 27 * 3600_000L;
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = 0; i < tide.length(); i++) {
            double cm = tide.optJSONArray(i).optDouble(2);
            lo = Math.min(lo, cm); hi = Math.max(hi, cm);
        }
        if (hi - lo < 1) hi = lo + 1;
        Path p = new Path();
        boolean first = true;
        int steps = 120;
        for (int k = 0; k <= steps; k++) {
            long t = t0 + (t1 - t0) * k / steps;
            Double cm = cmAt(tide, t);
            if (cm == null) continue;
            float x = x0 + w * k / steps, y = (float) (y0 + h - (cm - lo) / (hi - lo) * h);
            if (first) { p.moveTo(x, y); first = false; } else p.lineTo(x, y);
        }
        Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
        sh.setStyle(Paint.Style.STROKE);
        sh.setStrokeWidth(4.5f * s);
        sh.setColor(Color.argb(110, 0, 0, 0));
        cv.drawPath(p, sh);
        Paint ln = new Paint(Paint.ANTI_ALIAS_FLAG);
        ln.setStyle(Paint.Style.STROKE);
        ln.setStrokeWidth(2.2f * s);
        ln.setColor(Color.argb(235, 255, 255, 255));
        cv.drawPath(p, ln);
        Double cmNow = cmAt(tide, now);
        if (cmNow != null) {
            float x = x0 + w * (now - t0) / (float) (t1 - t0), y = (float) (y0 + h - (cmNow - lo) / (hi - lo) * h);
            Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            dot.setColor(YEL);
            dot.setShadowLayer(3 * s, 0, 0, Color.BLACK);
            cv.drawCircle(x, y, 5 * s, dot);
        }
    }

    /** Flo/fjære mellom to hendelser følger en cosinuskurve. */
    private static Double cmAt(JSONArray tide, long t) {
        for (int i = 0; i + 1 < tide.length(); i++) {
            JSONArray a = tide.optJSONArray(i), b = tide.optJSONArray(i + 1);
            long ta = a.optLong(0), tb = b.optLong(0);
            if (t >= ta && t <= tb) {
                double f = (t - ta) / (double) (tb - ta);
                return a.optDouble(2) + (b.optDouble(2) - a.optDouble(2)) * (1 - Math.cos(Math.PI * f)) / 2;
            }
        }
        return null;
    }

    /** Pil som viser hvor vinden/bølgene går (retningen er «fra», så pila snus 180°). */
    private static void arrow(Canvas cv, float cx, float cy, double fromDeg, float r, int color, float s) {
        Path a = new Path();
        a.moveTo(0, -r);
        a.lineTo(r * 0.62f, r * 0.75f);
        a.lineTo(0, r * 0.35f);
        a.lineTo(-r * 0.62f, r * 0.75f);
        a.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        p.setShadowLayer(2.5f * s, 0, 0, Color.BLACK);
        cv.save();
        cv.translate(cx, cy);
        cv.rotate((float) (fromDeg + 180));
        cv.drawPath(a, p);
        cv.restore();
    }

    private static Paint text(float size, int color, boolean bold, float s) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setTypeface(bold ? Typeface.create("sans-serif-medium", Typeface.BOLD) : Typeface.create("sans-serif", Typeface.NORMAL));
        p.setShadowLayer(3.2f * s, 0, 0.8f * s, Color.argb(230, 0, 0, 0));
        return p;
    }

    private static String hm(long ms) {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.ROOT);
        f.setTimeZone(OSL);
        return f.format(new Date(ms));
    }

    private static String num(double v, int dec) {
        return String.format(Locale.ROOT, "%." + dec + "f", v).replace('.', ',');
    }
}
