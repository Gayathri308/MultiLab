package com.multilab.server.service;

import com.multilab.common.model.HealthData;
import com.multilab.common.util.DBConnection;
import java.sql.*;

public class HealthService {
    
    public HealthService() {
        initDatabase();
    }

    private void initDatabase() {
        String createComputers = "CREATE TABLE IF NOT EXISTS computers (" +
                "id INT AUTO_INCREMENT PRIMARY KEY," +
                "hostname VARCHAR(255) UNIQUE NOT NULL," +
                "ip_address VARCHAR(45)," +
                "status VARCHAR(10) DEFAULT 'DOWN'," +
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

        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.execute(createComputers);
            stmt.execute(createHealthLogs);
            System.out.println("Database is ready.");
        } catch (SQLException e) {
            System.out.println("Database check finished (already exists).");
        }
    }

    public void updateComputerStatus(HealthData data) {
        String sql = "MERGE INTO computers (hostname, ip_address, status, last_updated) " +
                     "KEY(hostname) VALUES (?, ?, 'ACTIVE', CURRENT_TIMESTAMP)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            
            pstmt.setString(1, data.getHostname());
            pstmt.setString(2, data.getIpAddress());
            pstmt.executeUpdate();
            System.out.println("Health update received for: " + data.getHostname());

            // Get the ID of the computer to insert the log
            int computerId = getComputerId(data.getHostname());
            if (computerId != -1) {
                saveLog(computerId, data);
            }

        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
        }
    }

    private int getComputerId(String hostname) {
        String sql = "SELECT id FROM computers WHERE hostname = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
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
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setInt(1, computerId);
            pstmt.setDouble(2, data.getCpuUsage());
            pstmt.setDouble(3, data.getRamUsage());
            pstmt.setDouble(4, data.getDiskUsage());
            pstmt.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
    
    public void markOfflineComputers() {
        // Mark computers as DOWN if no update in last 15 seconds
        String sql = "UPDATE computers SET status = 'DOWN' WHERE last_updated < DATEADD('SECOND', -15, NOW())";
        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement()) {
            int updated = stmt.executeUpdate(sql);
            if (updated > 0) {
                System.out.println("Alert: " + updated + " computer(s) marked as DOWN due to inactivity.");
            }
        } catch (SQLException e) {
            // Might fail if DB not setup, just ignore for now
        }
    }
}
