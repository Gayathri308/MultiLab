package com.multilab.common.model;

import java.io.Serializable;

public class AuditLog implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private int id;
    private int userId;
    private String username;
    private String action;
    private String target;
    private String details;
    private String ipAddress;
    private long createdAt;
    
    public enum Action {
        LOGIN, LOGOUT, EXECUTE_COMMAND, SEND_FILE, DEPLOY_SOFTWARE, 
        RESOLVE_ALERT, CREATE_USER, DELETE_USER, UPDATE_SETTINGS, VIEW_DASHBOARD
    }
    
    public AuditLog() {}
    
    public AuditLog(int userId, String username, Action action, String target, String details, String ipAddress) {
        this.userId = userId;
        this.username = username;
        this.action = action.name();
        this.target = target;
        this.details = details;
        this.ipAddress = ipAddress;
        this.createdAt = System.currentTimeMillis();
    }
    
    // Getters and Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    
    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }
    
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    
    public String getTarget() { return target; }
    public void setTarget(String target) { this.target = target; }
    
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    
    public String getIpAddress() { return ipAddress; }
    public void setIpAddress(String ipAddress) { this.ipAddress = ipAddress; }
    
    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
    
    @Override
    public String toString() {
        return String.format("[%s] %s - %s on %s", 
                new java.util.Date(createdAt), username, action, target);
    }
}
