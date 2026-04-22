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
        
        // Start maximized, but allow normal maximize/minimize behavior.
        primaryStage.setMaximized(true);

        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
