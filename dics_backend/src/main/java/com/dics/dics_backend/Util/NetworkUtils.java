package com.dics.dics_backend.Util;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;

public class NetworkUtils {

    public static String detectLocalCidr() {
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();

            while (interfaces.hasMoreElements()) {
                NetworkInterface ni = interfaces.nextElement();

                // Skip virtual, loopback, docker, hyper-v, VPN
                String name = ni.getDisplayName().toLowerCase();
                String niName = ni.getName().toLowerCase();

                if (ni.isLoopback() || ni.isVirtual() || !ni.isUp()) continue;

                if (name.contains("virtual") ||
                        name.contains("docker") ||
                        name.contains("hyper-v") ||
                        name.contains("veth") ||
                        niName.contains("eth0") ||      // WSL
                        name.contains("wsl") ||
                        name.contains("vpn")) continue;

                // Prefer WiFi or Ethernet
                if (!name.contains("wi-fi") && !name.contains("wireless") && !name.contains("ethernet"))
                    continue;

                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    InetAddress addr = ia.getAddress();
                    if (addr instanceof Inet4Address) {
                        int prefix = ia.getNetworkPrefixLength();
                        String ip = addr.getHostAddress();
                        return ip + "/" + prefix;
                    }
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        return null;
    }


    private static int ipToInt(byte[] ip) {
        return ((ip[0] & 0xFF) << 24) |
                ((ip[1] & 0xFF) << 16) |
                ((ip[2] & 0xFF) << 8)  |
                (ip[3] & 0xFF);
    }
}
