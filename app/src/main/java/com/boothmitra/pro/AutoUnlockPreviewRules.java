package com.boothmitra.pro;

/**
 * Future entry routing contract only: never authorizes a session or calls device authentication.
 * None of the current DEMO build paths can enter the automatic system prompt route.
 */
public final class AutoUnlockPreviewRules {
    private AutoUnlockPreviewRules(){}
    public static boolean shouldOfferSystemPrompt(boolean demoOnly,boolean liveEnabled,
            boolean serverSessionValid,boolean accountAndDeviceMatch,boolean optedIn,
            boolean biometricReady,boolean deviceCredentialReady,boolean accountChanged) {
        return !demoOnly && liveEnabled && serverSessionValid && accountAndDeviceMatch
                && optedIn && (biometricReady || deviceCredentialReady) && !accountChanged;
    }
}
