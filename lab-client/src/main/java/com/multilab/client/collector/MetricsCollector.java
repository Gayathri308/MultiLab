package com.multilab.client.collector;

import com.multilab.common.model.HealthData;
import java.lang.management.ManagementFactory;
import com.sun.management.OperatingSystemMXBean;
import java.io.File;
import java.net.InetAddress;
import java.net.UnknownHostException;

public class MetricsCollector {

    public static HealthData collect(String systemKey) {
        OperatingSystemMXBean osBean = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        
        String hostname = "Unknown";
        String ipAddress = "0.0.0.0";
        try {
            InetAddress addr = InetAddress.getLocalHost();
            hostname = addr.getHostName();
            ipAddress = addr.getHostAddress();
        } catch (UnknownHostException e) {
            e.printStackTrace();
        }

        // CPU Usage (0.0 to 1.0)
        double cpuUsage = osBean.getCpuLoad() * 100;
        if (cpuUsage < 0) cpuUsage = 0; // Sometimes returns -1 initially

        // RAM Usage
        long totalMemory = osBean.getTotalMemorySize();
        long freeMemory = osBean.getFreeMemorySize();
        double ramUsage = ((double) (totalMemory - freeMemory) / totalMemory) * 100;

        // Disk Usage (Root partition)
        File root = new File("/");
        long totalSpace = root.getTotalSpace();
        long freeSpace = root.getFreeSpace();
        double diskUsage = ((double) (totalSpace - freeSpace) / totalSpace) * 100;

        // Simplified Uptime (System up time in seconds)
        long uptimeSeconds = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
        String uptime = (uptimeSeconds / 3600) + "h " + ((uptimeSeconds % 3600) / 60) + "m";

        return new HealthData(hostname, ipAddress, cpuUsage, ramUsage, diskUsage, uptime, systemKey);
    }
}
