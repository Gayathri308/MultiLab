package com.multilab.admin.controller;

import com.multilab.admin.model.ComputerModel;
import com.multilab.common.util.Constants;
import com.multilab.common.util.DBConnection;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.VBox;
import java.sql.*;
import java.util.Timer;
import java.util.TimerTask;

public class MainController {

    @FXML private TableView<ComputerModel> pcTable;
    @FXML private TableColumn<ComputerModel, String> colHostname;
    @FXML private TableColumn<ComputerModel, String> colIp;
    @FXML private TableColumn<ComputerModel, String> colStatus;
    @FXML private TableColumn<ComputerModel, Double> colCpu;
    @FXML private TableColumn<ComputerModel, Double> colRam;
    @FXML private TableColumn<ComputerModel, Double> colDisk;
    @FXML private TableColumn<ComputerModel, String> colLastUpdated;
    @FXML private Label statusLabel;
    @FXML private TextField commandField;
    @FXML private VBox mainContainer;
    @FXML private ToggleButton themeToggle;

    private ObservableList<ComputerModel> computerList = FXCollections.observableArrayList();

    public void initialize() {
        // Map table columns to model properties
        colHostname.setCellValueFactory(new PropertyValueFactory<>("hostname"));
        colIp.setCellValueFactory(new PropertyValueFactory<>("ipAddress"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        colCpu.setCellValueFactory(new PropertyValueFactory<>("cpuUsage"));
        colRam.setCellValueFactory(new PropertyValueFactory<>("ramUsage"));
        colDisk.setCellValueFactory(new PropertyValueFactory<>("diskUsage"));
        colLastUpdated.setCellValueFactory(new PropertyValueFactory<>("lastUpdated"));

        pcTable.setItems(computerList);

        // Professional Cell Formatting
        colStatus.setCellFactory(column -> new TableCell<ComputerModel, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    setStyle("");
                } else {
                    setText(item);
                    if (item.equalsIgnoreCase("ACTIVE")) {
                        setStyle("-fx-text-fill: #10b981; -fx-font-weight: bold;");
                    } else {
                        setStyle("-fx-text-fill: #ef4444; -fx-font-weight: bold;");
                    }
                }
            }
        });

        // Format percentages to 1 decimal place
        formatPercentageColumn(colCpu);
        formatPercentageColumn(colRam);
        formatPercentageColumn(colDisk);

        // Auto-refresh every 5 seconds
        Timer timer = new Timer(true);
        timer.scheduleAtFixedRate(new TimerTask() {
            @Override
            public void run() {
                refreshData();
            }
        }, 0, 5000);
    }

    private void formatPercentageColumn(TableColumn<ComputerModel, Double> column) {
        column.setCellFactory(col -> new TableCell<ComputerModel, Double>() {
            @Override
            protected void updateItem(Double item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(String.format("%.1f%%", item));
                }
            }
        });
    }

    @FXML
    public void refreshData() {
        String sql = "SELECT c.hostname, c.ip_address, c.status, c.last_updated, " +
                     "l.cpu_usage, l.ram_usage, l.disk_usage " +
                     "FROM computers c " +
                     "LEFT JOIN (SELECT computer_id, cpu_usage, ram_usage, disk_usage FROM health_logs " +
                     "WHERE id IN (SELECT MAX(id) FROM health_logs GROUP BY computer_id)) l " +
                     "ON c.id = l.computer_id";

        try (Connection conn = DBConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            java.util.List<ComputerModel> tempNodes = new java.util.ArrayList<>();
            while (rs.next()) {
                tempNodes.add(new ComputerModel(
                        rs.getString("hostname"),
                        rs.getString("ip_address"),
                        rs.getString("status"),
                        rs.getDouble("cpu_usage"),
                        rs.getDouble("ram_usage"),
                        rs.getDouble("disk_usage"),
                        rs.getString("last_updated")
                ));
            }
            
            javafx.application.Platform.runLater(() -> {
                computerList.clear();
                computerList.addAll(tempNodes);
                if (!computerList.isEmpty()) {
                    statusLabel.setText("Last sync: " + computerList.size() + " computers.");
                }
            });
        } catch (SQLException e) {
            System.err.println("Database query failed: " + e.getMessage());
            // If it's a lock, clear status
            if (e.getErrorCode() == 90020) {
                 javafx.application.Platform.runLater(() -> statusLabel.setText("Status: DB LOCKED (Try restarting)"));
            }
        }
    }

    @FXML
    public void broadcastCommand() {
        String command = commandField.getText();
        if (command == null || command.isEmpty()) {
            statusLabel.setText("Please enter a command.");
            return;
        }

        ComputerModel selectedPC = pcTable.getSelectionModel().getSelectedItem();
        String targetHostname = (selectedPC != null) ? selectedPC.getHostname() : null;
        String logMsg = (targetHostname != null) ? "Sent to " + targetHostname : "Broadcasted";

        new Thread(() -> {
            try (java.net.Socket socket = new java.net.Socket(Constants.SERVER_IP, Constants.CONTROL_PORT);
                 java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(socket.getOutputStream())) {
                
                com.multilab.common.model.AdminRequest request = new com.multilab.common.model.AdminRequest(
                        com.multilab.common.model.AdminRequest.RequestType.COMMAND, targetHostname, command);
                
                out.writeObject(request);
                out.flush();
                
                javafx.application.Platform.runLater(() -> {
                    statusLabel.setText(logMsg + ": " + command);
                    commandField.clear();
                });
            } catch (Exception e) {
                javafx.application.Platform.runLater(() -> statusLabel.setText("Operation Failed: " + e.getMessage()));
                e.printStackTrace();
            }
        }).start();
    }

    @FXML
    public void sendFile() {
        javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
        fileChooser.setTitle("Select File to Distribute");
        java.io.File selectedFile = fileChooser.showOpenDialog(mainContainer.getScene().getWindow());

        if (selectedFile != null) {
            ComputerModel selectedPC = pcTable.getSelectionModel().getSelectedItem();
            String targetHostname = (selectedPC != null) ? selectedPC.getHostname() : null;
            String logMsg = (targetHostname != null) ? "File sent to " + targetHostname : "File distributed";

            new Thread(() -> {
                try {
                    byte[] fileContent = java.nio.file.Files.readAllBytes(selectedFile.toPath());
                    com.multilab.common.model.FileData fileData = new com.multilab.common.model.FileData(selectedFile.getName(), fileContent);
                    
                    com.multilab.common.model.AdminRequest request = new com.multilab.common.model.AdminRequest(
                            com.multilab.common.model.AdminRequest.RequestType.FILE, targetHostname, fileData);

                    try (java.net.Socket socket = new java.net.Socket(Constants.SERVER_IP, Constants.CONTROL_PORT);
                         java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(socket.getOutputStream())) {
                        
                        out.writeObject(request);
                        out.flush();

                        javafx.application.Platform.runLater(() -> 
                            statusLabel.setText(logMsg + ": " + selectedFile.getName()));
                    }
                } catch (Exception e) {
                    javafx.application.Platform.runLater(() -> 
                        statusLabel.setText("File operation failed: " + e.getMessage()));
                    e.printStackTrace();
                }
            }).start();
        }
    }

    @FXML
    public void toggleTheme() {
        if (themeToggle.isSelected()) {
            mainContainer.getStyleClass().add("dark-mode");
            themeToggle.setText("Light Mode");
        } else {
            mainContainer.getStyleClass().remove("dark-mode");
            themeToggle.setText("Dark Mode");
        }
    }
}
