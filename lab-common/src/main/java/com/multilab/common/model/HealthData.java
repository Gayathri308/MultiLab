package com.multilab.common.model;

import java.io.Serializable;

/**
 * Data Transfer Object for sending health metrics over Sockets.
 * Implements Serializable so it can be sent via ObjectOutputStream/ObjectInputStream.
 */
public class HealthData implements Serializable {
    private static final long serialVersionUID = 1L;

    private String hostname;
    private String ipAddress;
    private double cpuUsage;
    private double ramUsage;
    private double diskUsage;
    private String uptime;
    private long timestamp;

    public HealthData(String hostname, String ipAddress, double cpuUsage, double ramUsage, double diskUsage, String uptime) {
        this.hostname = hostname;
        this.ipAddress = ipAddress;
        this.cpuUsage = cpuUsage;
        this.ramUsage = ramUsage;
        this.diskUsage = diskUsage;
        this.uptime = uptime;
        this.timestamp = System.currentTimeMillis();
    }

    // Getters and Setters
    public String getHostname() { return hostname; }
    public String getIpAddress() { return ipAddress; }
    public double getCpuUsage() { return cpuUsage; }
    public double getRamUsage() { return ramUsage; }
    public double getDiskUsage() { return diskUsage; }
    public String getUptime() { return uptime; }
    public long getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        return String.format("[%s] CPU: %.1f%% | RAM: %.1f%% | Disk: %.1f%%", 
                hostname, cpuUsage, ramUsage, diskUsage);
    }
}
