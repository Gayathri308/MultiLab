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
import javafx.application.Platform;

public class MainController {

    @FXML private TableView<ComputerModel> pcTable;
    @FXML private TableColumn<ComputerModel, String> colHostname;
    @FXML private TableColumn<ComputerModel, String> colIp;
    @FXML private TableColumn<ComputerModel, String> colStatus;
    @FXML private TableColumn<ComputerModel, Double> colCpu;
    @FXML private TableColumn<ComputerModel, Double> colRam;
    @FXML private TableColumn<ComputerModel, Double> colDisk;
    @FXML private TableColumn<ComputerModel, String> colLastMessage;
    @FXML private TableColumn<ComputerModel, String> colLastUpdated;
    @FXML private Label statusLabel;
    @FXML private TextField commandField;
    @FXML private VBox mainContainer;
    @FXML private ToggleButton themeToggle;
    @FXML private VBox chatHistoryBox;
    @FXML private TextField chatInputField;
    @FXML private ScrollPane chatScrollPane;

    private ObservableList<ComputerModel> computerList = FXCollections.observableArrayList();

    public void initialize() {
        // Map table columns to model properties
        colHostname.setCellValueFactory(new PropertyValueFactory<>("hostname"));
        colIp.setCellValueFactory(new PropertyValueFactory<>("ipAddress"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        colCpu.setCellValueFactory(new PropertyValueFactory<>("cpuUsage"));
        colRam.setCellValueFactory(new PropertyValueFactory<>("ramUsage"));
        colDisk.setCellValueFactory(new PropertyValueFactory<>("diskUsage"));
        colLastMessage.setCellValueFactory(new PropertyValueFactory<>("lastMessage"));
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

        // Initialize Chatbot with a welcome message
        addBotMessage("Hello Admin! I am your Lab Assistant. How can I help you today with errors or computer issues?");
    }

    private void addBotMessage(String message) {
        javafx.application.Platform.runLater(() -> {
            Label label = new Label("AI: " + message);
            label.getStyleClass().addAll("message-bubble", "bot-bubble");
            label.setWrapText(true);
            chatHistoryBox.getChildren().add(label);
            chatScrollPane.setVvalue(1.0);
        });
    }

    private void addUserMessage(String message) {
        Label label = new Label("You: " + message);
        label.getStyleClass().addAll("message-bubble", "user-bubble");
        label.setWrapText(true);
        chatHistoryBox.getChildren().add(label);
        chatScrollPane.setVvalue(1.0);
    }

    @FXML
    public void handleChatMessage() {
        String userText = chatInputField.getText();
        if (userText == null || userText.trim().isEmpty()) return;

        addUserMessage(userText);
        chatInputField.clear();

        // Simple Diagnostic Logic
        String response = getChatbotResponse(userText.toLowerCase());
        
        // Simulate thinking delay
        new Thread(() -> {
            try { Thread.sleep(500); } catch (InterruptedException e) {}
            addBotMessage(response);
        }).start();
    }

    private String getChatbotResponse(String input) {
        if (input.contains("connect") || input.contains("offline") || input.contains("down")) {
            return "Connection Issues? Check: 1. Is the student's PC on the same LAN? 2. Is the IP in config.properties correct? 3. Is Windows Firewall blocking port 8888?";
        } else if (input.contains("install") || input.contains("software") || input.contains("deploy")) {
            return "Deployment Tips: Ensure you select a valid .exe or .msi file. For .msi, I use silent flags automatically. If it fails, check if the client has admin rights.";
        } else if (input.contains("cpu") || input.contains("high usage") || input.contains("ram")) {
            return "Performance Alert: High CPU/RAM usually means a heavy process or malware. You can use the 'Execute Broadcast' with 'tasklist' to see what's running.";
        } else if (input.contains("file") || input.contains("transfer")) {
            return "File Transfer: Files are saved in the 'received_files' folder on the client's desktop/directory. Check disk space if it fails.";
        } else if (input.contains("help") || input.contains("error")) {
            return "I can help with: Connection failures, Software installation errors, Performance monitoring, and Command execution issues. What's wrong?";
        } else {
            return "I'm not sure about that. Try asking about 'connection', 'installation', 'high cpu', or 'how to send files'.";
        }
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
    @SuppressWarnings("unchecked")
    public void refreshData() {
        new Thread(() -> {
            try (java.net.Socket socket = new java.net.Socket(Constants.SERVER_IP, Constants.CONTROL_PORT);
                 java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(socket.getOutputStream());
                 java.io.ObjectInputStream in = new java.io.ObjectInputStream(socket.getInputStream())) {
                
                com.multilab.common.model.AdminRequest request = new com.multilab.common.model.AdminRequest(
                        com.multilab.common.model.AdminRequest.RequestType.GET_DATA, null, null);
                
                out.writeObject(request);
                out.flush();

                Object response = in.readObject();
                if (response instanceof java.util.List) {
                    java.util.List<com.multilab.common.model.ComputerStatus> stats = (java.util.List<com.multilab.common.model.ComputerStatus>) response;
                    
                    java.util.List<ComputerModel> tempNodes = new java.util.ArrayList<>();
                    for (com.multilab.common.model.ComputerStatus s : stats) {
                        tempNodes.add(new ComputerModel(
                                s.getHostname(),
                                s.getIpAddress(),
                                s.getStatus(),
                                s.getCpuUsage(),
                                s.getRamUsage(),
                                s.getDiskUsage(),
                                s.getLastUpdated(),
                                s.getLastMessage()
                        ));
                    }
                    
                    javafx.application.Platform.runLater(() -> {
                        computerList.clear();
                        computerList.addAll(tempNodes);
                        statusLabel.setText("Last sync: " + computerList.size() + " computers (Live from Server)");
                    });
                }
            } catch (Exception e) {
                javafx.application.Platform.runLater(() -> statusLabel.setText("Status: Server Unreachable (" + e.getMessage() + ")"));
            }
        }).start();
    }

    private String showTargetSelector(String title) {
        java.util.List<String> options = new java.util.ArrayList<>();
        options.add("EVERYONE (Broadcast)");
        for (ComputerModel m : computerList) {
            options.add(m.getHostname());
        }

        javafx.scene.control.ChoiceDialog<String> dialog = new javafx.scene.control.ChoiceDialog<>("EVERYONE (Broadcast)", options);
        dialog.initOwner(mainContainer.getScene().getWindow());
        dialog.setTitle(title);
        dialog.setHeaderText("Choose target system(s)");
        dialog.setContentText("Select Computer:");
        
        // Add dark mode support to dialog
        if (mainContainer.getStyleClass().contains("dark-mode")) {
            dialog.getDialogPane().getStyleClass().add("dark-mode");
            dialog.getDialogPane().getStylesheets().add(getClass().getResource("/view/styles.css").toExternalForm());
        }

        java.util.Optional<String> result = dialog.showAndWait();
        
        if (result.isPresent()) {
            String selected = result.get();
            return selected.equals("EVERYONE (Broadcast)") ? null : selected;
        }
        return "CANCELLED";
    }

    @FXML
    public void broadcastCommand() {
        String command = commandField.getText();
        if (command == null || command.isEmpty()) {
            statusLabel.setText("Please enter a command.");
            return;
        }

        String targetHostname = showTargetSelector("Execute Command");
        if ("CANCELLED".equals(targetHostname)) return;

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
        javafx.stage.Stage stage = (javafx.stage.Stage) mainContainer.getScene().getWindow();
        java.io.File selectedFile = fileChooser.showOpenDialog(stage);
        
        // Re-ensure maximized after file chooser closes
        stage.setMaximized(true);

        if (selectedFile != null) {
            String targetHostname = showTargetSelector("Send File");
            if ("CANCELLED".equals(targetHostname)) return;
            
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

    @FXML
    public void deploySoftware() {
        javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
        fileChooser.setTitle("Select Software to Deploy & Install");
        fileChooser.getExtensionFilters().addAll(
            new javafx.stage.FileChooser.ExtensionFilter("Installers", "*.exe", "*.msi", "*.bat", "*.sh")
        );
        javafx.stage.Stage stage = (javafx.stage.Stage) mainContainer.getScene().getWindow();
        java.io.File selectedFile = fileChooser.showOpenDialog(stage);
        
        // Re-ensure maximized after file chooser closes
        stage.setMaximized(true);

        if (selectedFile != null) {
            String targetHostname = showTargetSelector("Deploy & Install Software");
            if ("CANCELLED".equals(targetHostname)) return;

            String logMsg = (targetHostname != null) ? "Deploying to " + targetHostname : "Deploying to ALL connected systems";

            new Thread(() -> {
                try {
                    byte[] fileContent = java.nio.file.Files.readAllBytes(selectedFile.toPath());
                    com.multilab.common.model.FileData fileData = new com.multilab.common.model.FileData(selectedFile.getName(), fileContent, true);
                    
                    com.multilab.common.model.AdminRequest request = new com.multilab.common.model.AdminRequest(
                            com.multilab.common.model.AdminRequest.RequestType.INSTALL, targetHostname, fileData);

                    try (java.net.Socket socket = new java.net.Socket(Constants.SERVER_IP, Constants.CONTROL_PORT);
                         java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(socket.getOutputStream())) {
                        
                        out.writeObject(request);
                        out.flush();

                        javafx.application.Platform.runLater(() -> 
                            statusLabel.setText(logMsg + ": " + selectedFile.getName()));
                    }
                } catch (Exception e) {
                    javafx.application.Platform.runLater(() -> 
                        statusLabel.setText("Deployment failed: " + e.getMessage()));
                    e.printStackTrace();
                }
            }).start();
        }
    }
}
