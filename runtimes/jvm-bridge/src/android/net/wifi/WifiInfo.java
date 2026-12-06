package android.net.wifi;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

public class WifiInfo {
    public int getIpAddress() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface ni = ifaces.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (addr instanceof Inet4Address && addr.isSiteLocalAddress()) {
                        byte[] b = addr.getAddress();
                        return (b[0] & 0xff)
                                | ((b[1] & 0xff) << 8)
                                | ((b[2] & 0xff) << 16)
                                | ((b[3] & 0xff) << 24);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return (127) | (1 << 24);
    }

    public String getSSID() { return "\"SolisReel\""; }
    public String getBSSID() { return "02:00:00:00:00:00"; }
    public String getMacAddress() { return "02:00:00:00:00:00"; }
    public int getRssi() { return -50; }
    public int getLinkSpeed() { return 1000; }
}
