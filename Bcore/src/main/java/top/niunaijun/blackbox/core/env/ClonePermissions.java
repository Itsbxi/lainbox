package top.niunaijun.blackbox.core.env;

import android.content.Context;
import android.content.SharedPreferences;

import top.niunaijun.blackbox.BlackBoxCore;

/**
 * Per-clone permission toggles (Permission Manager).
 * Only an explicit toggle overrides the existing auto-grant behaviour;
 * untouched permissions keep working exactly as before.
 */
public final class ClonePermissions {
    private static final String PREFS_NAME = "lain_clone_permissions";

    public static final String[][] GROUPS = {
            {"Camera", "android.permission.CAMERA"},
            {"Microphone", "android.permission.RECORD_AUDIO"},
            {"Location", "android.permission.ACCESS_FINE_LOCATION",
                    "android.permission.ACCESS_COARSE_LOCATION",
                    "android.permission.ACCESS_BACKGROUND_LOCATION"},
            {"Contacts", "android.permission.READ_CONTACTS",
                    "android.permission.WRITE_CONTACTS",
                    "android.permission.GET_ACCOUNTS"},
            {"SMS", "android.permission.SEND_SMS",
                    "android.permission.READ_SMS",
                    "android.permission.RECEIVE_SMS"},
            {"Phone", "android.permission.CALL_PHONE",
                    "android.permission.READ_PHONE_STATE",
                    "android.permission.READ_CALL_LOG"},
            {"Storage & media", "android.permission.READ_EXTERNAL_STORAGE",
                    "android.permission.WRITE_EXTERNAL_STORAGE",
                    "android.permission.MANAGE_EXTERNAL_STORAGE",
                    "android.permission.READ_MEDIA_IMAGES",
                    "android.permission.READ_MEDIA_VIDEO",
                    "android.permission.READ_MEDIA_AUDIO",
                    "android.permission.ACCESS_MEDIA_LOCATION"},
            {"Notifications", "android.permission.POST_NOTIFICATIONS"},
            {"Calendar", "android.permission.READ_CALENDAR",
                    "android.permission.WRITE_CALENDAR"},
            {"Sensors", "android.permission.BODY_SENSORS",
                    "android.permission.ACTIVITY_RECOGNITION"},
            {"Nearby devices", "android.permission.BLUETOOTH_CONNECT",
                    "android.permission.BLUETOOTH_SCAN",
                    "android.permission.NEARBY_WIFI_DEVICES",
                    "android.permission.UWB_RANGING"},
    };

    private ClonePermissions() {
    }

    @SuppressWarnings("deprecation")
    private static SharedPreferences prefs() {
        Context context = BlackBoxCore.getContext();
        return context.getSharedPreferences(PREFS_NAME,
                Context.MODE_PRIVATE | Context.MODE_MULTI_PROCESS);
    }

    private static String key(int userId, String pkg, String permission) {
        return userId + ":" + pkg + ":" + permission;
    }

    /** Explicit toggle state, or null if the user never touched it. */
    public static Boolean explicitState(int userId, String pkg, String permission) {
        if (pkg == null || permission == null) return null;
        try {
            SharedPreferences sp = prefs();
            String k = key(userId, pkg, permission);
            if (!sp.contains(k)) return null;
            return sp.getBoolean(k, false);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void setGroup(int userId, String pkg, String[] group, boolean granted) {
        try {
            SharedPreferences.Editor e = prefs().edit();
            for (int i = 1; i < group.length; i++) {
                e.putBoolean(key(userId, pkg, group[i]), granted);
            }
            e.commit();
        } catch (Throwable ignored) {
        }
    }

    /** Toggle position to show: explicit state, else the old auto-grant default. */
    public static boolean groupShownOn(int userId, String pkg, String[] group) {
        Boolean explicit = explicitState(userId, pkg, group[1]);
        if (explicit != null) return explicit;
        return defaultOn(group[0]);
    }

    public static boolean defaultOn(String label) {
        return "Microphone".equals(label) || "Storage & media".equals(label)
                || "Notifications".equals(label) || "SMS".equals(label);
    }
}
