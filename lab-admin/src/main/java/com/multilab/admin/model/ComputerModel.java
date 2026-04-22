package com.multilab.admin.model;

import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;

public class ComputerModel {
    private final SimpleStringProperty hostname;
    private final SimpleStringProperty ipAddress;
    private final SimpleStringProperty status;
    private final SimpleDoubleProperty cpuUsage;
    private final SimpleDoubleProperty ramUsage;
    private final SimpleDoubleProperty diskUsage;
    private final SimpleStringProperty lastUpdated;
    private final SimpleStringProperty lastMessage;

    public ComputerModel(String hostname, String ipAddress, String status, double cpu, double ram, double disk, String lastUpdated, String lastMessage) {
        this.hostname = new SimpleStringProperty(hostname);
        this.ipAddress = new SimpleStringProperty(ipAddress);
        this.status = new SimpleStringProperty(status);
        this.cpuUsage = new SimpleDoubleProperty(cpu);
        this.ramUsage = new SimpleDoubleProperty(ram);
        this.diskUsage = new SimpleDoubleProperty(disk);
        this.lastUpdated = new SimpleStringProperty(lastUpdated);
        this.lastMessage = new SimpleStringProperty(lastMessage);
    }

    public String getLastMessage() { return lastMessage.get(); }

    public String getHostname() { return hostname.get(); }
    public String getIpAddress() { return ipAddress.get(); }
    public String getStatus() { return status.get(); }
    public double getCpuUsage() { return cpuUsage.get(); }
    public double getRamUsage() { return ramUsage.get(); }
    public double getDiskUsage() { return diskUsage.get(); }
    public String getLastUpdated() { return lastUpdated.get(); }
}
