package com.multilab.server.service;

import com.multilab.common.model.HealthData;
import com.multilab.common.model.EnhancedHealthData;
import com.multilab.common.model.ComputerStatus;
import com.multilab.common.model.Alert;
import com.multilab.common.util.ConfigLoader;
import com.multilab.common.util.DBConnection;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class HealthService {
    
    private Connection conn;
    private AlertService alertService;

    public HealthService() {
        this.alertService = null; // Will be set after initialization
        
        // Ensure DB directory exists
        try {
            java.io.File dbDir = new java.io.File("db");
            if (!dbDir.exists()) dbDir.mkdirs();
        } catch (Exception e) {}
        
        try {
            this.conn = DBConnection.getConnection();
            initDatabase();
            System.out.println("Persistent Database Connection Established.");
        } catch (SQLException e) {
            System.err.println("CRITICAL: Could not connect to database: " + e.getMessage());
        }
    }
    
    public void setAlertService(AlertService alertService) {
        this.alertService = alertService;
    }

    private void initDatabase() {
        String createComputers = "CREATE TABLE IF NOT EXISTS computers (" +
                "id INT AUTO_INCREMENT PRIMARY KEY," +
                "hostname VARCHAR(255) UNIQUE NOT NULL," +
                "ip_address VARCHAR(45)," +
                "status VARCHAR(10) DEFAULT 'DOWN'," +
                "last_message VARCHAR(500) DEFAULT 'Healthy'," +
                "last_updated TIMESTAMP DEFAULT CURRENT_TIMESTAMP" +
                ");";

        String createHealthLogs = "CREATE TABLE IF NOT EXISTS health_logs (" +
                "id INT AUTO_INCREMENT PRIMARY KEY," +
                "computer_id INT," +
                "cpu_usage DOUBLE," +
                "ram_usage DOUBLE," +
                "disk_usage DOUBLE," +
                "recorded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP," +
                "FOREIGN KEY (computer_id) REFERENCES computers(id) ON DELETE CASCADE" +
                ");";

        String createPowerSchedules = "CREATE TABLE IF NOT EXISTS power_schedules (" +
                "id INT AUTO_INCREMENT PRIMARY KEY," +
                "action_type VARCHAR(20) NOT NULL," +
                "schedule_time VARCHAR(5) NOT NULL," +
                "days_of_week VARCHAR(50) NOT NULL," +
                "is_enabled BOOLEAN DEFAULT TRUE" +
                ");";

        try (Statement stmt = conn.createStatement()) {
            stmt.execute(createComputers);
            stmt.execute(createHealthLogs);
            stmt.execute(createPowerSchedules);
            
            // Migration for existing databases
            try {
                stmt.execute("ALTER TABLE computers ADD COLUMN IF NOT EXISTS last_message VARCHAR(500) DEFAULT 'Healthy'");
            } catch (Exception e) {
                // Column might already exist or DB doesn't support IF NOT EXISTS in ALTER
            }
            
            System.out.println("Database tables initialized.");
        } catch (SQLException e) {
            System.err.println("Database init error: " + e.getMessage());
        }
    }

    public synchronized void updateComputerStatus(HealthData data) {
        if (conn == null) return;
        
        String sql = "MERGE INTO computers (hostname, ip_address, status, last_message, last_updated) " +
                     "KEY(hostname) VALUES (?, ?, 'ACTIVE', ?, CURRENT_TIMESTAMP)";

        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, data.getHostname());
            pstmt.setString(2, data.getIpAddress());
            pstmt.setString(3, data.getLastMessage());
            pstmt.executeUpdate();
            System.out.println("Health updated in DB: " + data.getHostname());

            int computerId = getComputerId(data.getHostname());
            if (computerId != -1) {
                saveLog(computerId, data);
                
                // Check for alerts if enhanced data is provided
                if (data instanceof EnhancedHealthData && alertService != null) {
                    checkForAlerts((EnhancedHealthData) data, computerId);
                } else {
                    // Basic alert checking for regular health data
                    checkBasicAlerts(data, computerId);
                }
            }
        } catch (SQLException e) {
            System.err.println("Database update error: " + e.getMessage());
        }
    }
    
    private void checkForAlerts(EnhancedHealthData data, int computerId) {
        double cpuThreshold = Double.parseDouble(ConfigLoader.getProperty("alert.cpu.threshold", "80.0"));
        double ramThreshold = Double.parseDouble(ConfigLoader.getProperty("alert.ram.threshold", "85.0"));
        double diskThreshold = Double.parseDouble(ConfigLoader.getProperty("alert.disk.threshold", "90.0"));
        double networkThreshold = Double.parseDouble(ConfigLoader.getProperty("alert.network.latency.threshold", "1000.0"));
        
        // CPU Alert
        if (data.getCpuUsage() > cpuThreshold) {
            alertService.createAlert(data.getHostname(), computerId, Alert.AlertType.HIGH_CPU,
                Alert.Severity.HIGH, "High CPU usage detected",
                String.format("CPU usage is %.1f%% (threshold: %.1f%%)", data.getCpuUsage(), cpuThreshold));
        }
        
        // RAM Alert
        if (data.getRamUsage() > ramThreshold) {
            alertService.createAlert(data.getHostname(), computerId, Alert.AlertType.HIGH_RAM,
                Alert.Severity.HIGH, "High RAM usage detected",
                String.format("RAM usage is %.1f%% (threshold: %.1f%%)", data.getRamUsage(), ramThreshold));
        }
        
        // Disk Alert
        if (data.getDiskUsage() > diskThreshold) {
            alertService.createAlert(data.getHostname(), computerId, Alert.AlertType.HIGH_DISK,
                Alert.Severity.CRITICAL, "High disk usage detected",
                String.format("Disk usage is %.1f%% (threshold: %.1f%%)", data.getDiskUsage(), diskThreshold));
        }
        
        // Network Alert
        if (data.getNetworkLatency() > networkThreshold && data.getNetworkLatency() > 0) {
            alertService.createAlert(data.getHostname(), computerId, Alert.AlertType.NETWORK_ISSUE,
                Alert.Severity.MEDIUM, "High network latency detected",
                String.format("Network latency is %.1fms (threshold: %.1fms)", data.getNetworkLatency(), networkThreshold));
        }
        
        // Network Connectivity Alert
        if (!data.isNetworkConnected()) {
            alertService.createAlert(data.getHostname(), computerId, Alert.AlertType.NETWORK_ISSUE,
                Alert.Severity.HIGH, "Network connectivity lost",
                "System cannot reach external network");
        }
        
        // Process Crash Alert
        if (data.getCriticalProcesses() != null) {
            for (String processInfo : data.getCriticalProcesses()) {
                if (processInfo.contains(":STOPPED")) {
                    String processName = processInfo.split(":")[0];
                    alertService.createAlert(data.getHostname(), computerId, Alert.AlertType.PROCESS_CRASH,
                        Alert.Severity.HIGH, "Critical process stopped",
                        String.format("Critical process '%s' is not running", processName));
                }
            }
        }
    }
    
    private void checkBasicAlerts(HealthData data, int computerId) {
        double cpuThreshold = Double.parseDouble(ConfigLoader.getProperty("alert.cpu.threshold", "80.0"));
        double ramThreshold = Double.parseDouble(ConfigLoader.getProperty("alert.ram.threshold", "85.0"));
        double diskThreshold = Double.parseDouble(ConfigLoader.getProperty("alert.disk.threshold", "90.0"));
        
        if (data.getCpuUsage() > cpuThreshold && alertService != null) {
            alertService.createAlert(data.getHostname(), computerId, Alert.AlertType.HIGH_CPU,
                Alert.Severity.HIGH, "High CPU usage detected",
                String.format("CPU usage is %.1f%% (threshold: %.1f%%)", data.getCpuUsage(), cpuThreshold));
        }
        
        if (data.getRamUsage() > ramThreshold && alertService != null) {
            alertService.createAlert(data.getHostname(), computerId, Alert.AlertType.HIGH_RAM,
                Alert.Severity.HIGH, "High RAM usage detected",
                String.format("RAM usage is %.1f%% (threshold: %.1f%%)", data.getRamUsage(), ramThreshold));
        }
        
        if (data.getDiskUsage() > diskThreshold && alertService != null) {
            alertService.createAlert(data.getHostname(), computerId, Alert.AlertType.HIGH_DISK,
                Alert.Severity.CRITICAL, "High disk usage detected",
                String.format("Disk usage is %.1f%% (threshold: %.1f%%)", data.getDiskUsage(), diskThreshold));
        }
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

    private void saveLog(int computerId, HealthData data) {
        String sql = "INSERT INTO health_logs (computer_id, cpu_usage, ram_usage, disk_usage) VALUES (?, ?, ?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, computerId);
            pstmt.setDouble(2, data.getCpuUsage());
            pstmt.setDouble(3, data.getRamUsage());
            pstmt.setDouble(4, data.getDiskUsage());
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    public synchronized void markOfflineComputers() {
        if (conn == null) return;
        String sql = "UPDATE computers SET status = 'DOWN' WHERE status = 'ACTIVE' AND last_updated < DATEADD('SECOND', -15, NOW())";
        try (Statement stmt = conn.createStatement()) {
            int updated = stmt.executeUpdate(sql);
            if (updated > 0) {
                System.out.println("Alert: " + updated + " computer(s) marked as DOWN.");
            }
        } catch (SQLException e) {
            System.err.println("Mark offline error: " + e.getMessage());
        }
    }

    public synchronized List<ComputerStatus> getAllComputers() {
        List<ComputerStatus> list = new ArrayList<>();
        if (conn == null) return list;

        String sql = "SELECT c.hostname, c.ip_address, c.status, c.last_message, c.last_updated, " +
                     "l.cpu_usage, l.ram_usage, l.disk_usage " +
                     "FROM computers c " +
                     "LEFT JOIN (SELECT computer_id, cpu_usage, ram_usage, disk_usage FROM health_logs " +
                     "WHERE id IN (SELECT MAX(id) FROM health_logs GROUP BY computer_id)) l " +
                     "ON c.id = l.computer_id";
        
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            
            while (rs.next()) {
                list.add(new ComputerStatus(
                    rs.getString("hostname"),
                    rs.getString("ip_address"),
                    rs.getString("status"),
                    rs.getDouble("cpu_usage"),
                    rs.getDouble("ram_usage"),
                    rs.getDouble("disk_usage"),
                    rs.getString("last_updated"),
                    rs.getString("last_message")
                ));
            }
        } catch (SQLException e) {
            System.err.println("GetAll error: " + e.getMessage());
        }
        return list;
    }

    public synchronized List<com.multilab.common.model.PowerSchedule> getPowerSchedules() {
        List<com.multilab.common.model.PowerSchedule> list = new ArrayList<>();
        if (conn == null) return list;
        String sql = "SELECT id, action_type, schedule_time, days_of_week, is_enabled FROM power_schedules";
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new com.multilab.common.model.PowerSchedule(
                    rs.getInt("id"),
                    rs.getString("action_type"),
                    rs.getString("schedule_time"),
                    rs.getString("days_of_week"),
                    rs.getBoolean("is_enabled")
                ));
            }
        } catch (SQLException e) {
            System.err.println("Error fetching power schedules: " + e.getMessage());
        }
        return list;
    }

    public synchronized boolean savePowerSchedule(com.multilab.common.model.PowerSchedule schedule) {
        if (conn == null) return false;
        if (schedule.getId() == 0) {
            String sql = "INSERT INTO power_schedules (action_type, schedule_time, days_of_week, is_enabled) VALUES (?, ?, ?, ?)";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, schedule.getActionType());
                pstmt.setString(2, schedule.getScheduleTime());
                pstmt.setString(3, schedule.getDaysOfWeek());
                pstmt.setBoolean(4, schedule.isEnabled());
                return pstmt.executeUpdate() > 0;
            } catch (SQLException e) {
                System.err.println("Error inserting power schedule: " + e.getMessage());
                return false;
            }
        } else {
            String sql = "UPDATE power_schedules SET action_type = ?, schedule_time = ?, days_of_week = ?, is_enabled = ? WHERE id = ?";
            try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
                pstmt.setString(1, schedule.getActionType());
                pstmt.setString(2, schedule.getScheduleTime());
                pstmt.setString(3, schedule.getDaysOfWeek());
                pstmt.setBoolean(4, schedule.isEnabled());
                pstmt.setInt(5, schedule.getId());
                return pstmt.executeUpdate() > 0;
            } catch (SQLException e) {
                System.err.println("Error updating power schedule: " + e.getMessage());
                return false;
            }
        }
    }

    public synchronized boolean deletePowerSchedule(int id) {
        if (conn == null) return false;
        String sql = "DELETE FROM power_schedules WHERE id = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, id);
            return pstmt.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("Error deleting power schedule: " + e.getMessage());
            return false;
        }
    }
}
