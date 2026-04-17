package com.multilab.server;

import com.multilab.common.util.Constants;
import com.multilab.server.network.ServerThread;
import com.multilab.server.service.HealthService;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class Main {
    public static void main(String[] args) {
        HealthService healthService = new HealthService();
        ExecutorService clientPool = Executors.newCachedThreadPool();
        
        // Background task to check for offline computers every 10 seconds
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
        scheduler.scheduleAtFixedRate(healthService::markOfflineComputers, 10, 10, TimeUnit.SECONDS);

        // Start Control Server for Admin (Remote Commands + Data)
        new com.multilab.server.network.ControlServerThread(healthService).start();

        System.out.println("Server is starting on port " + Constants.SERVER_PORT + "...");
        
        try (ServerSocket serverSocket = new ServerSocket(Constants.SERVER_PORT)) {
            System.out.println("Central Server is running and waiting for clients...");
            
            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("New client connected: " + clientSocket.getInetAddress());
                clientPool.execute(new ServerThread(clientSocket, healthService));
            }
        } catch (Exception e) {
            System.err.println("Server encountered an error: " + e.getMessage());
        }
    }
}
