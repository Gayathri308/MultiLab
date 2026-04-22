package com.multilab.common.service;

import com.multilab.common.model.Alert;
import com.multilab.common.util.ConfigLoader;

import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.Toolkit;
import java.awt.Image;
import java.awt.AWTException;
import java.awt.Frame;
import java.awt.Desktop;
import javax.swing.JOptionPane;
import java.util.concurrent.CompletableFuture;

public class DesktopNotificationService {
    
    private static final boolean NOTIFICATIONS_ENABLED = 
            Boolean.parseBoolean(ConfigLoader.getProperty("desktop.notifications.enabled", "true"));
    
    public static void showAlertNotification(Alert alert) {
        if (!NOTIFICATIONS_ENABLED) {
            return;
        }
        
        CompletableFuture.runAsync(() -> {
            try {
                if (SystemTray.isSupported()) {
                    showSystemTrayNotification(alert);
                } else {
                    showDialogNotification(alert);
                }
            } catch (Exception e) {
                System.err.println("Failed to show desktop notification: " + e.getMessage());
            }
        });
    }
    
    private static void showSystemTrayNotification(Alert alert) throws AWTException {
        SystemTray tray = SystemTray.getSystemTray();
        
        Image icon = createNotificationIcon(alert.getSeverity());
        
        TrayIcon trayIcon = new TrayIcon(icon, "MultiLab Alert");
        trayIcon.setImageAutoSize(true);
        trayIcon.setToolTip("MultiLab Monitoring System");
        
        String notificationType = TrayIcon.MessageType.INFO.name();
        switch (alert.getSeverity()) {
            case CRITICAL:
                notificationType = TrayIcon.MessageType.ERROR.name();
                break;
            case HIGH:
                notificationType = TrayIcon.MessageType.WARNING.name();
                break;
            case MEDIUM:
                notificationType = TrayIcon.MessageType.INFO.name();
                break;
            case LOW:
                notificationType = TrayIcon.MessageType.NONE.name();
                break;
        }
        
        trayIcon.displayMessage(
            alert.getHostname() + " - " + alert.getAlertType(),
            alert.getMessage(),
            TrayIcon.MessageType.valueOf(notificationType)
        );
    }
    
    private static void showDialogNotification(Alert alert) {
        Frame frame = new Frame();
        frame.setAlwaysOnTop(true);
        frame.setState(Frame.NORMAL);
        frame.toFront();
        
        String title = String.format("MultiLab Alert [%s]", alert.getSeverity());
        int messageType = JOptionPane.INFORMATION_MESSAGE;
        
        switch (alert.getSeverity()) {
            case CRITICAL:
            case HIGH:
                messageType = JOptionPane.WARNING_MESSAGE;
                break;
            case MEDIUM:
                messageType = JOptionPane.INFORMATION_MESSAGE;
                break;
            case LOW:
                messageType = JOptionPane.PLAIN_MESSAGE;
                break;
        }
        
        String message = String.format(
            "<html><body style='width: 300px; padding: 10px;'>" +
            "<h3 style='color: %s; margin-top: 0;'>%s - %s</h3>" +
            "<p><strong>Computer:</strong> %s</p>" +
            "<p><strong>Alert:</strong> %s</p>" +
            "<p><strong>Message:</strong> %s</p>" +
            "<p><strong>Time:</strong> %s</p>" +
            "</body></html>",
            getSeverityColor(alert.getSeverity()),
            alert.getHostname(), alert.getAlertType(),
            alert.getHostname(),
            alert.getAlertType(),
            alert.getMessage(),
            new java.util.Date(alert.getCreatedAt())
        );
        
        JOptionPane.showMessageDialog(frame, message, title, messageType);
        frame.dispose();
    }
    
    private static Image createNotificationImage(String title, String message) {
        try {
            return Toolkit.getDefaultToolkit().createImage(new byte[0]); // Empty image
        } catch (Exception e) {
            return null;
        }
    }
    
    private static Image createNotificationIcon(Alert.Severity severity) {
        return createNotificationImage("Alert", severity.toString());
    }
    
    private static String getSeverityColor(Alert.Severity severity) {
        switch (severity) {
            case CRITICAL: return "#dc3545";
            case HIGH: return "#fd7e14";
            case MEDIUM: return "#ffc107";
            case LOW: return "#28a745";
            default: return "#6c757d";
        }
    }
    
    public static void showInfoNotification(String title, String message) {
        if (!NOTIFICATIONS_ENABLED) {
            return;
        }
        
        CompletableFuture.runAsync(() -> {
            try {
                if (SystemTray.isSupported()) {
                    SystemTray tray = SystemTray.getSystemTray();
                    Image icon = createNotificationIcon(Alert.Severity.LOW);
                    TrayIcon trayIcon = new TrayIcon(icon, "MultiLab");
                    trayIcon.displayMessage(title, message, TrayIcon.MessageType.INFO);
                }
            } catch (Exception e) {
                System.err.println("Failed to show info notification: " + e.getMessage());
            }
        });
    }
    
    public static boolean isSupported() {
        return NOTIFICATIONS_ENABLED && (SystemTray.isSupported() || Desktop.isDesktopSupported());
    }
}
