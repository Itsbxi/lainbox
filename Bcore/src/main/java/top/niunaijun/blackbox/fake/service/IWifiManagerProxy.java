package top.niunaijun.blackbox.fake.service;

import android.content.Context;
import android.net.DhcpInfo;
import android.net.wifi.WifiInfo;
import android.util.Log;

import java.lang.reflect.Method;

import black.android.net.wifi.BRIWifiManagerStub;
import black.android.net.wifi.BRWifiInfo;
import black.android.net.wifi.BRWifiSsid;
import black.android.os.BRServiceManager;
import top.niunaijun.blackbox.fake.hook.BinderInvocationStub;
import top.niunaijun.blackbox.fake.hook.MethodHook;
import top.niunaijun.blackbox.fake.device.NetworkSpoofManager;
import top.niunaijun.blackbox.fake.hook.ProxyMethod;
import top.niunaijun.blackbox.utils.compat.BuildCompat;
import top.niunaijun.blackbox.utils.MethodParameterUtils;


public class IWifiManagerProxy extends BinderInvocationStub {
    public static final String TAG = "IWifiManagerProxy";

    public IWifiManagerProxy() {
        super(BRServiceManager.get().getService(Context.WIFI_SERVICE));
    }

    @Override
    protected Object getWho() {
        return BRIWifiManagerStub.get().asInterface(BRServiceManager.get().getService(Context.WIFI_SERVICE));
    }

    @Override
    protected void inject(Object baseInvocation, Object proxyInvocation) {
        replaceSystemService(Context.WIFI_SERVICE);
    }

    @Override
    public boolean isBadEnv() {
        return false;
    }

    @ProxyMethod("getConnectionInfo")
    public static class GetConnectionInfo extends MethodHook {
        
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            // Adaptive per Android version: on versions with strict
            // package/UID checks (Android 17+) the guest package is
            // rejected, so present the host package; rewriting is
            // harmless on older versions too. Either way the check
            // must never crash guest startup, hence the fake info.
            MethodParameterUtils.replaceAllAppPkg(args);
            WifiInfo wifiInfo;
            try {
                wifiInfo = (WifiInfo) method.invoke(who, args);
            } catch (Throwable t) {
                if (BuildCompat.hasStrictPackageUidChecks()) {
                    Log.w(TAG, "getConnectionInfo rejected on "
                            + BuildCompat.describe()
                            + ", returning fake WifiInfo", t);
                }
                wifiInfo = fakeWifiInfo();
            }
            if (wifiInfo == null) {
                wifiInfo = fakeWifiInfo();
            }
            BRWifiInfo.get(wifiInfo)._set_mBSSID("ac:62:5a:82:65:c4");
            BRWifiInfo.get(wifiInfo)._set_mMacAddress("ac:62:5a:82:65:c4");
            BRWifiInfo.get(wifiInfo)._set_mWifiSsid(BRWifiSsid.get().createFromAsciiEncoded("BlackBox_Wifi"));
            NetworkSpoofManager.Profile net = NetworkSpoofManager.currentOrLoad();
            if (net != null && net.ipSpoofEnabled && wifiInfo != null) {
                try {
                    BRWifiInfo.get(wifiInfo)._set_mIpAddress(NetworkSpoofManager.parseIpv4(net.fakeIp));
                } catch (Throwable ignored) {
                }
            }
            return wifiInfo;
        }

        private static WifiInfo fakeWifiInfo() {
            try {
                java.lang.reflect.Constructor<WifiInfo> c = WifiInfo.class.getDeclaredConstructor();
                c.setAccessible(true);
                return c.newInstance();
            } catch (Throwable ignored) {
                return null;
            }
        }

        public static String intIP2StringIP(int ip) {
            return (ip & 0xFF) + "." +
                    ((ip >> 8) & 0xFF) + "." +
                    ((ip >> 16) & 0xFF) + "." +
                    (ip >> 24 & 0xFF);
        }

        public static int ip2Int(String ipString) {
            
            String[] ipSlices = ipString.split("\\.");
            int rs = 0;
            for (int i = 0; i < ipSlices.length; i++) {
                
                int intSlice = Integer.parseInt(ipSlices[i]) << 8 * i;
                
                rs = rs | intSlice;
            }
            return rs;
        }
    }

    @ProxyMethod("getDhcpInfo")
    public static class GetDhcpInfo extends MethodHook {
        @Override
        protected Object hook(Object who, Method method, Object[] args) throws Throwable {
            MethodParameterUtils.replaceAllAppPkg(args);
            DhcpInfo info;
            try {
                info = (DhcpInfo) method.invoke(who, args);
            } catch (Throwable t) {
                info = new DhcpInfo();
            }
            NetworkSpoofManager.Profile net = NetworkSpoofManager.currentOrLoad();
            if (net != null && net.ipSpoofEnabled) {
                if (info == null) {
                    info = new DhcpInfo();
                }
                info.ipAddress = NetworkSpoofManager.ipv4ToInt(net.fakeIp);
                info.gateway = NetworkSpoofManager.ipv4ToInt(net.gateway);
                info.dns1 = NetworkSpoofManager.ipv4ToInt(net.dns);
                info.dns2 = 0;
                info.serverAddress = NetworkSpoofManager.ipv4ToInt(net.gateway);
                info.netmask = NetworkSpoofManager.ipv4ToInt("255.255.255.0");
            }
            return info;
        }
    }
}
