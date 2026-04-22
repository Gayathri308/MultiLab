package com.multilab.server.service;

import com.multilab.common.model.Alert;
import com.multilab.common.model.User;
import com.multilab.common.service.EmailService;
import com.multilab.common.service.DesktopNotificationService;
import com.multilab.common.util.ConfigLoader;

import java.sql.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class AlertService {
    
    private Connection conn;
    private ScheduledExecutorService scheduler;
    private final Map<String, Long> lastAlertTime = new HashMap<>();
    private static final long ALERT_COOLDOWN_MS = 300000; // 5 minutes cooldown
    
    public AlertService(Connection connection) {
        this.conn = connection;
        this.scheduler = Executors.newScheduledThreadPool(2);
        initializeDefaultAlertRules();
        startAlertMonitoring();
    }
    
    private void initializeDefaultAlertRules() {
        String[] defaultRules = {
            "High CPU Usage,CPU,80.0,GREATER_THAN,HIGH,true,true",
            "High RAM Usage,RAM,85.0,GREATER_THAN,HIGH,true,true", 
            "High Disk Usage,DISK,90.0,GREATER_THAN,CRITICAL,true,true",
            "Network Latency,NETWORK,1000.0,GREATER_THAN,MEDIUM,true,true",
            "System Down,SYSTEM_DOWN,0.0,EQUALS,CRITICAL,true,true"
        };
        
        for (String rule : defaultRules) {
            String[] parts = rule.split(",");
            if (parts.length == 6) {
                createAlertRule(parts[0], parts[1], Double.parseDouble(parts[2]), 
                              parts[3], Alert.Severity.valueOf(parts[4]), 
                              Boolean.parseBoolean(parts[5]), Boolean.parseBoolean(parts[5]));
            }
        }
    }
    
    private void startAlertMonitoring() {
        // Check for system down alerts every 30 seconds
        scheduler.scheduleAtFixedRate(this::checkSystemDownAlerts, 30, 30, TimeUnit.SECONDS);
        
        // Clean old resolved alerts every hour
        scheduler.scheduleAtFixedRate(this::cleanOldAlerts, 1, 1, TimeUnit.HOURS);
    }
    
    public void createAlert(String hostname, int computerId, Alert.AlertType alertType, 
                           Alert.Severity severity, String message, String details) {
        
        // Check cooldown to prevent alert spam
        String alertKey = hostname + "-" + alertType.name();
        long currentTime = System.currentTimeMillis();
        
        if (lastAlertTime.containsKey(alertKey) && 
            (currentTime - lastAlertTime.get(alertKey)) < ALERT_COOLDOWN_MS) {
            return; // Skip due to cooldown
        }
        
        lastAlertTime.put(alertKey, currentTime);
        
        CompletableFuture.runAsync(() -> {
            try {
                // Save to database
                String sql = "INSERT INTO alerts (computer_id, alert_type, severity, message, details, is_resolved, created_at) " +
                           "VALUES (?, ?, ?, ?, ?, FALSE, CURRENT_TIMESTAMP)";
                
                try (PreparedStatement pstmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    pstmt.setInt(1, computerId);
                    pstmt.setString(2, alertType.name());
                    pstmt.setString(3, severity.name());
                    pstmt.setString(4, message);
                    pstmt.setString(5, details);
                    
                    int affectedRows = pstmt.executeUpdate();
                    
                    if (affectedRows > 0) {
                        ResultSet rs = pstmt.getGeneratedKeys();
                        if (rs.next()) {
                            Alert alert = new Alert(computerId, hostname, alertType, severity, message, details);
                            alert.setId(rs.getInt(1));
                            
                            // Send notifications
                            sendAlertNotifications(alert);
                        }
                    }
                }
                
            } catch (SQLException e) {
                System.err.println("Failed to create alert: " + e.getMessage());
            }
        });
    }
    
    private void sendAlertNotifications(Alert alert) {
        try {
            // Get all users with email notifications enabled
            List<String> emailRecipients = getEmailRecipients();
            
            if (!emailRecipients.isEmpty()) {
                boolean emailSent = EmailService.sendAlertEmail(emailRecipients, alert);
                if (emailSent) {
                    System.out.println("Alert email sent to " + emailRecipients.size() + " recipients");
                } else {
                    System.err.println("Failed to send alert email");
                }
            }
            
            // Send desktop notification
            DesktopNotificationService.showAlertNotification(alert);
            
        } catch (Exception e) {
            System.err.println("Failed to send alert notifications: " + e.getMessage());
        }
    }
    
    private List<String> getEmailRecipients() {
        List<String> recipients = new ArrayList<>();
        String sql = "SELECT u.email FROM users u " +
                    "JOIN notification_settings ns ON u.id = ns.user_id " +
                    "WHERE u.is_active = TRUE AND ns.email_alerts = TRUE AND u.email IS NOT NULL";
        
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                recipients.add(rs.getString("email"));
            }
            
        } catch (SQLException e) {
            System.err.println("Failed to get email recipients: " + e.getMessage());
        }
        
        return recipients;
    }
    
    private void checkSystemDownAlerts() {
        String sql = "SELECT hostname, ip_address, last_updated FROM computers " +
                   "WHERE status = 'ACTIVE' AND last_updated < DATEADD('SECOND', -30, NOW())";
        
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                String hostname = rs.getString("hostname");
                String ipAddress = rs.getString("ip_address");
                Timestamp lastUpdated = rs.getTimestamp("last_updated");
                
                // Mark as down
                markComputerDown(hostname);
                
                // Create alert if not already created
                if (!hasRecentSystemDownAlert(hostname)) {
                    createAlert(hostname, getComputerId(hostname), Alert.AlertType.SYSTEM_DOWN,
                              Alert.Severity.CRITICAL, 
                              "System is not responding",
                              String.format("Last heartbeat received at %s", lastUpdated));
                }
            }
            
        } catch (SQLException e) {
            System.err.println("Failed to check system down alerts: " + e.getMessage());
        }
    }
    
    private boolean hasRecentSystemDownAlert(String hostname) {
        String sql = "SELECT COUNT(*) FROM alerts a " +
                    "JOIN computers c ON a.computer_id = c.id " +
                    "WHERE c.hostname = ? AND a.alert_type = 'SYSTEM_DOWN' " +
                    "AND a.created_at > DATEADD('MINUTE', -30, NOW())";
        
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, hostname);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            System.err.println("Failed to check recent alerts: " + e.getMessage());
        }
        return false;
    }
    
    private int getComputerId(String hostname) {
        String sql = "SELECT id FROM computers WHERE hostname = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, hostname);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) return rs.getInt("id");
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return -1;
    }
    
    private void markComputerDown(String hostname) {
        String sql = "UPDATE computers SET status = 'DOWN', last_message = 'System Unreachable' WHERE hostname = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, hostname);
            pstmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("Failed to mark computer down: " + e.getMessage());
        }
    }
    
    public void resolveAlert(int alertId, int resolvedBy) {
        String sql = "UPDATE alerts SET is_resolved = TRUE, resolved_at = CURRENT_TIMESTAMP, resolved_by = ? " +
                    "WHERE id = ?";
        
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, resolvedBy);
            pstmt.setInt(2, alertId);
            pstmt.executeUpdate();
            
            System.out.println("Alert " + alertId + " resolved by user " + resolvedBy);
            
        } catch (SQLException e) {
            System.err.println("Failed to resolve alert: " + e.getMessage());
        }
    }
    
    public List<Alert> getActiveAlerts() {
        List<Alert> alerts = new ArrayList<>();
        String sql = "SELECT a.*, c.hostname FROM alerts a " +
                    "JOIN computers c ON a.computer_id = c.id " +
                    "WHERE a.is_resolved = FALSE " +
                    "ORDER BY a.created_at DESC";
        
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                Alert alert = new Alert();
                alert.setId(rs.getInt("id"));
                alert.setComputerId(rs.getInt("computer_id"));
                alert.setHostname(rs.getString("hostname"));
                alert.setAlertType(Alert.AlertType.valueOf(rs.getString("alert_type")));
                alert.setSeverity(Alert.Severity.valueOf(rs.getString("severity")));
                alert.setMessage(rs.getString("message"));
                alert.setDetails(rs.getString("details"));
                alert.setResolved(rs.getBoolean("is_resolved"));
                alert.setCreatedAt(rs.getTimestamp("created_at").getTime());
                
                if (rs.getTimestamp("resolved_at") != null) {
                    alert.setResolvedAt(rs.getTimestamp("resolved_at").getTime());
                }
                alert.setResolvedBy(rs.getString("resolved_by"));
                
                alerts.add(alert);
            }
            
        } catch (SQLException e) {
            System.err.println("Failed to get active alerts: " + e.getMessage());
        }
        
        return alerts;
    }
    
    public void createAlertRule(String name, String metricType, double thresholdValue, 
                               String comparisonOperator, Alert.Severity severity, 
                               boolean emailEnabled, boolean desktopEnabled) {
        String sql = "INSERT INTO alert_rules (name, metric_type, threshold_value, comparison_operator, " +
                    "severity, is_enabled, email_enabled, desktop_enabled) " +
                    "VALUES (?, ?, ?, ?, ?, TRUE, ?, ?) " +
                    "ON DUPLICATE KEY UPDATE threshold_value = VALUES(threshold_value), " +
                    "severity = VALUES(severity), email_enabled = VALUES(email_enabled), " +
                    "desktop_enabled = VALUES(desktop_enabled)";
        
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, name);
            pstmt.setString(2, metricType);
            pstmt.setDouble(3, thresholdValue);
            pstmt.setString(4, comparisonOperator);
            pstmt.setString(5, severity.name());
            pstmt.setBoolean(6, emailEnabled);
            pstmt.setBoolean(7, desktopEnabled);
            
            pstmt.executeUpdate();
            
        } catch (SQLException e) {
            System.err.println("Failed to create alert rule: " + e.getMessage());
        }
    }
    
    private void cleanOldAlerts() {
        String sql = "DELETE FROM alerts WHERE is_resolved = TRUE AND resolved_at < DATEADD('DAY', -7, NOW())";
        
        try (Statement stmt = conn.createStatement()) {
            int deleted = stmt.executeUpdate(sql);
            if (deleted > 0) {
                System.out.println("Cleaned up " + deleted + " old resolved alerts");
            }
        } catch (SQLException e) {
            System.err.println("Failed to clean old alerts: " + e.getMessage());
        }
    }
    
    public void shutdown() {
        if (scheduler != null && !scheduler.isShutdown()) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
