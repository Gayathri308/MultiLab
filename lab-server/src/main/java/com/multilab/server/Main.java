package com.multilab.server;

import com.multilab.common.util.Constants;
import com.multilab.common.util.DBConnection;
import com.multilab.server.network.ServerThread;
import com.multilab.server.service.HealthService;
import com.multilab.server.service.AlertService;
import com.multilab.server.service.AuthService;
import java.net.ServerSocket;
import java.net.Socket;
import java.sql.Connection;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class Main {
    private static HealthService healthService;
    private static AlertService alertService;
    private static AuthService authService;
    private static Connection dbConnection;
    
    public static void main(String[] args) {
        System.out.println("=== MultiLab Enhanced Server Starting ===");
        
        try {
            // Initialize database connection
            dbConnection = DBConnection.getConnection();
            if (dbConnection == null) {
                System.err.println("FATAL: Could not establish database connection");
                return;
            }
            System.out.println("Database connection established");
            
            // Initialize services
            healthService = new HealthService();
            alertService = new AlertService(dbConnection);
            authService = new AuthService(dbConnection);
            
            // Wire services together
            healthService.setAlertService(alertService);
            
            // Initialize PowerSchedulerService
            com.multilab.server.service.PowerSchedulerService powerScheduler = 
                new com.multilab.server.service.PowerSchedulerService(healthService);
            
            System.out.println("All services initialized successfully");
            
            // Initialize thread pools
            ExecutorService clientPool = Executors.newCachedThreadPool();
            ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(3);
            
            // Background tasks
            scheduler.scheduleAtFixedRate(healthService::markOfflineComputers, 10, 10, TimeUnit.SECONDS);
            scheduler.scheduleAtFixedRate(powerScheduler::checkAndTriggerSchedules, 10, 30, TimeUnit.SECONDS);
            scheduler.scheduleAtFixedRate(() -> {
                System.out.println("Active alerts: " + alertService.getActiveAlerts().size());
            }, 30, 30, TimeUnit.SECONDS);
            
            // Start Control Server for Admin (Remote Commands + Data + Auth)
            new com.multilab.server.network.EnhancedControlServerThread(healthService, alertService, authService).start();

            System.out.println("Server is starting on port " + Constants.SERVER_PORT + "...");
            System.out.println("Control server on port " + Constants.CONTROL_PORT + "...");
            
            // Add shutdown hook
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("Shutting down MultiLab server...");
                if (alertService != null) {
                    alertService.shutdown();
                }
                if (scheduler != null && !scheduler.isShutdown()) {
                    scheduler.shutdown();
                }
                if (clientPool != null && !clientPool.isShutdown()) {
                    clientPool.shutdown();
                }
                try {
                    if (dbConnection != null && !dbConnection.isClosed()) {
                        dbConnection.close();
                    }
                } catch (Exception e) {
                    System.err.println("Error closing database connection: " + e.getMessage());
                }
                System.out.println("Server shutdown complete");
            }));
            
            // Start main server socket
            try (ServerSocket serverSocket = new ServerSocket(Constants.SERVER_PORT)) {
                System.out.println("Central Server is running and waiting for clients...");
                
                while (true) {
                    Socket clientSocket = serverSocket.accept();
                    System.out.println("New client connected: " + clientSocket.getInetAddress());
                    clientPool.execute(new ServerThread(clientSocket, healthService));
                }
            }
            
        } catch (Exception e) {
            System.err.println("FATAL: Server encountered an error: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    public static HealthService getHealthService() {
        return healthService;
    }
    
    public static AlertService getAlertService() {
        return alertService;
    }
    
    public static AuthService getAuthService() {
        return authService;
    }
}
