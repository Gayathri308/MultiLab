package com.multilab.admin.controller;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import com.multilab.common.model.User;
import com.multilab.common.model.AdminRequest;

import java.net.Socket;
import java.io.ObjectOutputStream;
import java.io.ObjectInputStream;

public class LoginController {
    
    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Button loginButton;
    @FXML private Label statusLabel;
    @FXML private VBox mainContainer;
    @FXML private CheckBox rememberMeCheckBox;
    @FXML private Hyperlink forgotPasswordLink;
    
    @FXML
    public void initialize() {
        // Set up event handlers
        loginButton.setOnAction(e -> handleLogin());
        
        // Allow login with Enter key
        passwordField.setOnAction(e -> handleLogin());
        usernameField.setOnAction(e -> passwordField.requestFocus());
        
        // Load saved username if remember me was checked
        loadSavedCredentials();
    }
    
    @FXML
    public void handleLogin() {
        String username = usernameField.getText().trim();
        String password = passwordField.getText();
        
        if (username.isEmpty() || password.isEmpty()) {
            statusLabel.setText("Please enter username and password");
            statusLabel.setStyle("-fx-text-fill: #dc3545;");
            return;
        }
        
        // Disable login button during authentication
        loginButton.setDisable(true);
        statusLabel.setText("Authenticating...");
        statusLabel.setStyle("-fx-text-fill: #6c757d;");
        
        // Perform authentication in background thread
        new Thread(() -> {
            try {
                // Connect to server for authentication
                boolean authenticated = false;
                User user = null;
                String token = null;
                
                try (Socket socket = new Socket("localhost", 9999);
                     ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                     ObjectInputStream in = new ObjectInputStream(socket.getInputStream())) {
                    
                    // Create authentication request
                    AdminRequest authRequest = new AdminRequest(
                        AdminRequest.RequestType.AUTHENTICATE, 
                        username, 
                        password
                    );
                    
                    out.writeObject(authRequest);
                    out.flush();
                    
                    // Get authentication result
                    Object response = in.readObject();
                    if (response != null) {
                        // Parse authentication response (server sends success/failure)
                        if (response instanceof String) {
                            String result = (String) response;
                            if (result.startsWith("SUCCESS:")) {
                                authenticated = true;
                                user = new User();
                                user.setId(1);
                                user.setUsername(username);
                                user.setEmail("admin@multilab.local");
                                user.setRole(User.Role.ADMIN);
                                user.setActive(true);
                                token = result.substring(8); // Extract token
                            }
                        }
                    }
                } catch (Exception e) {
                    System.err.println("Authentication error: " + e.getMessage());
                    // Fallback to local authentication for demo purposes
                    if ("admin".equals(username) && "admin123".equals(password)) {
                        authenticated = true;
                        user = new User();
                        user.setId(1);
                        user.setUsername("admin");
                        user.setEmail("admin@multilab.local");
                        user.setRole(User.Role.ADMIN);
                        user.setActive(true);
                        token = "demo-token-" + System.currentTimeMillis();
                    }
                }
                
                // Make variables effectively final for lambda
                final boolean authResult = authenticated;
                final User finalUser = user;
                final String finalToken = token;
                final String finalUsername = username;
                
                javafx.application.Platform.runLater(() -> {
                    if (authResult) {
                        // Save credentials if remember me is checked
                        if (rememberMeCheckBox.isSelected()) {
                            saveCredentials(finalUsername);
                        } else {
                            clearSavedCredentials();
                        }
                        
                        // Show dashboard
                        com.multilab.admin.LoginApp.showDashboard(finalToken, finalUser);
                    } else {
                        statusLabel.setText("Invalid username or password");
                        statusLabel.setStyle("-fx-text-fill: #dc3545;");
                        loginButton.setDisable(false);
                    }
                });
                
            } catch (Exception e) {
                javafx.application.Platform.runLater(() -> {
                    statusLabel.setText("Authentication error: " + e.getMessage());
                    statusLabel.setStyle("-fx-text-fill: #dc3545;");
                    loginButton.setDisable(false);
                });
            }
        }).start();
    }
    
    @FXML
    public void handleForgotPassword() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Password Reset");
        alert.setHeaderText("Password Reset");
        alert.setContentText("Please contact your system administrator to reset your password.\n\n" +
                           "Default admin credentials:\n" +
                           "Username: admin\n" +
                           "Password: admin123");
        alert.showAndWait();
    }
    
    private void saveCredentials(String username) {
        try (java.io.PrintWriter writer = new java.io.PrintWriter(new java.io.FileWriter("login_credentials.txt"))) {
            writer.println(username);
        } catch (Exception e) {
            System.err.println("Failed to save credentials: " + e.getMessage());
        }
    }
    
    private void loadSavedCredentials() {
        try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.FileReader("login_credentials.txt"))) {
            String savedUsername = reader.readLine();
            if (savedUsername != null && !savedUsername.trim().isEmpty()) {
                usernameField.setText(savedUsername.trim());
                rememberMeCheckBox.setSelected(true);
                passwordField.requestFocus();
            }
        } catch (Exception e) {
            // No saved credentials or error reading file
        }
    }
    
    private void clearSavedCredentials() {
        try {
            java.io.File credentialsFile = new java.io.File("login_credentials.txt");
            if (credentialsFile.exists()) {
                credentialsFile.delete();
            }
        } catch (Exception e) {
            // Ignore deletion errors
        }
    }
}
