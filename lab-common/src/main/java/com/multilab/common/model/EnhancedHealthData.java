package com.multilab.common.model;

import java.io.Serializable;

public class EnhancedHealthData extends HealthData implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private double networkLatency;
    private int processCount;
    private String[] criticalProcesses;
    private boolean networkConnected;
    private String systemLoad;
    private long freeMemory;
    private long totalMemory;
    private String[] errorLogs;
    
    public EnhancedHealthData(String hostname, String ipAddress, double cpuUsage, 
                             double ramUsage, double diskUsage, String uptime, String systemKey) {
        super(hostname, ipAddress, cpuUsage, ramUsage, diskUsage, uptime, systemKey);
        this.networkLatency = 0.0;
        this.processCount = 0;
        this.networkConnected = true;
        this.systemLoad = "Normal";
    }
    
    // Enhanced getters and setters
    public double getNetworkLatency() { return networkLatency; }
    public void setNetworkLatency(double networkLatency) { this.networkLatency = networkLatency; }
    
    public int getProcessCount() { return processCount; }
    public void setProcessCount(int processCount) { this.processCount = processCount; }
    
    public String[] getCriticalProcesses() { return criticalProcesses; }
    public void setCriticalProcesses(String[] criticalProcesses) { this.criticalProcesses = criticalProcesses; }
    
    public boolean isNetworkConnected() { return networkConnected; }
    public void setNetworkConnected(boolean networkConnected) { this.networkConnected = networkConnected; }
    
    public String getSystemLoad() { return systemLoad; }
    public void setSystemLoad(String systemLoad) { this.systemLoad = systemLoad; }
    
    public long getFreeMemory() { return freeMemory; }
    public void setFreeMemory(long freeMemory) { this.freeMemory = freeMemory; }
    
    public long getTotalMemory() { return totalMemory; }
    public void setTotalMemory(long totalMemory) { this.totalMemory = totalMemory; }
    
    public String[] getErrorLogs() { return errorLogs; }
    public void setErrorLogs(String[] errorLogs) { this.errorLogs = errorLogs; }
    
    @Override
    public String toString() {
        return String.format("[%s] CPU: %.1f%% | RAM: %.1f%% | Disk: %.1f%% | Latency: %.1fms | Processes: %d", 
                getHostname(), getCpuUsage(), getRamUsage(), getDiskUsage(), networkLatency, processCount);
    }
}
