package com.multilab.client.network;

import com.multilab.client.collector.MetricsCollector;
import com.multilab.common.model.HealthData;
import com.multilab.common.util.Constants;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

public class ClientConnection {
    private boolean running = true;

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
                    HealthData data = MetricsCollector.collect(Constants.SYSTEM_KEY);
                    out.writeObject(data);
                    out.flush();
                    out.reset();
                    
                    System.out.println("Sent heartbeat: " + data);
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
                System.out.println("Target file marked for auto-installation. Initiating...");
                installFile(file);
            }
        } catch (Exception e) {
            System.err.println("Failed to save or process file: " + e.getMessage());
        }
    }

    private void installFile(java.io.File file) {
        String fileName = file.getName().toLowerCase();
        String command = "";
        
        if (fileName.endsWith(".msi")) {
            command = "msiexec /i \"" + file.getAbsolutePath() + "\" /quiet /qn";
        } else if (fileName.endsWith(".exe")) {
            // Trying common silent flags. This varies by installer type (NSIS, Inno, InstallShield)
            // /S is the most common.
            command = "\"" + file.getAbsolutePath() + "\" /S";
        } else if (fileName.endsWith(".bat") || fileName.endsWith(".cmd")) {
            command = "\"" + file.getAbsolutePath() + "\"";
        } else if (fileName.endsWith(".sh")) {
            command = "bash \"" + file.getAbsolutePath() + "\"";
        } else {
            System.out.println("Unknown file type for auto-installation. Attempting direct execution...");
            command = "\"" + file.getAbsolutePath() + "\"";
        }

        System.out.println("Executing Installation Command: " + command);
        executeCommand(command);
    }

    private void executeCommand(String command) {
        try {
            System.out.println("Executing: " + command);
            Process process = Runtime.getRuntime().exec(command);
            process.waitFor();
            System.out.println("Command execution complete with status: " + process.exitValue());
        } catch (Exception e) {
            System.err.println("Command failed to execute: " + e.getMessage());
        }
    }

    public void stop() {
        running = false;
    }
}
