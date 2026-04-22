package com.multilab.admin;

import com.multilab.common.util.Constants;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

import java.io.IOException;

public class LoginApp extends Application {
    
    private static Stage primaryStage;
    
    @Override
    public void start(Stage stage) throws IOException {
        primaryStage = stage;
        showLoginScreen();
    }
    
    public static void showLoginScreen() {
        try {
            FXMLLoader loader = new FXMLLoader(LoginApp.class.getResource("/view/login.fxml"));
            Parent root = loader.load();
            
            Scene scene = new Scene(root, 1200, 800);
            scene.getStylesheets().add(LoginApp.class.getResource("/view/enhanced_styles.css").toExternalForm());
            
            primaryStage.setTitle("MultiLab - Login");
            primaryStage.setScene(scene);
            primaryStage.setMaximized(true);
            primaryStage.show();
            
        } catch (IOException e) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Error");
            alert.setHeaderText("Failed to load login screen");
            alert.setContentText("Could not load login interface: " + e.getMessage());
            alert.showAndWait();
        }
    }
    
    public static void showDashboard(String authToken, com.multilab.common.model.User user) {
        try {
            FXMLLoader loader = new FXMLLoader(LoginApp.class.getResource("/view/dashboard.fxml"));
            Parent root = loader.load();
            
            // Dashboard will be shown without complex authentication for now
            // This provides basic functionality while we fix authentication
            
            Scene scene = new Scene(root, 1200, 800);
            scene.getStylesheets().add(LoginApp.class.getResource("/view/enhanced_styles.css").toExternalForm());
            
            primaryStage.setTitle("MultiLab - Dashboard");
            primaryStage.setScene(scene);
            primaryStage.setMaximized(true);
            
        } catch (IOException e) {
            Alert alert = new Alert(Alert.AlertType.ERROR);
            alert.setTitle("Error");
            alert.setHeaderText("Failed to load dashboard");
            alert.setContentText("Could not load dashboard interface: " + e.getMessage());
            alert.showAndWait();
        }
    }
    
    public static void logout() {
        showLoginScreen();
    }
    
    public static void main(String[] args) {
        launch(args);
    }
}
