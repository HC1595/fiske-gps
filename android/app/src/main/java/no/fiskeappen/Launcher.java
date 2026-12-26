package no.fiskeappen;

import android.net.Uri;

import com.google.androidbrowserhelper.trusted.LauncherActivity;

/** Fiskeappen i fullskjerm. Første gang (widgeten ikke koblet) åpnes koblesiden etter innlogging. */
public class Launcher extends LauncherActivity {
    @Override
    protected Uri getLaunchingUrl() {
        Uri u = super.getLaunchingUrl();
        boolean fromLink = getIntent() != null && getIntent().getData() != null;
        if (!fromLink && !Store.linked(this)) return Uri.parse(Store.APP_URL + "?koble=1");
        return u;
    }
}
