package android.net;

public class NetworkInfo {
    public boolean isConnected() { return true; }
    public boolean isConnectedOrConnecting() { return true; }
    public boolean isAvailable() { return true; }
    public int getType() { return 1; }
    public String getTypeName() { return "WIFI"; }
    public String getSubtypeName() { return ""; }
}
