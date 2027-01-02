package top.niunaijun.blackbox.fake.service;

import android.app.ActivityManager;
import android.os.IBinder;
import android.util.Log;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import black.android.app.BRActivityClient;
import black.android.app.BRActivityClientActivityClientControllerSingleton;
import black.android.util.BRSingleton;
import top.niunaijun.blackbox.fake.frameworks.BActivityManager;
import top.niunaijun.blackbox.fake.hook.ClassInvocationStub;
import top.niunaijun.blackbox.fake.hook.MethodHook;
import top.niunaijun.blackbox.fake.hook.ProxyMethod;
import top.niunaijun.blackbox.fake.hook.ScanClass;
import top.niunaijun.blackbox.utils.compat.TaskDescriptionCompat;


@ScanClass(ActivityManagerCommonProxy.class)
public class IActivityClientProxy extends ClassInvocationStub {
    public static final String TAG = "IActivityClientProxy";
    private final Object who;

    public IActivityClientProxy(Object who) {
        this.who = who;
    }

    @Override
    protected Object getWho() {
        if (who != null) {
            return unwrap(who);
        }
        Object instance = BRActivityClient.get().getInstance();
        Object singleton = BRActivityClient.get(instance).INTERFACE_SINGLETON();
        return unwrap(BRSingleton.get(singleton).get());
    }

    // The singleton slot holds our proxy after the first inject, and
    // HCallbackProxy may have installed a second IActivityClientProxy
    // into mKnownInstance. Never use either as the base: wrapping our
    // own proxy makes unhooked calls (getTaskForActivity) delegate to
    // themselves until StackOverflowError. Unwrap to the real
    // controller; ClassInvocationStub additionally re-installs the
    // existing proxy instead of re-wrapping on checkEnv.
    private Object unwrap(Object candidate) {
        Object current = candidate;
        for (int depth = 0; depth < 8 && current != null; depth++) {
            if (!Proxy.isProxyClass(current.getClass())) {
                return current;
            }
            InvocationHandler handler;
            try {
                handler = Proxy.getInvocationHandler(current);
            } catch (Throwable ignored) {
                return current;
            }
            if (!(handler instanceof IActivityClientProxy)) {
                return current;
            }
            Object base = ((IActivityClientProxy) handler).getBase();
            if (base == null || base == current) {
                // Own proxy with no recoverable base here; return it
                // so ClassInvocationStub's re-install guard applies.
                return current;
            }
            current = base;
        }
        return current;
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        Object instance = BRActivityClient.get().getInstance();
        Object singleton = BRActivityClient.get(instance).INTERFACE_SINGLETON();
        BRSingleton.get(singleton)._set_mInstance(proxyInvocation);
        // ActivityClient.getActivityClientController() returns
        // mKnownInstance before the singleton, and the system fills
        // it with the real controller at bind time. Replace it too,
        // or getCallingActivity()/getCallingPackage() bypass this
        // proxy and report the host ProxyActivity as the caller.
        try {
            BRActivityClientActivityClientControllerSingleton.get(singleton)
                    ._set_mKnownInstance(proxyInvocation);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public boolean isBadEnv() {
        try {
            Object controller = BRActivityClient.get().getActivityClientController();
            boolean ours = controller != null
                    && Proxy.isProxyClass(controller.getClass())
                    && Proxy.getInvocationHandler(controller) instanceof IActivityClientProxy;
            if (!ours) {
                Log.d(TAG, "isBadEnv: controller="
                        + (controller == null ? "null" : controller.getClass().getName())
                        + " is not our proxy, will re-install");
            }
            return !ours;
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Override
    public Object getProxyInvocation() {
        return super.getProxyInvocation();
    }

    @Override
    public void onlyProxy(boolean o) {
        super.onlyProxy(o);
    }

    @ProxyMethod("finishActivity")
    public static class FinishActivity extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            IBinder token = (IBinder) args[0];
            BActivityManager.get().onFinishActivity(token);
            return method.invoke(who, args);
        }
    }

    @ProxyMethod("activityResumed")
    public static class ActivityResumed extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            IBinder token = (IBinder) args[0];
            BActivityManager.get().onActivityResumed(token);
            return method.invoke(who, args);
        }
    }

    @ProxyMethod("activityDestroyed")
    public static class ActivityDestroyed extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            IBinder token = (IBinder) args[0];
            BActivityManager.get().onActivityDestroyed(token);
            return method.invoke(who, args);
        }
    }

    
    @ProxyMethod("setTaskDescription")
    public static class SetTaskDescription extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            ActivityManager.TaskDescription td = (ActivityManager.TaskDescription) args[1];
            args[1] = TaskDescriptionCompat.fix(td);
            return method.invoke(who, args);
        }
    }
}
