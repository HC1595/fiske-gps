package no.fiskeappen;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/**
 * Innlogging og data for widgeten.
 * Fiskeappen (nettappen) gir oss et «refresh token» én gang via fiskeappen://koble.
 * Med det henter vi et kortlivet ID-token fra Google og leser widget/current i Firestore som medlem.
 * Firestore-reglene gjelder som ellers: bare de fire på medlemslista slipper inn.
 */
final class Store {
    static final String APP_URL = "https://hc1595.github.io/fiske-gps/app/";
    private static final String API_KEY = "AIzaSyAYFgAAMhJo7RXX6Cn6SEHIpIFrvPAOFgU";
    private static final String DOC = "https://firestore.googleapis.com/v1/projects/forcastingfisinhing/databases/(default)/documents/widget/current";

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("fiskeappen", Context.MODE_PRIVATE);
    }

    static boolean linked(Context c) { return prefs(c).getString("rt", null) != null; }

    static void saveToken(Context c, String rt) { prefs(c).edit().putString("rt", rt).apply(); }

    static void unlink(Context c) { prefs(c).edit().remove("rt").remove("data").apply(); }

    /** Siste data vi har (vises også uten nett). */
    static JSONObject cached(Context c) {
        try {
            String s = prefs(c).getString("data", null);
            return s == null ? null : new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    static String lastError(Context c) { return prefs(c).getString("err", null); }

    /** Henter nye data. Kjøres utenfor hovedtråden. */
    static void refresh(Context c) {
        SharedPreferences p = prefs(c);
        String rt = p.getString("rt", null);
        if (rt == null) return;
        try {
            JSONObject tok = new JSONObject(http("POST", "https://securetoken.googleapis.com/v1/token?key=" + API_KEY,
                    "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(rt, "UTF-8"), null));
            String idToken = tok.getString("id_token");
            String newRt = tok.optString("refresh_token", rt);
            if (!newRt.equals(rt)) p.edit().putString("rt", newRt).apply();
            JSONObject doc = new JSONObject(http("GET", DOC, null, idToken));
            String json = doc.getJSONObject("fields").getJSONObject("json").getString("stringValue");
            new JSONObject(json); // sjekk at det er gyldig
            p.edit().putString("data", json).putLong("fetched", System.currentTimeMillis()).remove("err").apply();
        } catch (HttpError e) {
            p.edit().putString("err", e.code == 400 || e.code == 401 ? "Logg inn på nytt: åpne appen" :
                    e.code == 403 ? "Ingen tilgang" : e.code == 404 ? "Ingen data ennå" : "Feil " + e.code).apply();
        } catch (Exception e) {
            p.edit().putString("err", "Uten nett").apply();
        }
    }

    static final class HttpError extends Exception {
        final int code;
        HttpError(int code) { super("HTTP " + code); this.code = code; }
    }

    private static String http(String method, String url, String form, String bearer) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15000);
        h.setReadTimeout(15000);
        h.setRequestMethod(method);
        if (bearer != null) h.setRequestProperty("Authorization", "Bearer " + bearer);
        if (form != null) {
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            try (OutputStream o = h.getOutputStream()) { o.write(form.getBytes("UTF-8")); }
        }
        int code = h.getResponseCode();
        if (code >= 300) throw new HttpError(code);
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toString("UTF-8");
        } finally {
            h.disconnect();
        }
    }
}
