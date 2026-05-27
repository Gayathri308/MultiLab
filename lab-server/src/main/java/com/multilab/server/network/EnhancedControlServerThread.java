package com.multilab.server.network;

import com.multilab.common.model.AdminRequest;
import com.multilab.common.model.Alert;
import com.multilab.common.model.User;
import com.multilab.common.model.AuditLog;
import com.multilab.common.util.Constants;
import com.multilab.server.service.HealthService;
import com.multilab.server.service.AlertService;
import com.multilab.server.service.AuthService;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;

public class EnhancedControlServerThread extends Thread {
    
    private final HealthService healthService;
    private final AlertService alertService;
    private final AuthService authService;
    
    public EnhancedControlServerThread(HealthService healthService, AlertService alertService, AuthService authService) {
        this.healthService = healthService;
        this.alertService = alertService;
        this.authService = authService;
    }
    
    @Override
    public void run() {
        try (ServerSocket controlSocket = new ServerSocket(Constants.CONTROL_PORT)) {
            System.out.println("Enhanced Control Server started on port " + Constants.CONTROL_PORT);
            
            while (true) {
                Socket clientSocket = controlSocket.accept();
                System.out.println("Admin client connected: " + clientSocket.getInetAddress());
                
                new Thread(() -> handleAdminClient(clientSocket)).start();
            }
        } catch (Exception e) {
            System.err.println("Control server error: " + e.getMessage());
        }
    }
    
    private void handleAdminClient(Socket clientSocket) {
        try (ObjectInputStream in = new ObjectInputStream(clientSocket.getInputStream());
             ObjectOutputStream out = new ObjectOutputStream(clientSocket.getOutputStream())) {
            
            Object request = in.readObject();
            
            if (request instanceof AdminRequest) {
                AdminRequest adminRequest = (AdminRequest) request;
                String clientIP = clientSocket.getInetAddress().getHostAddress();
                
                switch (adminRequest.getType()) {
                    case GET_DATA:
                        handleGetDataRequest(out, clientIP);
                        break;
                        
                    case COMMAND:
                        handleCommandRequest(adminRequest, out, clientIP);
                        break;
                        
                    case FILE:
                        handleFileRequest(adminRequest, out, clientIP);
                        break;
                        
                    case INSTALL:
                        handleInstallRequest(adminRequest, out, clientIP);
                        break;
                        
                    case AUTHENTICATE:
                        handleAuthRequest(adminRequest, out, clientIP);
                        break;
                        
                    case GET_ALERTS:
                        handleGetAlertsRequest(out, clientIP);
                        break;
                        
                    case RESOLVE_ALERT:
                        handleResolveAlertRequest(adminRequest, out, clientIP);
                        break;
                        
                    case GET_USERS:
                        handleGetUsersRequest(out, clientIP);
                        break;
                        
                    case CREATE_USER:
                        handleCreateUserRequest(adminRequest, out, clientIP);
                        break;
                        
                    case UPDATE_USER:
                        handleUpdateUserRequest(adminRequest, out, clientIP);
                        break;
                        
                    case DELETE_USER:
                        handleDeleteUserRequest(adminRequest, out, clientIP);
                        break;
                        
                    case GET_AUDIT_LOGS:
                        handleGetAuditLogsRequest(out, clientIP);
                        break;
                        
                    case GET_ANALYTICS:
                        handleGetAnalyticsRequest(out, clientIP);
                        break;

                    case GET_POWER_SCHEDULES:
                        handleGetPowerSchedulesRequest(out, clientIP);
                        break;
                        
                    case SAVE_POWER_SCHEDULE:
                        handleSavePowerScheduleRequest(adminRequest, out, clientIP);
                        break;
                        
                    case DELETE_POWER_SCHEDULE:
                        handleDeletePowerScheduleRequest(adminRequest, out, clientIP);
                        break;
                        
                    default:
                        out.writeObject("Unknown request type");
                }
            }
            
        } catch (Exception e) {
            System.err.println("Error handling admin client: " + e.getMessage());
        } finally {
            try {
                clientSocket.close();
            } catch (Exception e) {
                System.err.println("Error closing client socket: " + e.getMessage());
            }
        }
    }
    
    private void handleGetDataRequest(ObjectOutputStream out, String clientIP) throws Exception {
        List<com.multilab.common.model.ComputerStatus> computers = healthService.getAllComputers();
        out.writeObject(computers);
        out.flush();
    }
    
    private void handleCommandRequest(AdminRequest request, ObjectOutputStream out, String clientIP) throws Exception {
        String targetHostname = request.getTargetHostname();
        String command = (String) request.getPayload();
        
        // Log the command execution
        authService.logAuditAction(null, "ADMIN", "EXECUTE_COMMAND", targetHostname, command, clientIP);
        
        // Send command to target client(s)
        ClientManager.sendCommandToClient(targetHostname, command);
        
        out.writeObject("Command sent successfully");
        out.flush();
    }
    
    private void handleFileRequest(AdminRequest request, ObjectOutputStream out, String clientIP) throws Exception {
        String targetHostname = request.getTargetHostname();
        com.multilab.common.model.FileData fileData = (com.multilab.common.model.FileData) request.getPayload();
        
        // Log the file transfer
        authService.logAuditAction(null, "ADMIN", "SEND_FILE", targetHostname, 
                                 "File: " + fileData.getFileName(), clientIP);
        
        // Send file to target client(s)
        ClientManager.sendFileToClient(targetHostname, fileData);
        
        out.writeObject("File sent successfully");
        out.flush();
    }
    
    private void handleInstallRequest(AdminRequest request, ObjectOutputStream out, String clientIP) throws Exception {
        String targetHostname = request.getTargetHostname();
        com.multilab.common.model.FileData fileData = (com.multilab.common.model.FileData) request.getPayload();
        
        // Log the deployment
        authService.logAuditAction(null, "ADMIN", "DEPLOY_SOFTWARE", targetHostname, 
                                 "Software: " + fileData.getFileName(), clientIP);
        
        // Send installation file to target client(s)
        ClientManager.sendFileToClient(targetHostname, fileData);
        
        out.writeObject("Deployment initiated successfully");
        out.flush();
    }
    
    private void handleAuthRequest(AdminRequest request, ObjectOutputStream out, String clientIP) throws Exception {
        String username = request.getTargetHostname();
        String password = (String) request.getPayload();
        
        AuthService.AuthResult authResult = authService.authenticate(username, password, clientIP);
        out.writeObject(authResult);
        out.flush();
    }
    
    private void handleGetAlertsRequest(ObjectOutputStream out, String clientIP) throws Exception {
        List<Alert> alerts = alertService.getActiveAlerts();
        out.writeObject(alerts);
        out.flush();
    }
    
    private void handleResolveAlertRequest(AdminRequest request, ObjectOutputStream out, String clientIP) throws Exception {
        try {
            int alertId = (Integer) request.getPayload();
            // Note: In a real implementation, you'd get the user ID from the authenticated session
            int userId = 1; // Placeholder
            
            alertService.resolveAlert(alertId, userId);
            
            // Log the alert resolution
            authService.logAuditAction(userId, "ADMIN", "RESOLVE_ALERT", null, 
                                     "Alert ID: " + alertId, clientIP);
            
            out.writeObject("Alert resolved successfully");
        } catch (Exception e) {
            out.writeObject("Failed to resolve alert: " + e.getMessage());
        }
        out.flush();
    }
    
    private void handleGetUsersRequest(ObjectOutputStream out, String clientIP) throws Exception {
        List<User> users = authService.getAllUsers();
        out.writeObject(users);
        out.flush();
    }
    
    private void handleCreateUserRequest(AdminRequest request, ObjectOutputStream out, String clientIP) throws Exception {
        try {
            // Parse user data from request
            String[] userData = ((String) request.getPayload()).split(",");
            String username = userData[0];
            String password = userData[1];
            String email = userData[2];
            User.Role role = User.Role.valueOf(userData[3]);
            int createdBy = 1; // Placeholder - should come from authenticated session
            
            boolean success = authService.createUser(username, password, email, role, createdBy);
            
            if (success) {
                authService.logAuditAction(createdBy, "ADMIN", "CREATE_USER", username, 
                                         "Role: " + role, clientIP);
                out.writeObject("User created successfully");
            } else {
                out.writeObject("Failed to create user - user may already exist");
            }
        } catch (Exception e) {
            out.writeObject("Failed to create user: " + e.getMessage());
        }
        out.flush();
    }
    
    private void handleUpdateUserRequest(AdminRequest request, ObjectOutputStream out, String clientIP) throws Exception {
        try {
            String[] userData = ((String) request.getPayload()).split(",");
            int userId = Integer.parseInt(userData[0]);
            String email = userData[1];
            User.Role role = User.Role.valueOf(userData[2]);
            int updatedBy = 1; // Placeholder
            
            boolean success = authService.updateUser(userId, email, role, updatedBy);
            
            if (success) {
                authService.logAuditAction(updatedBy, "ADMIN", "UPDATE_USER", String.valueOf(userId), 
                                         "Email: " + email + ", Role: " + role, clientIP);
                out.writeObject("User updated successfully");
            } else {
                out.writeObject("Failed to update user");
            }
        } catch (Exception e) {
            out.writeObject("Failed to update user: " + e.getMessage());
        }
        out.flush();
    }
    
    private void handleDeleteUserRequest(AdminRequest request, ObjectOutputStream out, String clientIP) throws Exception {
        try {
            int userId = (Integer) request.getPayload();
            int deletedBy = 1; // Placeholder
            
            boolean success = authService.deleteUser(userId, deletedBy);
            
            if (success) {
                authService.logAuditAction(deletedBy, "ADMIN", "DELETE_USER", String.valueOf(userId), 
                                         "User deactivated", clientIP);
                out.writeObject("User deactivated successfully");
            } else {
                out.writeObject("Failed to deactivate user - may be last admin or user not found");
            }
        } catch (Exception e) {
            out.writeObject("Failed to deactivate user: " + e.getMessage());
        }
        out.flush();
    }
    
    private void handleGetAuditLogsRequest(ObjectOutputStream out, String clientIP) throws Exception {
        // This would need to be implemented in AuthService
        // For now, return empty list
        out.writeObject(new java.util.ArrayList<AuditLog>());
        out.flush();
    }
    
    private void handleGetAnalyticsRequest(ObjectOutputStream out, String clientIP) throws Exception {
        // This would need to be implemented in a separate AnalyticsService
        // For now, return basic analytics
        java.util.Map<String, Object> analytics = new java.util.HashMap<>();
        
        // Get system statistics
        List<com.multilab.common.model.ComputerStatus> computers = healthService.getAllComputers();
        long activeCount = computers.stream().filter(c -> "ACTIVE".equals(c.getStatus())).count();
        long downCount = computers.size() - activeCount;
        
        analytics.put("totalSystems", computers.size());
        analytics.put("activeSystems", activeCount);
        analytics.put("downSystems", downCount);
        analytics.put("activeAlerts", alertService.getActiveAlerts().size());
        
        // Calculate averages
        if (!computers.isEmpty()) {
            double avgCpu = computers.stream().mapToDouble(com.multilab.common.model.ComputerStatus::getCpuUsage).average().orElse(0.0);
            double avgRam = computers.stream().mapToDouble(com.multilab.common.model.ComputerStatus::getRamUsage).average().orElse(0.0);
            double avgDisk = computers.stream().mapToDouble(com.multilab.common.model.ComputerStatus::getDiskUsage).average().orElse(0.0);
            
            analytics.put("avgCpuUsage", avgCpu);
            analytics.put("avgRamUsage", avgRam);
            analytics.put("avgDiskUsage", avgDisk);
        }
        
        out.writeObject(analytics);
        out.flush();
    }

    private void handleGetPowerSchedulesRequest(ObjectOutputStream out, String clientIP) throws Exception {
        List<com.multilab.common.model.PowerSchedule> schedules = healthService.getPowerSchedules();
        out.writeObject(schedules);
        out.flush();
    }
    
    private void handleSavePowerScheduleRequest(AdminRequest request, ObjectOutputStream out, String clientIP) throws Exception {
        try {
            com.multilab.common.model.PowerSchedule schedule = (com.multilab.common.model.PowerSchedule) request.getPayload();
            boolean success = healthService.savePowerSchedule(schedule);
            if (success) {
                authService.logAuditAction(null, "ADMIN", "SAVE_POWER_SCHEDULE", 
                                         schedule.getActionType() + " at " + schedule.getScheduleTime(), 
                                         "Days: " + schedule.getDaysOfWeek() + ", Enabled: " + schedule.isEnabled(), clientIP);
                out.writeObject("Schedule saved successfully");
            } else {
                out.writeObject("Failed to save schedule");
            }
        } catch (Exception e) {
            out.writeObject("Failed to save schedule: " + e.getMessage());
        }
        out.flush();
    }
    
    private void handleDeletePowerScheduleRequest(AdminRequest request, ObjectOutputStream out, String clientIP) throws Exception {
        try {
            int scheduleId = (Integer) request.getPayload();
            boolean success = healthService.deletePowerSchedule(scheduleId);
            if (success) {
                authService.logAuditAction(null, "ADMIN", "DELETE_POWER_SCHEDULE", 
                                         String.valueOf(scheduleId), "Deleted schedule ID: " + scheduleId, clientIP);
                out.writeObject("Schedule deleted successfully");
            } else {
                out.writeObject("Failed to delete schedule");
            }
        } catch (Exception e) {
            out.writeObject("Failed to delete schedule: " + e.getMessage());
        }
        out.flush();
    }
}
