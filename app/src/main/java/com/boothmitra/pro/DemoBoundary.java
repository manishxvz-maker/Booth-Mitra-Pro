package com.boothmitra.pro;

/** Fail closed: this build is a demonstration, never an authenticated application. */
public final class DemoBoundary {
    private DemoBoundary() {}
    public static boolean isIsolated(boolean demoOnly, boolean liveBackendEnabled) {
        return demoOnly && !liveBackendEnabled;
    }
    public static void requireIsolated(boolean demoOnly, boolean liveBackendEnabled) {
        if (!isIsolated(demoOnly, liveBackendEnabled))
            throw new IllegalStateException("Production authentication is not implemented in this build");
    }
}
