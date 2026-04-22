package com.multilab.server.service;

import com.multilab.common.model.HealthData;
import com.multilab.common.model.ComputerStatus;
import com.multilab.common.util.DBConnection;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class HealthService {
    
    private Connection conn;

    public HealthService() {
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

        try (Statement stmt = conn.createStatement()) {
            stmt.execute(createComputers);
            stmt.execute(createHealthLogs);
            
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
            }
        } catch (SQLException e) {
            System.err.println("Database update error: " + e.getMessage());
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
}
