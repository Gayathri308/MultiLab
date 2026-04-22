package com.multilab.common.model;

import java.io.Serializable;

public class Alert implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private int id;
    private int computerId;
    private String hostname;
    private AlertType alertType;
    private Severity severity;
    private String message;
    private String details;
    private boolean isResolved;
    private long createdAt;
    private long resolvedAt;
    private String resolvedBy;
    
    public enum AlertType {
        SYSTEM_DOWN, HIGH_CPU, HIGH_RAM, HIGH_DISK, PROCESS_CRASH, NETWORK_ISSUE, CUSTOM
    }
    
    public enum Severity {
        LOW, MEDIUM, HIGH, CRITICAL
    }
    
    public Alert() {}
    
    public Alert(int computerId, String hostname, AlertType alertType, Severity severity, String message, String details) {
        this.computerId = computerId;
        this.hostname = hostname;
        this.alertType = alertType;
        this.severity = severity;
        this.message = message;
        this.details = details;
        this.createdAt = System.currentTimeMillis();
        this.isResolved = false;
    }
    
    // Getters and Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    
    public int getComputerId() { return computerId; }
    public void setComputerId(int computerId) { this.computerId = computerId; }
    
    public String getHostname() { return hostname; }
    public void setHostname(String hostname) { this.hostname = hostname; }
    
    public AlertType getAlertType() { return alertType; }
    public void setAlertType(AlertType alertType) { this.alertType = alertType; }
    
    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity severity) { this.severity = severity; }
    
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    
    public boolean isResolved() { return isResolved; }
    public void setResolved(boolean resolved) { isResolved = resolved; }
    
    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
    
    public long getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(long resolvedAt) { this.resolvedAt = resolvedAt; }
    
    public String getResolvedBy() { return resolvedBy; }
    public void setResolvedBy(String resolvedBy) { this.resolvedBy = resolvedBy; }
    
    @Override
    public String toString() {
        return String.format("[%s] %s - %s: %s", severity, hostname, alertType, message);
    }
}
