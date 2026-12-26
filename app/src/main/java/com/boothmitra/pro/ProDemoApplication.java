package com.boothmitra.pro;

import android.app.Application;

/** Also runs before restored activities; a launcher-only check is insufficient. */
public final class ProDemoApplication extends Application {
    @Override public void onCreate() {
        super.onCreate();
        DemoBoundary.requireIsolated(BuildConfig.DEMO_ONLY, BuildConfig.LIVE_BACKEND_ENABLED);
    }
}
