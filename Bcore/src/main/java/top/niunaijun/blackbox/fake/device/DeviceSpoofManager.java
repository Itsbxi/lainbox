package top.niunaijun.blackbox.fake.device;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;
import android.telephony.TelephonyManager;

import java.util.Locale;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.core.NativeCore;
import top.niunaijun.blackbox.utils.Md5Utils;
import top.niunaijun.blackbox.utils.Slog;

public final class DeviceSpoofManager {
    private static final String TAG = "DeviceSpoofManager";
    private static final String PREFS_NAME = "DeviceSpoofProfiles";

    private static final String KEY_MANUFACTURER = "manufacturer_";
    private static final String KEY_MODEL = "model_";
    private static final String KEY_BRAND = "brand_";
    private static final String KEY_DEVICE = "device_";
    private static final String KEY_PRODUCT = "product_";
    private static final String KEY_FINGERPRINT = "fingerprint_";
    private static final String KEY_SERIAL = "serial_";
    private static final String KEY_ANDROID_ID = "android_id_";
    private static final String KEY_SIM_ENABLED = "sim_enabled_";
    private static final String KEY_COUNTRY_PRESET = "country_preset_";
    private static final String KEY_SIM_COUNTRY_ISO = "sim_country_iso_";
    private static final String KEY_NETWORK_COUNTRY_ISO = "network_country_iso_";
    private static final String KEY_OPERATOR_CODE = "operator_code_";
    private static final String KEY_CARRIER_NAME = "carrier_name_";
    private static final String KEY_SIM_STATE = "sim_state_";
    private static final String KEY_IMSI = "imsi_";
    private static final String KEY_ICCID = "iccid_";
    private static final String KEY_PHONE_NUMBER = "phone_number_";

    private DeviceSpoofManager() {
    }

    @SuppressWarnings("deprecation")
    private static SharedPreferences prefs() {
        return BlackBoxCore.getContext()
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE | Context.MODE_MULTI_PROCESS);
    }

    public static DeviceSpoofProfile getProfile(int userId) {
        DeviceSpoofProfile defaults = getDefaultProfile(userId);
        SharedPreferences prefs = prefs();
        return new DeviceSpoofProfile(
                valueOrDefault(prefs.getString(KEY_MANUFACTURER + userId, null), defaults.manufacturer),
                valueOrDefault(prefs.getString(KEY_BRAND + userId, null), defaults.brand),
                valueOrDefault(prefs.getString(KEY_MODEL + userId, null), defaults.model),
                valueOrDefault(prefs.getString(KEY_DEVICE + userId, null), defaults.device),
                valueOrDefault(prefs.getString(KEY_PRODUCT + userId, null), defaults.product),
                valueOrDefault(prefs.getString(KEY_FINGERPRINT + userId, null), defaults.fingerprint),
                valueOrDefault(prefs.getString(KEY_SERIAL + userId, null), defaults.serial),
                valueOrDefault(prefs.getString(KEY_ANDROID_ID + userId, null), defaults.androidId),
                prefs.getBoolean(KEY_SIM_ENABLED + userId, defaults.simSpoofingEnabled),
                valueOrDefault(prefs.getString(KEY_COUNTRY_PRESET + userId, null), defaults.countryPreset),
                valueOrDefault(prefs.getString(KEY_SIM_COUNTRY_ISO + userId, null), defaults.simCountryIso),
                valueOrDefault(prefs.getString(KEY_NETWORK_COUNTRY_ISO + userId, null), defaults.networkCountryIso),
                valueOrDefault(prefs.getString(KEY_OPERATOR_CODE + userId, null), defaults.operatorCode),
                valueOrDefault(prefs.getString(KEY_CARRIER_NAME + userId, null), defaults.carrierName),
                prefs.getInt(KEY_SIM_STATE + userId, defaults.simState),
                valueOrDefault(prefs.getString(KEY_IMSI + userId, null), defaults.imsi),
                valueOrDefault(prefs.getString(KEY_ICCID + userId, null), defaults.iccid),
                valueOrDefault(prefs.getString(KEY_PHONE_NUMBER + userId, null), defaults.phoneNumber)
        );
    }

    public static DeviceSpoofProfile getDefaultProfile(int userId) {
        return new DeviceSpoofProfile(
                "Google",
                "google",
                "Pixel 6",
                "oriole",
                "oriole",
                "google/oriole/oriole:12/SP1A.210812.015/7679548:user/release-keys",
                "1A2B3C4D5E6F",
                stableAndroidId("bbb_default_" + userId),
                false,
                "us",
                "us",
                "us",
                "310260",
                "T-Mobile",
                TelephonyManager.SIM_STATE_READY,
                "310260123456789",
                "8901310260000000001",
                "+12025550143"
        );
    }

    // Device presets shown in Device Spoofing. Codes are stable ids;
    // labels are what the spinner shows, in the same order.
    public static final String[] DEVICE_PRESET_CODES = {
            "pixel_10_pro_xl", "pixel_10_pro", "pixel_10", "pixel_10_pro_fold",
            "pixel_9_pro_xl", "pixel_9_pro", "pixel_9", "pixel_8_pro",
            "samsung_s26_plus"
    };
    public static final String[] DEVICE_PRESET_LABELS = {
            "Pixel 10 Pro XL", "Pixel 10 Pro", "Pixel 10", "Pixel 10 Pro Fold",
            "Pixel 9 Pro XL", "Pixel 9 Pro", "Pixel 9", "Pixel 8 Pro",
            "Samsung Galaxy S26+"
    };

    private static final class DevicePreset {
        final String manufacturer, brand, model, device, fingerprint, serial;
        DevicePreset(String manufacturer, String brand, String model, String device,
                     String fingerprint, String serial) {
            this.manufacturer = manufacturer; this.brand = brand; this.model = model;
            this.device = device; this.fingerprint = fingerprint; this.serial = serial;
        }
        static DevicePreset forCode(String code) {
            if (TextUtils.isEmpty(code)) return null;
            switch (code) {
                case "pixel_10_pro_xl":
                    return new DevicePreset("Google", "google", "Pixel 10 Pro XL", "mustang",
                            "google/mustang/mustang:16/BD3A.250721.001/13692509:user/release-keys", "5C1AXLZQK4");
                case "pixel_10_pro":
                    return new DevicePreset("Google", "google", "Pixel 10 Pro", "blazer",
                            "google/blazer/blazer:16/BD3A.250721.001/13692509:user/release-keys", "5C1AXLZQK5");
                case "pixel_10":
                    return new DevicePreset("Google", "google", "Pixel 10", "frankel",
                            "google/frankel/frankel:16/BD3A.250721.001/13692509:user/release-keys", "5C1AXLZQK6");
                case "pixel_10_pro_fold":
                    return new DevicePreset("Google", "google", "Pixel 10 Pro Fold", "rango",
                            "google/rango/rango:16/BD3A.250808.001/13769863:user/release-keys", "5C1AXLZQK7");
                case "pixel_9_pro_xl":
                    return new DevicePreset("Google", "google", "Pixel 9 Pro XL", "komodo",
                            "google/komodo/komodo:15/AP3A.240905.015/12271377:user/release-keys", "4C1AXLZQK4");
                case "pixel_9_pro":
                    return new DevicePreset("Google", "google", "Pixel 9 Pro", "caiman",
                            "google/caiman/caiman:15/AP3A.240905.015/12271377:user/release-keys", "4C1AXLZQK5");
                case "pixel_9":
                    return new DevicePreset("Google", "google", "Pixel 9", "tokay",
                            "google/tokay/tokay:15/AP3A.240905.015/12271377:user/release-keys", "4C1AXLZQK6");
                case "pixel_8_pro":
                    return new DevicePreset("Google", "google", "Pixel 8 Pro", "husky",
                            "google/husky/husky:14/UQ1A.231205.015/11084887:user/release-keys", "3C1AXLZQK4");
                case "samsung_s26_plus":
                    return new DevicePreset("Samsung", "samsung", "Galaxy S26+", "s26plus",
                            "samsung/s26plus/s26plus:16/BBX1.260329.001/S26PLUS:user/release-keys", "S26PBBX260329");
                default:
                    return null;
            }
        }
    }

    public static DeviceSpoofProfile getDevicePreset(int userId, String code) {
        DevicePreset preset = DevicePreset.forCode(code);
        if (preset == null) {
            return getProfile(userId);
        }
        DeviceSpoofProfile current = getProfile(userId);
        return new DeviceSpoofProfile(
                preset.manufacturer, preset.brand, preset.model, preset.device, preset.device,
                preset.fingerprint, preset.serial,
                stableAndroidId("bbb_" + code + "_" + userId),
                current.simSpoofingEnabled, current.countryPreset, current.simCountryIso,
                current.networkCountryIso, current.operatorCode, current.carrierName,
                current.simState, current.imsi, current.iccid, current.phoneNumber);
    }

    /**
     * Saves a preset exactly as defined (real codename/fingerprint).
     * Going through saveUserProfile instead would slugify the model
     * ("Pixel 10 Pro XL" -> "pixel10proxl") and lose mustang etc.
     */
    public static boolean saveDevicePreset(int userId, String code) {
        DevicePreset preset = DevicePreset.forCode(code);
        if (preset == null) {
            return false;
        }
        DeviceSpoofProfile profile = getDevicePreset(userId, code);
        return prefs().edit()
                .putString(KEY_MANUFACTURER + userId, profile.manufacturer)
                .putString(KEY_BRAND + userId, profile.brand)
                .putString(KEY_MODEL + userId, profile.model)
                .putString(KEY_DEVICE + userId, profile.device)
                .putString(KEY_PRODUCT + userId, profile.product)
                .putString(KEY_FINGERPRINT + userId, profile.fingerprint)
                .putString(KEY_SERIAL + userId, profile.serial)
                .putString(KEY_ANDROID_ID + userId, profile.androidId)
                .commit();
    }

    public static DeviceSpoofProfile getSamsungPreset(int userId) {
        return getDevicePreset(userId, "samsung_s26_plus");
    }

    public static boolean saveUserProfile(int userId, String manufacturer, String model, String androidId) {
        DeviceSpoofProfile profile = buildCustomProfile(userId, manufacturer, model, androidId);
        return prefs().edit()
                .putString(KEY_MANUFACTURER + userId, profile.manufacturer)
                .putString(KEY_BRAND + userId, profile.brand)
                .putString(KEY_MODEL + userId, profile.model)
                .putString(KEY_DEVICE + userId, profile.device)
                .putString(KEY_PRODUCT + userId, profile.product)
                .putString(KEY_FINGERPRINT + userId, profile.fingerprint)
                .putString(KEY_SERIAL + userId, profile.serial)
                .putString(KEY_ANDROID_ID + userId, profile.androidId)
                .commit();
    }

    public static boolean saveSimSpoofingProfile(
            int userId,
            boolean enabled,
            String countryPreset,
            String simCountryIso,
            String networkCountryIso,
            String operatorCode,
            String carrierName,
            String imsi,
            String iccid,
            String phoneNumber
    ) {
        return prefs().edit()
                .putBoolean(KEY_SIM_ENABLED + userId, enabled)
                .putString(KEY_COUNTRY_PRESET + userId, valueOrDefault(countryPreset, "custom"))
                .putString(KEY_SIM_COUNTRY_ISO + userId, valueOrDefault(simCountryIso, "us"))
                .putString(KEY_NETWORK_COUNTRY_ISO + userId, valueOrDefault(networkCountryIso, "us"))
                .putString(KEY_OPERATOR_CODE + userId, valueOrDefault(operatorCode, "310260"))
                .putString(KEY_CARRIER_NAME + userId, valueOrDefault(carrierName, "T-Mobile"))
                .putInt(KEY_SIM_STATE + userId, TelephonyManager.SIM_STATE_READY)
                .putString(KEY_IMSI + userId, valueOrDefault(imsi, "310260123456789"))
                .putString(KEY_ICCID + userId, valueOrDefault(iccid, "8901310260000000001"))
                .putString(KEY_PHONE_NUMBER + userId, valueOrDefault(phoneNumber, "+12025550143"))
                .commit();
    }

    public static DeviceSpoofProfile getCountryPreset(int userId, String countryPreset) {
        DeviceSpoofProfile current = getProfile(userId);
        CountryPreset preset = CountryPreset.forCode(countryPreset);
        if (preset == null) {
            return copyWithCountryPreset(current, "custom");
        }
        return new DeviceSpoofProfile(
                current.manufacturer,
                current.brand,
                current.model,
                current.device,
                current.product,
                current.fingerprint,
                current.serial,
                current.androidId,
                current.simSpoofingEnabled,
                preset.code,
                preset.countryIso,
                preset.countryIso,
                preset.operatorCode,
                preset.carrierName,
                TelephonyManager.SIM_STATE_READY,
                preset.imsi,
                preset.iccid,
                preset.phoneNumber
        );
    }

    public static DeviceSpoofProfile getProfileForCurrentUser() {
        int userId;
        try {
            userId = BActivityThread.getUserId();
        } catch (Throwable e) {
            userId = 0;
        }
        return getProfile(userId);
    }

    public static void resetToDefaults(int userId) {
        NetworkSpoofManager.resetToDefaults(userId);
        prefs().edit()
                .remove(KEY_MANUFACTURER + userId)
                .remove(KEY_BRAND + userId)
                .remove(KEY_MODEL + userId)
                .remove(KEY_DEVICE + userId)
                .remove(KEY_PRODUCT + userId)
                .remove(KEY_FINGERPRINT + userId)
                .remove(KEY_SERIAL + userId)
                .remove(KEY_ANDROID_ID + userId)
                .remove(KEY_SIM_ENABLED + userId)
                .remove(KEY_COUNTRY_PRESET + userId)
                .remove(KEY_SIM_COUNTRY_ISO + userId)
                .remove(KEY_NETWORK_COUNTRY_ISO + userId)
                .remove(KEY_OPERATOR_CODE + userId)
                .remove(KEY_CARRIER_NAME + userId)
                .remove(KEY_SIM_STATE + userId)
                .remove(KEY_IMSI + userId)
                .remove(KEY_ICCID + userId)
                .remove(KEY_PHONE_NUMBER + userId)
                .commit();
    }

    public static void applyToCurrentProcess(int userId) {
        try {
            DeviceSpoofProfile profile = getProfile(userId);
            DeviceBuildSpoofer.apply(profile);
            NativeCore.setDeviceSpoof(
                    profile.manufacturer,
                    profile.brand,
                    profile.model,
                    profile.device,
                    profile.product,
                    profile.fingerprint,
                    profile.serial
            );
            NetworkSpoofManager.applyToCurrentProcess(userId);
            Slog.d(TAG, "Applied device spoof for user " + userId + ": " + profile.manufacturer + " " + profile.model);
        } catch (Throwable e) {
            Slog.w(TAG, "Failed to apply device spoof for user " + userId + ": " + e.getMessage());
        }
    }

    public static String getAndroidIdForCurrentUser() {
        int userId;
        try {
            userId = BActivityThread.getUserId();
        } catch (Throwable e) {
            userId = 0;
        }
        return getProfile(userId).androidId;
    }

    public static boolean isValidAndroidId(String value) {
        return !TextUtils.isEmpty(value) && value.matches("(?i)[0-9a-f]{16}");
    }

    private static DeviceSpoofProfile buildCustomProfile(int userId, String manufacturer, String model, String androidId) {
        DeviceSpoofProfile current = getProfile(userId);
        String safeManufacturer = normalizeManufacturer(manufacturer);
        String safeBrand = normalizeBrand(safeManufacturer);
        String safeModel = normalizeModel(model);
        String safeDevice = slugify(safeModel);
        String safeProduct = safeDevice;
        String safeFingerprint = safeBrand + "/" + safeProduct + "/" + safeDevice + ":16/BBX1.260329.001/BBB001:user/release-keys";
        String safeSerial = stableSerial(safeManufacturer + "_" + safeModel + "_" + userId);
        String safeAndroidId = normalizeAndroidId(androidId, "bbb_custom_" + userId + "_" + safeDevice);
        return new DeviceSpoofProfile(
                safeManufacturer,
                safeBrand,
                safeModel,
                safeDevice,
                safeProduct,
                safeFingerprint,
                safeSerial,
                safeAndroidId,
                current.simSpoofingEnabled,
                current.countryPreset,
                current.simCountryIso,
                current.networkCountryIso,
                current.operatorCode,
                current.carrierName,
                current.simState,
                current.imsi,
                current.iccid,
                current.phoneNumber
        );
    }

    private static DeviceSpoofProfile copyWithCountryPreset(DeviceSpoofProfile profile, String countryPreset) {
        return new DeviceSpoofProfile(
                profile.manufacturer,
                profile.brand,
                profile.model,
                profile.device,
                profile.product,
                profile.fingerprint,
                profile.serial,
                profile.androidId,
                profile.simSpoofingEnabled,
                countryPreset,
                profile.simCountryIso,
                profile.networkCountryIso,
                profile.operatorCode,
                profile.carrierName,
                profile.simState,
                profile.imsi,
                profile.iccid,
                profile.phoneNumber
        );
    }

    private static final class CountryPreset {
        final String code;
        final String countryIso;
        final String operatorCode;
        final String carrierName;
        final String imsi;
        final String iccid;
        final String phoneNumber;

        CountryPreset(String code, String countryIso, String operatorCode, String carrierName, String imsi, String iccid, String phoneNumber) {
            this.code = code;
            this.countryIso = countryIso;
            this.operatorCode = operatorCode;
            this.carrierName = carrierName;
            this.imsi = imsi;
            this.iccid = iccid;
            this.phoneNumber = phoneNumber;
        }

        static CountryPreset forCode(String code) {
            if (TextUtils.isEmpty(code)) {
                return null;
            }
            switch (code) {
                case "us":
                    return new CountryPreset("us", "us", "310260", "T-Mobile", "310260123456789", "8901310260000000001", "+12025550143");
                case "gb":
                    return new CountryPreset("gb", "gb", "23430", "EE", "234301234567890", "8944234300000000001", "+447700900123");
                case "de":
                    return new CountryPreset("de", "de", "26201", "Telekom.de", "262011234567890", "8949262010000000001", "+4915112345678");
                case "fr":
                    return new CountryPreset("fr", "fr", "20801", "Orange", "208011234567890", "8933208010000000001", "+33612345678");
                case "ca":
                    return new CountryPreset("ca", "ca", "302720", "Rogers", "302720123456789", "8901302720000000001", "+12045550143");
                case "au":
                    return new CountryPreset("au", "au", "50501", "Telstra", "505011234567890", "8961505010000000001", "+61491570156");
                case "jp":
                    return new CountryPreset("jp", "jp", "44010", "NTT DOCOMO", "440101234567890", "8949440100000000001", "+819012345678");
                case "ae":
                    return new CountryPreset("ae", "ae", "42402", "Etisalat", "424021234567890", "8997142402000000001", "+971501234567");
                default:
                    return null;
            }
        }
    }

    private static String normalizeManufacturer(String manufacturer) {
        if (TextUtils.isEmpty(manufacturer)) {
            return "Google";
        }
        String trimmed = manufacturer.trim();
        if (trimmed.length() == 1) {
            return trimmed.toUpperCase(Locale.US);
        }
        return trimmed.substring(0, 1).toUpperCase(Locale.US) + trimmed.substring(1);
    }

    private static String normalizeBrand(String manufacturer) {
        return slugify(manufacturer);
    }

    private static String normalizeModel(String model) {
        if (TextUtils.isEmpty(model)) {
            return "Pixel 6";
        }
        return model.trim();
    }

    private static String normalizeAndroidId(String androidId, String seed) {
        if (!TextUtils.isEmpty(androidId)) {
            String normalized = androidId.trim().toLowerCase(Locale.US);
            if (isValidAndroidId(normalized)) {
                return normalized;
            }
        }
        return stableAndroidId(seed);
    }

    private static String stableAndroidId(String seed) {
        String hash = Md5Utils.md5(seed);
        if (TextUtils.isEmpty(hash)) {
            return "0f0f0f0f0f0f0f0f";
        }
        String normalized = hash.toLowerCase(Locale.US);
        return normalized.length() >= 16 ? normalized.substring(0, 16) : String.format(Locale.US, "%1$-16s", normalized).replace(' ', '0');
    }

    private static String stableSerial(String seed) {
        String hash = Md5Utils.md5(seed);
        if (TextUtils.isEmpty(hash)) {
            return "BBB000000000";
        }
        String normalized = hash.toUpperCase(Locale.US);
        return normalized.length() >= 12 ? normalized.substring(0, 12) : String.format(Locale.US, "%1$-12s", normalized).replace(' ', '0');
    }

    private static String valueOrDefault(String value, String fallback) {
        return TextUtils.isEmpty(value) ? fallback : value;
    }

    private static String slugify(String input) {
        if (TextUtils.isEmpty(input)) {
            return "device";
        }
        String normalized = input.toLowerCase(Locale.US).replaceAll("[^a-z0-9]+", "");
        return TextUtils.isEmpty(normalized) ? "device" : normalized;
    }
}
