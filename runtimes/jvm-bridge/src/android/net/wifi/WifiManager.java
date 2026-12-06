package android.net.wifi;

public class WifiManager {
    public static final int WIFI_STATE_ENABLED = 3;

    public WifiInfo getConnectionInfo() {
        return new WifiInfo();
    }

    public boolean isWifiEnabled() {
        return true;
    }

    public int getWifiState() {
        return WIFI_STATE_ENABLED;
    }
}
