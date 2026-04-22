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
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URI;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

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
        addBotMessage("Hello Admin! I am your MultiLab AI Assistant (Llama 3 8B). How can I help you today?");
    }

    private Label addBotMessage(String text) {
        VBox bubble = new VBox(5);
        bubble.getStyleClass().addAll("message-bubble", "bot-bubble");
        bubble.setMaxWidth(280);
        
        Label contentLabel = new Label(text);
        contentLabel.setWrapText(true);
        contentLabel.getStyleClass().add("message-content");
        
        Button copyBtn = new Button("Copy");
        copyBtn.getStyleClass().add("copy-btn");
        copyBtn.setOnAction(e -> {
            copyToClipboard(contentLabel.getText());
            copyBtn.setText("Copied!");
            new Timer(true).schedule(new TimerTask() {
                @Override public void run() { Platform.runLater(() -> copyBtn.setText("Copy")); }
            }, 2000);
        });
        
        bubble.getChildren().addAll(contentLabel, copyBtn);
        
        Platform.runLater(() -> {
            chatHistoryBox.getChildren().add(bubble);
            chatScrollPane.setVvalue(1.0);
        });
        return contentLabel;
    }

    private void addUserMessage(String message) {
        VBox bubble = new VBox(5);
        bubble.getStyleClass().addAll("message-bubble", "user-bubble");
        bubble.setMaxWidth(280);
        bubble.setAlignment(javafx.geometry.Pos.TOP_RIGHT);
        
        Label contentLabel = new Label(message);
        contentLabel.setWrapText(true);
        contentLabel.getStyleClass().add("message-content-user");
        
        Button copyBtn = new Button("Copy");
        copyBtn.getStyleClass().add("copy-btn-user");
        copyBtn.setOnAction(e -> {
            copyToClipboard(message);
            copyBtn.setText("Copied!");
            new Timer(true).schedule(new TimerTask() {
                @Override public void run() { Platform.runLater(() -> copyBtn.setText("Copy")); }
            }, 2000);
        });
        
        bubble.getChildren().addAll(contentLabel, copyBtn);
        
        chatHistoryBox.getChildren().add(bubble);
        chatScrollPane.setVvalue(1.0);
    }

    private void copyToClipboard(String text) {
        javafx.scene.input.Clipboard clipboard = javafx.scene.input.Clipboard.getSystemClipboard();
        javafx.scene.input.ClipboardContent content = new javafx.scene.input.ClipboardContent();
        content.putString(text);
        clipboard.setContent(content);
    }

    @FXML
    public void handleChatMessage() {
        String userText = chatInputField.getText();
        if (userText == null || userText.trim().isEmpty()) return;

        addUserMessage(userText);
        chatInputField.clear();

        // Add a "Thinking..." indicator
        Label thinkingLabel = addBotMessage("AI is thinking...");

        new Thread(() -> {
            String aiResponse = fetchAIResponse(userText);
            Platform.runLater(() -> {
                // Update the thinking bubble with the actual response
                thinkingLabel.setText(aiResponse);
            });
        }).start();
    }

    private String fetchAIResponse(String userInput) {
        if (Constants.HF_API_KEY == null || Constants.HF_API_KEY.isEmpty() || Constants.HF_API_KEY.equals("YOUR_HUGGINGFACE_API_KEY")) {
            return "Please configure your Hugging Face API Key in config.properties to enable the AI.";
        }

        try {
            HttpClient client = HttpClient.newHttpClient();
            
            JsonObject body = new JsonObject();
            body.addProperty("model", Constants.HF_MODEL_ID);

            JsonArray messages = new JsonArray();
            JsonObject systemMessage = new JsonObject();
            systemMessage.addProperty("role", "system");
            systemMessage.addProperty("content", "You are the MultiLab AI Assistant. Help the admin with lab IT issues concisely.");
            messages.add(systemMessage);

            JsonObject userMessage = new JsonObject();
            userMessage.addProperty("role", "user");
            userMessage.addProperty("content", userInput);
            messages.add(userMessage);

            body.add("messages", messages);
            body.addProperty("max_tokens", 500);
            body.addProperty("temperature", 0.7);

            HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(Constants.HF_CHAT_URL))
                .header("Authorization", "Bearer " + Constants.HF_API_KEY)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(new Gson().toJson(body)))
                .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() == 200) {
                JsonElement parsed = new Gson().fromJson(response.body(), JsonElement.class);
                if (parsed.isJsonObject()) {
                    JsonObject root = parsed.getAsJsonObject();
                    JsonArray choices = root.getAsJsonArray("choices");
                    if (choices != null && !choices.isEmpty()) {
                        JsonObject message = choices.get(0).getAsJsonObject().getAsJsonObject("message");
                        if (message != null && message.has("content")) {
                            return message.get("content").getAsString().trim();
                        }
                    }
                } else if (parsed.isJsonArray()) {
                    // Backward compatibility for legacy inference endpoints.
                    JsonArray jsonResponse = parsed.getAsJsonArray();
                    if (!jsonResponse.isEmpty() && jsonResponse.get(0).getAsJsonObject().has("generated_text")) {
                        return jsonResponse.get(0).getAsJsonObject().get("generated_text").getAsString().trim();
                    }
                }
                return "AI Error: Received unexpected response format from Hugging Face.";
            } else {
                return "AI Error: " + response.statusCode() + " - " + response.body();
            }
        } catch (Exception e) {
            return "Connection Error: " + e.getMessage();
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
