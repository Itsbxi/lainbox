package top.niunaijun.blackbox.proxy;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.proxy.record.ProxyPendingRecord;
import top.niunaijun.blackbox.utils.IntentSanitizer;
import top.niunaijun.blackbox.utils.Slog;


public class ProxyPendingActivity extends Activity {
    public static final String TAG = "ProxyPendingActivity";
    private static final int REQUEST_FORWARD = 0xB001;
    private static final String STATE_FORWARDED = "lainbox_pending_forwarded";
    private boolean forwarded;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null && savedInstanceState.getBoolean(STATE_FORWARDED)) {
            // Recreated while the forwarded activity is still running;
            // do not launch the target a second time, wait for its result.
            forwarded = true;
            return;
        }
        ProxyPendingRecord pendingActivityRecord = ProxyPendingRecord.create(getIntent());
        Slog.d(TAG, "ProxyPendingActivity: " + pendingActivityRecord);
        if (pendingActivityRecord.mTarget == null) {
            finish();
            return;
        }
        // This trampoline must stay alive and relay the result. Callers
        // such as Credential Manager launch the PendingIntent with
        // startIntentSenderForResult: finishing here immediately queues
        // RESULT_CANCELED for the caller, and launching the target in a
        // new task drops its result, so a successful microG sign-in was
        // reported to the app as "activity is cancelled by the user".
        // Forward for result instead and relay in onActivityResult.
        pendingActivityRecord.mTarget.setExtrasClassLoader(BlackBoxCore.getApplication().getClassLoader());
        IntentSanitizer.restoreSanitizedClassExtras(pendingActivityRecord.mTarget, BActivityThread.getApplication().getClassLoader());
        forwarded = true;
        try {
            startActivityForResult(pendingActivityRecord.mTarget, REQUEST_FORWARD);
        } catch (RuntimeException e) {
            // Android 17 intent-redirect hardening: target was unparceled
            // without a creator token. Retry with a freshly built intent.
            Slog.w(TAG, "ProxyPendingActivity retry with fresh intent: " + e.getMessage());
            try {
                Intent fresh = new Intent(pendingActivityRecord.mTarget.getAction());
                fresh.setDataAndType(pendingActivityRecord.mTarget.getData(),
                        pendingActivityRecord.mTarget.getType());
                fresh.setPackage(pendingActivityRecord.mTarget.getPackage());
                fresh.setComponent(pendingActivityRecord.mTarget.getComponent());
                fresh.setFlags(pendingActivityRecord.mTarget.getFlags());
                if (pendingActivityRecord.mTarget.getExtras() != null) {
                    fresh.putExtras(pendingActivityRecord.mTarget.getExtras());
                }
                startActivityForResult(fresh, REQUEST_FORWARD);
            } catch (RuntimeException ignored) {
                finish();
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean(STATE_FORWARDED, forwarded);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_FORWARD) {
            return;
        }
        Slog.d(TAG, "ProxyPendingActivity relay resultCode=" + resultCode
                + " hasData=" + (data != null));
        setResult(resultCode, data);
        finish();
    }

    public static class P0 extends ProxyPendingActivity {

    }

    public static class P1 extends ProxyPendingActivity {

    }

    public static class P2 extends ProxyPendingActivity {

    }

    public static class P3 extends ProxyPendingActivity {

    }

    public static class P4 extends ProxyPendingActivity {

    }

    public static class P5 extends ProxyPendingActivity {

    }

    public static class P6 extends ProxyPendingActivity {

    }

    public static class P7 extends ProxyPendingActivity {

    }

    public static class P8 extends ProxyPendingActivity {

    }

    public static class P9 extends ProxyPendingActivity {

    }

    public static class P10 extends ProxyPendingActivity {

    }

    public static class P11 extends ProxyPendingActivity {

    }

    public static class P12 extends ProxyPendingActivity {

    }

    public static class P13 extends ProxyPendingActivity {

    }

    public static class P14 extends ProxyPendingActivity {

    }

    public static class P15 extends ProxyPendingActivity {

    }

    public static class P16 extends ProxyPendingActivity {

    }

    public static class P17 extends ProxyPendingActivity {

    }

    public static class P18 extends ProxyPendingActivity {

    }

    public static class P19 extends ProxyPendingActivity {

    }

    public static class P20 extends ProxyPendingActivity {

    }

    public static class P21 extends ProxyPendingActivity {

    }

    public static class P22 extends ProxyPendingActivity {

    }

    public static class P23 extends ProxyPendingActivity {

    }

    public static class P24 extends ProxyPendingActivity {

    }

    public static class P25 extends ProxyPendingActivity {

    }

    public static class P26 extends ProxyPendingActivity {

    }

    public static class P27 extends ProxyPendingActivity {

    }

    public static class P28 extends ProxyPendingActivity {

    }

    public static class P29 extends ProxyPendingActivity {

    }

    public static class P30 extends ProxyPendingActivity {

    }

    public static class P31 extends ProxyPendingActivity {

    }

    public static class P32 extends ProxyPendingActivity {

    }

    public static class P33 extends ProxyPendingActivity {

    }

    public static class P34 extends ProxyPendingActivity {

    }

    public static class P35 extends ProxyPendingActivity {

    }

    public static class P36 extends ProxyPendingActivity {

    }

    public static class P37 extends ProxyPendingActivity {

    }

    public static class P38 extends ProxyPendingActivity {

    }

    public static class P39 extends ProxyPendingActivity {

    }

    public static class P40 extends ProxyPendingActivity {

    }

    public static class P41 extends ProxyPendingActivity {

    }

    public static class P42 extends ProxyPendingActivity {

    }

    public static class P43 extends ProxyPendingActivity {

    }

    public static class P44 extends ProxyPendingActivity {

    }

    public static class P45 extends ProxyPendingActivity {

    }

    public static class P46 extends ProxyPendingActivity {

    }

    public static class P47 extends ProxyPendingActivity {

    }

    public static class P48 extends ProxyPendingActivity {

    }

    public static class P49 extends ProxyPendingActivity {

    }
}
