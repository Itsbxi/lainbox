package top.niunaijun.blackbox.fake.service;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import android.os.PowerManager;

import java.lang.reflect.Field;

import black.android.os.BRIPowerManagerStub;
import black.android.os.BRServiceManager;
import top.niunaijun.blackbox.app.BActivityThread;
import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;
import top.niunaijun.blackbox.fake.service.base.ValueMethodProxy;


public class IPowerManagerProxy extends BinderInvocationStub {
    public IPowerManagerProxy() {
        super(BRServiceManager.get().getService(Context.POWER_SERVICE));
    }

    @Override
    protected Object getWho() {
        return BRIPowerManagerStub.get().asInterface(BRServiceManager.get().getService(Context.POWER_SERVICE));
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService(Context.POWER_SERVICE);
        // A PowerManager created before this hook was installed is cached in
        // the application ContextImpl and keeps calling the real service,
        // bypassing this proxy entirely (build-24: clones still saw battery
        // optimization as not granted). Point any cached instance at the
        // proxy so the guest check below actually applies.
        patchCachedPowerManagers(proxyInvocation);
    }

    private void patchCachedPowerManagers(Object proxyInvocation) {
        try {
            Application application = BActivityThread.getApplication();
            Context context = application;
            while (context != null) {
                patchServiceCache(context, proxyInvocation);
                Context next = context instanceof ContextWrapper
                        ? ((ContextWrapper) context).getBaseContext()
                        : null;
                context = next == context ? null : next;
            }
        } catch (Throwable ignored) {
        }
    }

    private void patchServiceCache(Context context, Object proxyInvocation) {
        try {
            Field cacheField = findField(context.getClass(), "mServiceCache");
            if (cacheField == null) {
                return;
            }
            cacheField.setAccessible(true);
            Object cache = cacheField.get(context);
            if (!(cache instanceof Object[])) {
                return;
            }
            for (Object service : (Object[]) cache) {
                if (service instanceof PowerManager) {
                    Field serviceField = findField(PowerManager.class, "mService");
                    if (serviceField != null) {
                        serviceField.setAccessible(true);
                        serviceField.set(service, proxyInvocation);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private Field findField(Class<?> clazz, String name) {
        Class<?> current = clazz;
        while (current != null) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException e) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }

    @Override
    protected void onBindMethod() {
        super.onBindMethod();
        addMethodHook(new ValueMethodProxy("acquireWakeLock", 0));
        addMethodHook(new ValueMethodProxy("acquireWakeLockWithUid", 0));
        addMethodHook(new ValueMethodProxy("releaseWakeLock", 0));
        addMethodHook(new ValueMethodProxy("updateWakeLockWorkSource", 0));
        addMethodHook(new ValueMethodProxy("isWakeLockLevelSupported", true));
        // Battery-optimization exemption is held by the host package, never
        // by a clone's virtual package, so a clone can never grant it itself
        // and must not block on an ungrantable row. Report it granted inside
        // the guest (virtual grant, like the other auto-granted permissions);
        // the real exemption for LainBox itself is granted from the welcome
        // screen / system settings, and a guest request intent is rewritten
        // to the host package in ActivityManagerCommonProxy. The previous
        // package-rewrite hook only answered with the host state, so clones
        // still showed "Request" whenever LainBox itself was not exempt yet.
        addMethodHook(new ValueMethodProxy("isIgnoringBatteryOptimizations", true));
    }
}
