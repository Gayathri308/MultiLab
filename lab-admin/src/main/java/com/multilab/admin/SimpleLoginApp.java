package com.multilab.admin;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class SimpleLoginApp extends Application {
    
    @Override
    public void start(Stage stage) throws Exception {
        // Load the original dashboard directly for now
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/dashboard.fxml"));
        Parent root = loader.load();
        
        Scene scene = new Scene(root, 1200, 800);
        scene.getStylesheets().add(getClass().getResource("/view/styles.css").toExternalForm());
        
        stage.setTitle("MultiLab Dashboard");
        stage.setScene(scene);
        stage.setMaximized(true);
        stage.show();
    }
    
    public static void main(String[] args) {
        launch(args);
    }
}
