package top.niunaijun.blackbox.core;

import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.core.env.BEnvironment;
import top.niunaijun.blackbox.entity.pm.InstallResult;
import top.niunaijun.blackbox.utils.Slog;


public class GmsCore {
    private static final String TAG = "GmsCore";

    private static final HashSet<String> GOOGLE_APP = new HashSet<>();
    private static final HashSet<String> GOOGLE_SERVICE = new HashSet<>();
    public static final String GMS_PKG = "com.google.android.gms";
    public static final String GSF_PKG = "com.google.android.gsf";
    public static final String VENDING_PKG = "com.android.vending";

    static {
        GOOGLE_APP.add(VENDING_PKG);
        GOOGLE_APP.add("com.google.android.play.games");
        GOOGLE_APP.add("com.google.android.wearable.app");
        GOOGLE_APP.add("com.google.android.wearable.app.cn");

        
        GOOGLE_SERVICE.add(GMS_PKG);
        GOOGLE_SERVICE.add(GSF_PKG);
        GOOGLE_SERVICE.add("com.google.android.gsf.login");
        GOOGLE_SERVICE.add("com.google.android.backuptransport");
        GOOGLE_SERVICE.add("com.google.android.backup");
        GOOGLE_SERVICE.add("com.google.android.configupdater");
        GOOGLE_SERVICE.add("com.google.android.syncadapters.contacts");
        GOOGLE_SERVICE.add("com.google.android.feedback");
        GOOGLE_SERVICE.add("com.google.android.onetimeinitializer");
        GOOGLE_SERVICE.add("com.google.android.partnersetup");
        GOOGLE_SERVICE.add("com.google.android.setupwizard");
        GOOGLE_SERVICE.add("com.google.android.syncadapters.calendar");
    }

    public static boolean isGoogleService(String packageName) {
        return GOOGLE_SERVICE.contains(packageName);
    }

    public static boolean isGoogleAppOrService(String str) {
        return GOOGLE_APP.contains(str) || GOOGLE_SERVICE.contains(str);
    }

    /**
     * Install each Google package independently. Only Play services itself
     * (GMS_PKG) is essential: a missing optional package (not present on
     * this device, e.g. an OEM without it, or a split-only dynamite module
     * such as com.google.android.gms.dynamite_cronetdynamite, which is a
     * split of GMS rather than an installed package) or a failed optional
     * install is logged and skipped, never aborting or rolling back the
     * whole GMS install. Base + whatever splits the host install carries
     * are cloned per package.
     */
    private static InstallResult installPackages(Set<String> list, int userId) {
        BlackBoxCore blackBoxCore = BlackBoxCore.get();
        // Deterministic order, core first, so a failure is attributable.
        List<String> ordered = new ArrayList<>(list);
        Collections.sort(ordered);
        ordered.remove(GMS_PKG);
        ordered.remove(GSF_PKG);
        ordered.remove(VENDING_PKG);
        ordered.add(0, VENDING_PKG);
        ordered.add(0, GSF_PKG);
        ordered.add(0, GMS_PKG);

        List<String> skipped = new ArrayList<>();
        for (String packageName : ordered) {
            if (!list.contains(packageName)) {
                continue;
            }
            if (blackBoxCore.isInstalled(packageName, userId)) {
                continue;
            }
            try {
                BlackBoxCore.getContext().getPackageManager().getApplicationInfo(packageName, 0);
            } catch (PackageManager.NameNotFoundException e) {
                Slog.w(TAG, "GMS: skipping " + packageName
                        + " (not installed on this device / split-only package)");
                if (GMS_PKG.equals(packageName)) {
                    return new InstallResult().installError(packageName,
                            "Google Play services (" + GMS_PKG
                                    + ") is not installed on this device");
                }
                skipped.add(packageName);
                continue;
            } catch (Throwable t) {
                Slog.w(TAG, "GMS: host lookup failed for " + packageName, t);
                if (GMS_PKG.equals(packageName)) {
                    return new InstallResult().installError(packageName,
                            "Google Play services lookup failed: " + t.getMessage());
                }
                skipped.add(packageName);
                continue;
            }
            InstallResult installResult;
            try {
                installResult = blackBoxCore.installPackageAsUser(packageName, userId);
            } catch (Throwable t) {
                Slog.e(TAG, "GMS: install threw for " + packageName, t);
                installResult = new InstallResult().installError(packageName,
                        t.getClass().getSimpleName() + ": " + t.getMessage());
            }
            if (installResult == null || !installResult.success) {
                String msg = installResult == null ? "no result" : installResult.msg;
                Slog.w(TAG, "GMS: install failed for " + packageName + ": " + msg);
                if (GMS_PKG.equals(packageName)) {
                    return installResult != null ? installResult
                            : new InstallResult().installError(packageName, msg);
                }
                skipped.add(packageName + " (" + msg + ")");
            }
        }
        InstallResult result = new InstallResult();
        if (!skipped.isEmpty()) {
            result.msg = "Skipped optional Google packages: "
                    + String.join(", ", skipped);
            Slog.w(TAG, "GMS: " + result.msg);
        }
        return result;
    }

    private static void uninstallPackages(Set<String> list, int userId) {
        BlackBoxCore blackBoxCore = BlackBoxCore.get();
        for (String packageName : list) {
            blackBoxCore.uninstallPackageAsUser(packageName, userId);
        }
    }

    // ---- microG mode -------------------------------------------------
    // Per-user marker: when present, this virtual user's Google packages
    // are microG (downloaded latest official release, installed from
    // file) instead of clones of the host's real Google packages.
    // Guests then resolve GMS/Play Store to the virtual microG packages
    // and IPackageManagerProxy spoofs the Google signing certificate
    // inside the sandbox (FakeGApps-style), so apps believe microG is
    // Google Play services. Real host GMS is never delegated to.
    private static java.io.File microGMarker(int userId) {
        return new java.io.File(BEnvironment.getUserDir(userId), "microg_mode");
    }

    /** Google's public Android signing certificate (same one
     *  FakeGApps/microG use, as in the plugin-32 fork), so signature
     *  spoofing also works with no real host GMS to borrow it from. */
    public static final String GOOGLE_SIGNATURE_HEX = "308204433082032ba003020102020900c2e08746644a308d300d06092a864886f70d01010405003074310b3009060355040613025553311330110603550408130a43616c69666f726e6961311630140603550407130d4d6f756e7461696e205669657731143012060355040a130b476f6f676c6520496e632e3110300e060355040b1307416e64726f69643110300e06035504031307416e64726f6964301e170d3038303832313233313333345a170d3336303130373233313333345a3074310b3009060355040613025553311330110603550408130a43616c69666f726e6961311630140603550407130d4d6f756e7461696e205669657731143012060355040a130b476f6f676c6520496e632e3110300e060355040b1307416e64726f69643110300e06035504031307416e64726f696430820120300d06092a864886f70d01010105000382010d00308201080282010100ab562e00d83ba208ae0a966f124e29da11f2ab56d08f58e2cca91303e9b754d372f640a71b1dcb130967624e4656a7776a92193db2e5bfb724a91e77188b0e6a47a43b33d9609b77183145ccdf7b2e586674c9e1565b1f4c6a5955bff251a63dabf9c55c27222252e875e4f8154a645f897168c0b1bfc612eabf785769bb34aa7984dc7e2ea2764cae8307d8c17154d7ee5f64a51a44a602c249054157dc02cd5f5c0e55fbef8519fbe327f0b1511692c5a06f19d18385f5c4dbc2d6b93f68cc2979c70e18ab93866b3bd5db8999552a0e3b4c99df58fb918bedc182ba35e003c1b4b10dd244a8ee24fffd333872ab5221985edab0fc0d0b145b6aa192858e79020103a381d93081d6301d0603551d0e04160414c77d8cc2211756259a7fd382df6be398e4d786a53081a60603551d2304819e30819b8014c77d8cc2211756259a7fd382df6be398e4d786a5a178a4763074310b3009060355040613025553311330110603550408130a43616c69666f726e6961311630140603550407130d4d6f756e7461696e205669657731143012060355040a130b476f6f676c6520496e632e3110300e060355040b1307416e64726f69643110300e06035504031307416e64726f6964820900c2e08746644a308d300c0603551d13040530030101ff300d06092a864886f70d010104050003820101006dd252ceef85302c360aaace939bcff2cca904bb5d7a1661f8ae46b2994204d0ff4a68c7ed1a531ec4595a623ce60763b167297a7ae35712c407f208f0cb109429124d7b106219c084ca3eb3f9ad5fb871ef92269a8be28bf16d44c8d9a08e6cb2f005bb3fe2cb96447e868e731076ad45b33f6009ea19c161e62641aa99271dfd5228c5c587875ddb7f452758d661f6cc0cccb7352e424cc4365c523532f7325137593c4ae341f4db41edda0d0b1071a7c440f0fe9ea01cb627ca674369d084bd2fd911ff06cdbf2cfa10dc0f893ae35762919048c7efc64c7144178342f70581c9de573af55b390dd7fdb9418631895d5f759f30112687ff621410c069308a";

    public static boolean isMicroGPackage(String packageName) {
        return GMS_PKG.equals(packageName)
                || GSF_PKG.equals(packageName)
                || VENDING_PKG.equals(packageName);
    }

    /** True when the guest GMS signing certificate is not Google's
     *  (i.e. it is microG, not a clone of real GMS). Fork method:
     *  detection by signature, not only by our marker file, so a
     *  manually installed microG is recognised too. */
    private static final java.util.concurrent.ConcurrentHashMap<Integer, long[]>
            MICROG_SIG_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    public static boolean isMicroGInstalled(int userId) {
        long[] cached = MICROG_SIG_CACHE.get(userId);
        if (cached != null && System.currentTimeMillis() - cached[0] < 10_000) {
            return cached[1] == 1;
        }
        boolean result = isMicroGInstalledUncached(userId);
        MICROG_SIG_CACHE.put(userId,
                new long[]{System.currentTimeMillis(), result ? 1 : 0});
        return result;
    }

    private static boolean isMicroGInstalledUncached(int userId) {
        try {
            if (!BlackBoxCore.get().isInstalled(GMS_PKG, userId)) return false;
            PackageInfo guest = BlackBoxCore.getBPackageManager()
                    .getPackageInfo(GMS_PKG,
                            PackageManager.GET_SIGNING_CERTIFICATES, userId);
            if (guest == null || guest.signingInfo == null) return false;
            android.content.pm.Signature[] g =
                    guest.signingInfo.getApkContentsSigners();
            if (g == null || g.length == 0) return false;
            return !g[0].equals(new android.content.pm.Signature(GOOGLE_SIGNATURE_HEX));
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isMicroGMode(int userId) {
        try { if (microGMarker(userId).exists()) return true; }
        catch (Throwable ignored) {}
        return isMicroGInstalled(userId);
    }

    public static void setMicroGMode(int userId, boolean on) {
        MICROG_SIG_CACHE.remove(userId);
        try {
            java.io.File marker = microGMarker(userId);
            if (on) {
                java.io.File parent = marker.getParentFile();
                if (parent != null) parent.mkdirs();
                if (!marker.exists()) marker.createNewFile();
            } else if (marker.exists()) {
                marker.delete();
            }
        } catch (Throwable t) {
            Slog.w(TAG, "setMicroGMode failed: " + t);
        }
    }

    /**
     * Install microG Services + Companion APK files into this virtual
     * user as com.google.android.gms / com.android.vending, replacing
     * any real Google clones. Marker is set only on success.
     */
    public static InstallResult installMicroG(int userId, java.io.File gmsApk,
                                              java.io.File vendingApk) {
        return installMicroG(userId, gmsApk, vendingApk, null);
    }

    public static InstallResult installMicroG(int userId, java.io.File gmsApk,
                                              java.io.File vendingApk,
                                              java.io.File gsfApk) {
        BlackBoxCore core = BlackBoxCore.get();
        uninstallGApps(userId);
        InstallResult gms = core.installPackageAsUser(gmsApk, userId);
        if (gms == null || !gms.success) {
            setMicroGMode(userId, false);
            return gms != null ? gms
                    : new InstallResult().installError(GMS_PKG, "microG install failed");
        }
        String note = "";
        if (vendingApk != null) {
            InstallResult vending = core.installPackageAsUser(vendingApk, userId);
            if (vending == null || !vending.success) {
                note = "microG Companion (Play Store) install failed: "
                        + (vending == null ? "no result" : vending.msg);
                Slog.w(TAG, note);
            }
        }
        if (gsfApk != null) {
            InstallResult gsf = core.installPackageAsUser(gsfApk, userId);
            if (gsf == null || !gsf.success) {
                String gsfNote = "microG GSF install failed: "
                        + (gsf == null ? "no result" : gsf.msg);
                Slog.w(TAG, gsfNote);
                note = note.isEmpty() ? gsfNote : note + "; " + gsfNote;
            }
        }
        setMicroGMode(userId, true);
        InstallResult result = new InstallResult();
        result.msg = note;
        Slog.i(TAG, "microG mode enabled for user " + userId);
        return result;
    }

    public static InstallResult installGApps(int userId) {
        setMicroGMode(userId, false);
        Set<String> googleApps = new HashSet<>();

        googleApps.addAll(GOOGLE_SERVICE);
        googleApps.addAll(GOOGLE_APP);

        InstallResult installResult = installPackages(googleApps, userId);
        if (!installResult.success) {
            // Only the essential Play services package can fail the whole
            // install; optional packages were already skipped individually.
            uninstallGApps(userId);
            return installResult;
        }
        return installResult;
    }

    public static void uninstallGApps(int userId) {
        setMicroGMode(userId, false);
        uninstallPackages(GOOGLE_SERVICE, userId);
        uninstallPackages(GOOGLE_APP, userId);
    }

    public static boolean hasGmsTraces(int userId) {
        BlackBoxCore blackBoxCore = BlackBoxCore.get();

        Set<String> known = new HashSet<>();
        known.addAll(GOOGLE_SERVICE);
        known.addAll(GOOGLE_APP);

        for (String pkg : known) {
            try {
                if (blackBoxCore.isInstalled(pkg, userId)) {
                    return true;
                }
            } catch (Throwable ignored) {
            }
        }

        try {
            List<PackageInfo> installed = blackBoxCore.getInstalledPackages(0, userId);
            for (PackageInfo pi : installed) {
                if (pi == null || pi.packageName == null) {
                    continue;
                }
                String pkg = pi.packageName;
                if (VENDING_PKG.equals(pkg) || pkg.startsWith("com.google.android.")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }

        return false;
    }

    /**
     * Best-effort cleanup: clears package data and uninstalls known Google packages
     * for the given virtual user. Intended for "wipe" UX.
     */
    public static void wipeGApps(int userId) {
        BlackBoxCore blackBoxCore = BlackBoxCore.get();

        Set<String> toRemove = new HashSet<>();
        toRemove.addAll(GOOGLE_SERVICE);
        toRemove.addAll(GOOGLE_APP);

        try {
            List<PackageInfo> installed = blackBoxCore.getInstalledPackages(0, userId);
            for (PackageInfo pi : installed) {
                if (pi == null || pi.packageName == null) {
                    continue;
                }
                String pkg = pi.packageName;
                if (VENDING_PKG.equals(pkg) || pkg.startsWith("com.google.android.")) {
                    toRemove.add(pkg);
                }
            }
        } catch (Throwable ignored) {
        }

        for (String pkg : toRemove) {
            try {
                blackBoxCore.clearPackage(pkg, userId);
            } catch (Throwable ignored) {
            }
        }

        for (String pkg : toRemove) {
            try {
                blackBoxCore.uninstallPackageAsUser(pkg, userId);
            } catch (Throwable ignored) {
            }
        }
    }

    public static void remove(String packageName) {
        GOOGLE_SERVICE.remove(packageName);
        GOOGLE_APP.remove(packageName);
    }


    public static boolean isSupportGms() {
        try {
            BlackBoxCore.getPackageManager().getPackageInfo(GMS_PKG, 0);
            return true;
        } catch (PackageManager.NameNotFoundException ignored) {
        }
        return false;
    }

    public static boolean isInstalledGoogleService(int userId) {
        return BlackBoxCore.get().isInstalled(GMS_PKG, userId);
    }
}