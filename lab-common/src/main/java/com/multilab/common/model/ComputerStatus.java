package com.multilab.common.model;

import java.io.Serializable;

public class ComputerStatus implements Serializable {
    private static final long serialVersionUID = 1L;

    private String hostname;
    private String ipAddress;
    private String status;
    private double cpuUsage;
    private double ramUsage;
    private double diskUsage;
    private String lastUpdated;
    private String lastMessage;

    public ComputerStatus(String hostname, String ipAddress, String status, double cpu, double ram, double disk, String lastUpdated, String lastMessage) {
        this.hostname = hostname;
        this.ipAddress = ipAddress;
        this.status = status;
        this.cpuUsage = cpu;
        this.ramUsage = ram;
        this.diskUsage = disk;
        this.lastUpdated = lastUpdated;
        this.lastMessage = lastMessage;
    }

    public String getLastMessage() { return lastMessage; }

    public String getHostname() { return hostname; }
    public String getIpAddress() { return ipAddress; }
    public String getStatus() { return status; }
    public double getCpuUsage() { return cpuUsage; }
    public double getRamUsage() { return ramUsage; }
    public double getDiskUsage() { return diskUsage; }
    public String getLastUpdated() { return lastUpdated; }
}
