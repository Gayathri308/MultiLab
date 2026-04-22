package com.multilab.admin;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class DashboardApp extends Application {

    @Override
    public void start(Stage primaryStage) throws Exception {
        Parent root = FXMLLoader.load(getClass().getResource("/view/dashboard.fxml"));
        primaryStage.setTitle("Centralized Lab Monitor - Admin Dashboard");
        primaryStage.setScene(new Scene(root));
        
        // Force window to stay maximized and prevent un-maximizing in background
        primaryStage.setMaximized(true);
        primaryStage.maximizedProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal) {
                javafx.application.Platform.runLater(() -> primaryStage.setMaximized(true));
            }
        });

        // Prevent minimizing to taskbar
        primaryStage.iconifiedProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal) {
                javafx.application.Platform.runLater(() -> primaryStage.setIconified(false));
            }
        });

        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
