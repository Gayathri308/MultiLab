package com.multilab.client.network;

import com.multilab.client.collector.MetricsCollector;
import com.multilab.client.collector.EnhancedMetricsCollector;
import com.multilab.common.model.HealthData;
import com.multilab.common.model.EnhancedHealthData;
import com.multilab.common.util.Constants;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class ClientConnection {
    private boolean running = true;

    private static String currentStatusMessage = "System Healthy";

    public void start() {
        System.out.println("Client started. Attempting to connect to server...");
        
        while (running) {
            try (Socket socket = new Socket(Constants.SERVER_IP, Constants.SERVER_PORT);
                 ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                 ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {
                
                System.out.println("Connected to server at " + Constants.SERVER_IP);
                
                // Start a thread to listen for commands from the server
                Thread commandListener = new Thread(() -> {
                    try {
                        while (running) {
                            Object obj = in.readObject();
                            if (obj instanceof com.multilab.common.model.CommandData) {
                                com.multilab.common.model.CommandData command = (com.multilab.common.model.CommandData) obj;
                                System.out.println("Received Remote Command: " + command.getCommand());
                                executeCommand(command.getCommand());
                            } else if (obj instanceof com.multilab.common.model.FileData) {
                                com.multilab.common.model.FileData fileData = (com.multilab.common.model.FileData) obj;
                                System.out.println("Received File: " + fileData.getFileName());
                                currentStatusMessage = "Received: " + fileData.getFileName();
                                saveFile(fileData);
                            }
                        }
                    } catch (Exception e) {
                        System.err.println("Command listener stopped: " + e.getMessage());
                    }
                });
                commandListener.setDaemon(true);
                commandListener.start();
                
                while (running) {
                    // Use enhanced metrics collection
                    com.multilab.common.model.EnhancedHealthData data = EnhancedMetricsCollector.collectEnhanced(Constants.SYSTEM_KEY);
                    data.setLastMessage(currentStatusMessage);
                    
                    // Check if system is in critical state
                    if (EnhancedMetricsCollector.isSystemCritical(data)) {
                        currentStatusMessage = "System in critical state - High resource usage";
                    }
                    
                    out.writeObject(data);
                    out.flush();
                    out.reset();
                    
                    Thread.sleep(Constants.HEARTBEAT_INTERVAL_MS);
                }
            } catch (Exception e) {
                System.err.println("Connection lost or server unreachable. Retrying in 5 seconds...");
                try {
                    Thread.sleep(5000);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    private void saveFile(com.multilab.common.model.FileData fileData) {
        try {
            java.io.File dir = new java.io.File("received_files");
            if (!dir.exists()) dir.mkdir();
            
            java.io.File file = new java.io.File(dir, fileData.getFileName());
            java.nio.file.Files.write(file.toPath(), fileData.getFileContent());
            System.out.println("File saved to: " + file.getAbsolutePath());

            if (fileData.isShouldInstall()) {
                currentStatusMessage = "Installing: " + fileData.getFileName();
                new Thread(() -> installFile(file)).start();
            } else {
                currentStatusMessage = "Received: " + fileData.getFileName();
            }
        } catch (Exception e) {
            currentStatusMessage = "File Error: " + e.getMessage();
            System.err.println("Failed to save or process file: " + e.getMessage());
        }
    }

    private void installFile(java.io.File file) {
        String fileName = file.getName().toLowerCase();
        String command = "";
        
        if (fileName.endsWith(".msi")) {
            command = "msiexec /i \"" + file.getAbsolutePath() + "\" /quiet /qn /norestart";
        } else if (fileName.endsWith(".exe")) {
            // Trying multiple common silent flags to increase success rate
            command = "\"" + file.getAbsolutePath() + "\" /S /silent /verysilent /quiet";
        } else if (fileName.endsWith(".bat") || fileName.endsWith(".cmd")) {
            command = "\"" + file.getAbsolutePath() + "\"";
        } else if (fileName.endsWith(".sh")) {
            command = "bash \"" + file.getAbsolutePath() + "\"";
        } else {
            command = "\"" + file.getAbsolutePath() + "\"";
        }

        try {
            System.out.println("Executing Installation: " + command);
            Process process = Runtime.getRuntime().exec(command);
            boolean finished = process.waitFor(5, java.util.concurrent.TimeUnit.MINUTES);
            
            if (finished) {
                int exitCode = process.exitValue();
                if (exitCode == 0) {
                    currentStatusMessage = "Success: " + file.getName();
                } else {
                    currentStatusMessage = "Fail (Code " + exitCode + "): " + file.getName();
                }
            } else {
                currentStatusMessage = "Install Timeout: " + file.getName();
                process.destroyForcibly();
            }
        } catch (Exception e) {
            currentStatusMessage = "Install Error: " + e.getMessage();
        }
    }

    private void executeCommand(String command) {
        try {
            Runtime.getRuntime().exec(command);
        } catch (Exception e) {
            System.err.println("Command failed: " + e.getMessage());
        }
    }

    public void stop() {
        running = false;
    }
}
