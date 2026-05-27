package com.multilab.client.network;

import com.multilab.client.collector.MetricsCollector;
import com.multilab.client.collector.EnhancedMetricsCollector;
import com.multilab.common.model.HealthData;
import com.multilab.common.model.EnhancedHealthData;
import com.multilab.common.util.Constants;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;

// UI and System Tray imports
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.PopupMenu;
import java.awt.MenuItem;
import java.awt.Image;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

public class ClientConnection {
    private boolean running = true;
    private static String currentStatusMessage = "System Healthy";

    public void start() {
        System.out.println("Client started. Attempting to connect to server...");
        
        // Initialize System Tray for student interactions
        initTrayIcon();
        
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
                        if (!currentStatusMessage.startsWith("HELP:")) {
                            currentStatusMessage = "System in critical state - High resource usage";
                        }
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

    private void initTrayIcon() {
        if (!SystemTray.isSupported()) {
            System.out.println("SystemTray is not supported on this platform.");
            return;
        }

        try {
            SystemTray tray = SystemTray.getSystemTray();
            
            // Draw a Dodgert Blue circular icon with a white "M"
            BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g2 = image.createGraphics();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(30, 144, 255)); // Dodger Blue
            g2.fillOval(0, 0, 15, 15);
            g2.setColor(Color.WHITE);
            g2.setFont(new java.awt.Font("Arial", java.awt.Font.BOLD, 10));
            g2.drawString("M", 4, 11);
            g2.dispose();

            PopupMenu popup = new PopupMenu();
            
            MenuItem raiseHandItem = new MenuItem("Raise Hand (Request Help)");
            raiseHandItem.addActionListener(e -> {
                SwingUtilities.invokeLater(() -> {
                    String input = JOptionPane.showInputDialog(null, 
                            "What do you need help with?\n(This will display on the instructor's dashboard)", 
                            "Raise Hand - MultiLab", 
                            JOptionPane.QUESTION_MESSAGE);
                    if (input != null && !input.trim().isEmpty()) {
                        currentStatusMessage = "HELP: " + input.trim();
                        System.out.println("Status updated to: " + currentStatusMessage);
                        JOptionPane.showMessageDialog(null, 
                                "Help request submitted to the instructor.", 
                                "MultiLab Client", 
                                JOptionPane.INFORMATION_MESSAGE);
                    }
                });
            });
            
            MenuItem clearHelpItem = new MenuItem("Clear Help Request");
            clearHelpItem.addActionListener(e -> {
                currentStatusMessage = "System Healthy";
                System.out.println("Status cleared to Healthy");
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(null, 
                            "Help request cleared.", 
                            "MultiLab Client", 
                            JOptionPane.INFORMATION_MESSAGE);
                });
            });
            
            MenuItem checkStatusItem = new MenuItem("View PC Status");
            checkStatusItem.addActionListener(e -> {
                com.multilab.common.model.EnhancedHealthData data = 
                        EnhancedMetricsCollector.collectEnhanced(Constants.SYSTEM_KEY);
                String msg = String.format(
                        "Host: %s\nIP: %s\nCPU Usage: %.1f%%\nRAM Usage: %.1f%%\nDisk Usage: %.1f%%\nNetwork Connection: %s (Latency: %.1f ms)\nActive Msg: %s",
                        data.getHostname(),
                        data.getIpAddress(),
                        data.getCpuUsage(),
                        data.getRamUsage(),
                        data.getDiskUsage(),
                        data.isNetworkConnected() ? "Online" : "Offline",
                        data.getNetworkLatency(),
                        currentStatusMessage
                );
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(null, msg, "PC Performance Status", JOptionPane.INFORMATION_MESSAGE);
                });
            });
            
            popup.add(raiseHandItem);
            popup.add(clearHelpItem);
            popup.addSeparator();
            popup.add(checkStatusItem);
            
            TrayIcon trayIcon = new TrayIcon(image, "MultiLab Client", popup);
            trayIcon.setImageAutoSize(true);
            tray.add(trayIcon);
            System.out.println("SystemTray icon initialized successfully.");
        } catch (Exception e) {
            System.err.println("Error initializing SystemTray: " + e.getMessage());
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
        if (command == null) return;
        
        if (command.startsWith("MSG:")) {
            String announcement = command.substring(4).trim();
            System.out.println("Announcement received: " + announcement);
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(null, 
                        announcement, 
                        "Instructor Announcement", 
                        JOptionPane.INFORMATION_MESSAGE);
            });
            return;
        }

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
