package top.niunaijun.blackbox.utils.compat;

import android.os.Build;

public class BuildCompat {

    public static int getPreviewSDKInt() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                return Build.VERSION.PREVIEW_SDK_INT;
            } catch (Throwable e) {
                
            }
        }
        return 0;
    }

    
    // NOTE: these were off by one (isU() true on API 33, isTiramisu()
    // true on API 32). On Android 13 that ran Android-14 code paths, e.g.
    // forcing RECEIVER_NOT_EXPORTED in registerReceiverWithFeature where
    // the export-flag requirement does not exist yet. U = API 34,
    // Tiramisu = API 33.
    public static boolean isU() {
        return Build.VERSION.SDK_INT >= 34 || (Build.VERSION.SDK_INT >= 33 && Build.VERSION.PREVIEW_SDK_INT == 1);
    }

    // ---- Android version detection + adaptive paths ----
    //
    // The app detects the Android version it is running on here,
    // in one place, and each subsystem asks in plain terms which
    // path it needs (needsLaunchIntentFallback(),
    // hasStrictPackageUidChecks(), ...) instead of scattering raw
    // SDK_INT magic numbers. When a future Android release changes
    // behaviour again, the threshold moves here only.
    //
    // Profiles: LEGACY = Android 11 and older (SDK <= 30),
    // MODERN = Android 12-16 (SDK 31-36), STRICT = Android 17+
    // (SDK >= 37), where the system validates things it used to
    // let through and the adaptive fallbacks switch on.

    public enum Profile {
        LEGACY,
        MODERN,
        STRICT
    }

    public static final int SDK_ANDROID_12 = 31;
    public static final int SDK_ANDROID_13 = 33;
    public static final int SDK_ANDROID_14 = 34;
    public static final int SDK_ANDROID_15 = 35;
    public static final int SDK_ANDROID_16 = 36;
    public static final int SDK_ANDROID_17 = 37;

    /** Raw SDK level of the device, e.g. 37 on Android 17. */
    public static int sdk() {
        return Build.VERSION.SDK_INT;
    }

    public static boolean isAtLeast(int sdkLevel) {
        return sdk() >= sdkLevel
                || (sdk() == sdkLevel - 1 && getPreviewSDKInt() == 1);
    }

    /** Android 15 (SDK 35) or newer. */
    public static boolean isV() {
        return isAtLeast(SDK_ANDROID_15);
    }

    /** Android 16 (SDK 36) or newer. */
    public static boolean isAndroid16() {
        return isAtLeast(SDK_ANDROID_16);
    }

    /** Android 17 (SDK 37) or newer. */
    public static boolean isAndroid17() {
        return isAtLeast(SDK_ANDROID_17);
    }

    /** Which behaviour profile this device needs. */
    public static Profile profile() {
        if (isAndroid17()) {
            return Profile.STRICT;
        }
        if (isAtLeast(SDK_ANDROID_12)) {
            return Profile.MODERN;
        }
        return Profile.LEGACY;
    }

    /**
     * Human-readable version for logs, e.g. "Android 17 (SDK 37,
     * profile STRICT)", so a send-logs archive shows exactly
     * which path the app took on that phone.
     */
    public static String describe() {
        return "Android " + releaseName()
                + " (SDK " + sdk() + ", profile " + profile() + ")";
    }

    private static String releaseName() {
        switch (sdk()) {
            case 29:
                return "10";
            case 30:
                return "11";
            case 31:
            case 32:
                return "12";
            case SDK_ANDROID_13:
                return "13";
            case SDK_ANDROID_14:
                return "14";
            case SDK_ANDROID_15:
                return "15";
            case SDK_ANDROID_16:
                return "16";
            case SDK_ANDROID_17:
                return "17";
            default:
                String release = Build.VERSION.RELEASE;
                return release != null && !release.isEmpty()
                        ? release : "unknown";
        }
    }

    /**
     * Android 17: the virtual component resolver can return no
     * MAIN/LAUNCHER activity for some guests (Brave/Vivaldi on a
     * motorola edge 60 fusion), so launching must fall back to
     * the real package's launch component / the virtual activity
     * list instead of failing with "Launched Failed".
     */
    public static boolean needsLaunchIntentFallback() {
        return isAndroid17();
    }

    /**
     * Android 17: system services validate that a package
     * argument belongs to the calling UID (Wi-Fi
     * getConnectionInfo threw "Package com.expressvpn.vpn does
     * not belong to 10958" and crash-looped the guest). Callers
     * present the host package and never let that check crash
     * guest startup.
     */
    public static boolean hasStrictPackageUidChecks() {
        return isAndroid17();
    }

    /**
     * Android 17: intent-redirect hardening rejects a
     * re-dispatched intent with no creator token (market:// VIEW
     * to Play Store crashed ProxyPendingActivity). Callers retry
     * once with a freshly built intent instead of propagating.
     */
    public static boolean hasIntentRedirectHardening() {
        return isAndroid17();
    }


    public static boolean isTiramisu() {
        return Build.VERSION.SDK_INT >= 33 || (Build.VERSION.SDK_INT >= 32 && Build.VERSION.PREVIEW_SDK_INT == 1);
    }

    
    public static boolean isS() {
        return Build.VERSION.SDK_INT >= 31 || (Build.VERSION.SDK_INT >= 30 && Build.VERSION.PREVIEW_SDK_INT == 1);
    }

    
    public static boolean isR() {
        return Build.VERSION.SDK_INT >= 30 || (Build.VERSION.SDK_INT >= 29 && Build.VERSION.PREVIEW_SDK_INT == 1);
    }

    
    public static boolean isQ() {
        return Build.VERSION.SDK_INT >= 29 || (Build.VERSION.SDK_INT >= 28 && Build.VERSION.PREVIEW_SDK_INT == 1);
    }

    
    public static boolean isPie() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P || (Build.VERSION.SDK_INT >= 27 && Build.VERSION.PREVIEW_SDK_INT == 1);
    }

    
    public static boolean isOreo() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O || (Build.VERSION.SDK_INT >= 25 && Build.VERSION.PREVIEW_SDK_INT == 1);
    }

    
    public static boolean isN_MR1() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1 || (Build.VERSION.SDK_INT >= 24 && Build.VERSION.PREVIEW_SDK_INT == 1);
    }

    
    public static boolean isN() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.N || (Build.VERSION.SDK_INT >= 23 && Build.VERSION.PREVIEW_SDK_INT == 1);
    }

    
    public static boolean isM() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.M;
    }

    
    public static boolean isL() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP;
    }

    public static boolean isSamsung() {
        return "samsung".equalsIgnoreCase(Build.BRAND) || "samsung".equalsIgnoreCase(Build.MANUFACTURER);
    }

    public static boolean isEMUI() {
        if (Build.DISPLAY.toUpperCase().startsWith("EMUI")) {
            return true;
        }
        String property = SystemPropertiesCompat.get("ro.build.version.emui");
        return property != null && property.contains("EmotionUI");
    }

    public static boolean isMIUI() {
        return SystemPropertiesCompat.getInt("ro.miui.ui.version.code", 0) > 0;
    }

    public static boolean isFlyme() {
        return Build.DISPLAY.toLowerCase().contains("flyme");
    }

    public static boolean isColorOS() {
        return SystemPropertiesCompat.isExist("ro.build.version.opporom")
                || SystemPropertiesCompat.isExist("ro.rom.different.version");
    }

    public static boolean is360UI() {
        String property = SystemPropertiesCompat.get("ro.build.uiversion");
        return property != null && property.toUpperCase().contains("360UI");
    }

    public static boolean isLetv() {
        return Build.MANUFACTURER.equalsIgnoreCase("Letv");
    }

    public static boolean isVivo() {
        return SystemPropertiesCompat.isExist("ro.vivo.os.build.display.id");
    }


    private static ROMType sRomType;

    public static ROMType getROMType() {
        if (sRomType == null) {
            if (isEMUI()) {
                sRomType = ROMType.EMUI;
            } else if (isMIUI()) {
                sRomType = ROMType.MIUI;
            } else if (isFlyme()) {
                sRomType = ROMType.FLYME;
            } else if (isColorOS()) {
                sRomType = ROMType.COLOR_OS;
            } else if (is360UI()) {
                sRomType = ROMType._360;
            } else if (isLetv()) {
                sRomType = ROMType.LETV;
            } else if (isVivo()) {
                sRomType = ROMType.VIVO;
            } else if (isSamsung()) {
                sRomType = ROMType.SAMSUNG;
            } else {
                sRomType = ROMType.OTHER;
            }
        }
        return sRomType;
    }

    public enum ROMType {
        EMUI,
        MIUI,
        FLYME,
        COLOR_OS,
        LETV,
        VIVO,
        _360,
        SAMSUNG,
        OTHER
    }
}