-- Database Schema for Lab Monitoring System
CREATE DATABASE IF NOT EXISTS lab_monitoring;
USE lab_monitoring;

-- Table to store computer metadata and status
CREATE TABLE IF NOT EXISTS computers (
    id INT AUTO_INCREMENT PRIMARY KEY,
    hostname VARCHAR(255) UNIQUE NOT NULL,
    ip_address VARCHAR(45),
    status ENUM('ACTIVE', 'DOWN') DEFAULT 'DOWN',
    last_updated TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- Table to store periodic health metrics
CREATE TABLE IF NOT EXISTS health_logs (
    id INT AUTO_INCREMENT PRIMARY KEY,
    computer_id INT,
    cpu_usage DOUBLE,
    ram_usage DOUBLE,
    disk_usage DOUBLE,
    recorded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (computer_id) REFERENCES computers(id) ON DELETE CASCADE
);
