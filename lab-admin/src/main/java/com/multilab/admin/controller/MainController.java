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
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainController {
    private static final Pattern EXECUTE_COMMAND_PATTERN =
            Pattern.compile("^(?:run|execute|broadcast)\\s+command\\s*[:\\-]?\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern RISKY_COMMAND_PATTERN =
            Pattern.compile(".*\\b(shutdown|restart|reboot|format|del\\s+/f|rm\\s+-rf|poweroff)\\b.*", Pattern.CASE_INSENSITIVE);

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

        // Format last message column to highlight HELP requests
        colLastMessage.setCellFactory(column -> new TableCell<ComputerModel, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    if (item.startsWith("HELP:")) {
                        setStyle("-fx-text-fill: #f59e0b; -fx-font-weight: bold;"); // Orange for help requests
                    } else if (item.startsWith("System in critical state")) {
                        setStyle("-fx-text-fill: #ef4444; -fx-font-weight: bold;"); // Red for critical resources
                    } else {
                        setStyle("-fx-text-fill: #6b7280;"); // Grey for system messages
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

        String localActionResponse = tryHandleLocalAction(userText);
        if (localActionResponse != null) {
            addBotMessage(localActionResponse);
            return;
        }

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

    private String tryHandleLocalAction(String userText) {
        String input = userText.trim();
        String normalized = input.toLowerCase(Locale.ROOT);

        if (normalized.equals("help") || normalized.contains("what can you do") || normalized.contains("capabilities")) {
            return "I can directly perform admin actions:\n"
                    + "- \"refresh\" to sync all systems\n"
                    + "- \"status\" or \"health\" for live summary\n"
                    + "- \"run command: <command>\" to execute on selected PCs\n"
                    + "- \"send file\" to distribute a file\n"
                    + "- \"deploy software\" to deploy and install\n"
                    + "- \"dark mode\" / \"light mode\" to switch theme";
        }

        if (normalized.contains("refresh") || normalized.contains("sync")) {
            refreshData();
            return "Refreshing live data now. I'll update the table and system status shortly.";
        }

        if (normalized.contains("status") || normalized.contains("health") || normalized.contains("summary")) {
            return buildHealthSummary();
        }

        Matcher executeMatcher = EXECUTE_COMMAND_PATTERN.matcher(input);
        if (executeMatcher.matches()) {
            String command = executeMatcher.group(1).trim();
            if (!command.isEmpty()) {
                executeCommand(command);
                return "Command queued: \"" + command + "\". Choose target in the selector to execute.";
            }
        }

        if (normalized.contains("send file") || normalized.contains("share file")) {
            sendFile();
            return "File selector opened. Choose a file and target system(s) to distribute.";
        }

        if (normalized.contains("deploy") || normalized.contains("install software")) {
            deploySoftware();
            return "Deployment selector opened. Choose installer and target system(s).";
        }

        if (normalized.contains("dark mode")) {
            if (!themeToggle.isSelected()) {
                themeToggle.setSelected(true);
                toggleTheme();
            }
            return "Dark mode enabled.";
        }

        if (normalized.contains("light mode")) {
            if (themeToggle.isSelected()) {
                themeToggle.setSelected(false);
                toggleTheme();
            }
            return "Light mode enabled.";
        }

        return null;
    }

    private boolean needsRiskConfirmation(String command) {
        return RISKY_COMMAND_PATTERN.matcher(command).matches();
    }

    private boolean confirmRiskyCommand(String command) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION);
        alert.initOwner(mainContainer.getScene().getWindow());
        alert.setTitle("Confirm High-Risk Command");
        alert.setHeaderText("This command may disrupt lab systems.");
        alert.setContentText("Command: " + command + "\n\nDo you want to continue?");

        if (mainContainer.getStyleClass().contains("dark-mode")) {
            alert.getDialogPane().getStyleClass().add("dark-mode");
            alert.getDialogPane().getStylesheets().add(getClass().getResource("/view/styles.css").toExternalForm());
        }

        java.util.Optional<ButtonType> result = alert.showAndWait();
        return result.isPresent() && result.get() == ButtonType.OK;
    }

    private void executeCommand(String command) {
        if (command == null || command.trim().isEmpty()) {
            statusLabel.setText("Please enter a command.");
            return;
        }
        commandField.setText(command.trim());
        broadcastCommand();
    }

    private String buildHealthSummary() {
        int total = computerList.size();
        long active = computerList.stream().filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus())).count();
        long down = total - active;

        StringBuilder summary = new StringBuilder();
        summary.append("Live Lab Summary:\n");
        summary.append("- Total systems: ").append(total).append("\n");
        summary.append("- Active: ").append(active).append("\n");
        summary.append("- Down/Inactive: ").append(down);

        if (total > 0) {
            double avgCpu = computerList.stream().mapToDouble(ComputerModel::getCpuUsage).average().orElse(0.0);
            double avgRam = computerList.stream().mapToDouble(ComputerModel::getRamUsage).average().orElse(0.0);
            double avgDisk = computerList.stream().mapToDouble(ComputerModel::getDiskUsage).average().orElse(0.0);
            summary.append("\n- Avg CPU: ").append(String.format("%.1f%%", avgCpu));
            summary.append("\n- Avg RAM: ").append(String.format("%.1f%%", avgRam));
            summary.append("\n- Avg Disk: ").append(String.format("%.1f%%", avgDisk));
        }

        return summary.toString();
    }

    private String buildChatContext() {
        int total = computerList.size();
        long active = computerList.stream().filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus())).count();
        long down = total - active;
        StringBuilder context = new StringBuilder();
        context.append("Current lab snapshot: total=").append(total)
                .append(", active=").append(active)
                .append(", down=").append(down).append(". ");

        if (total > 0) {
            double avgCpu = computerList.stream().mapToDouble(ComputerModel::getCpuUsage).average().orElse(0.0);
            double avgRam = computerList.stream().mapToDouble(ComputerModel::getRamUsage).average().orElse(0.0);
            context.append("Average cpu=").append(String.format("%.1f%%", avgCpu))
                    .append(", ram=").append(String.format("%.1f%%", avgRam)).append(". ");
            
            // Collect any student help requests to make them available to the chatbot
            java.util.List<String> helpRequests = new java.util.ArrayList<>();
            for (ComputerModel c : computerList) {
                if (c.getLastMessage() != null && c.getLastMessage().startsWith("HELP:")) {
                    helpRequests.add(c.getHostname() + " needs help: \"" + c.getLastMessage().substring(5).trim() + "\"");
                }
            }
            if (!helpRequests.isEmpty()) {
                context.append("Active student help requests: ").append(String.join(", ", helpRequests)).append(". ");
            } else {
                context.append("No students are currently requesting help. ");
            }
        }
        context.append("Available dashboard actions: refresh, execute broadcast command, send file, deploy & install software, theme toggle.");
        return context.toString();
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
            systemMessage.addProperty("content", "You are the MultiLab AI Assistant for an admin dashboard. "
                    + "Give concise, actionable answers for lab operations, troubleshooting, and command guidance. "
                    + "If asked to perform dashboard actions, instruct clearly with exact steps.");
            messages.add(systemMessage);

            JsonObject contextMessage = new JsonObject();
            contextMessage.addProperty("role", "system");
            contextMessage.addProperty("content", buildChatContext());
            messages.add(contextMessage);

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
                return "AI Error: " + response.statusCode() + ". "
                        + "I can still help with local actions. Try: refresh, status, run command: ipconfig, send file, deploy software.";
            }
        } catch (Exception e) {
            return "Connection Error: " + e.getMessage()
                    + ". You can still use local actions: refresh, status, run command, send file, deploy software.";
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
        String commandInput = commandField.getText();
        if (commandInput == null || commandInput.isEmpty()) {
            statusLabel.setText("Please enter a command.");
            return;
        }
        final String command = commandInput.trim();

        if (needsRiskConfirmation(command) && !confirmRiskyCommand(command)) {
            statusLabel.setText("Command cancelled for safety.");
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

    @FXML
    public void quickRefresh() {
        refreshData();
        addBotMessage("Quick action: refreshing live lab data.");
    }

    @FXML
    public void quickStatus() {
        addBotMessage(buildHealthSummary());
    }

    @FXML
    public void quickSendFile() {
        sendFile();
    }

    @FXML
    public void quickDeploySoftware() {
        deploySoftware();
    }

    @FXML
    public void quickToggleTheme() {
        themeToggle.setSelected(!themeToggle.isSelected());
        toggleTheme();
        addBotMessage(themeToggle.isSelected() ? "Dark mode enabled." : "Light mode enabled.");
    }

    @FXML
    public void generatePDFReport() {
        javafx.stage.FileChooser fileChooser = new javafx.stage.FileChooser();
        fileChooser.setTitle("Save Lab Health Report");
        fileChooser.getExtensionFilters().add(new javafx.stage.FileChooser.ExtensionFilter("PDF Files (*.pdf)", "*.pdf"));
        
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");
        String defaultName = "MultiLab_Report_" + sdf.format(new java.util.Date()) + ".pdf";
        fileChooser.setInitialFileName(defaultName);
        
        java.io.File selectedFile = fileChooser.showSaveDialog(pcTable.getScene().getWindow());
        if (selectedFile == null) {
            return;
        }
        
        statusLabel.setText("Generating PDF report...");
        
        new Thread(() -> {
            // Fetch alerts from the server database
            java.util.List<com.multilab.common.model.Alert> alerts = new java.util.ArrayList<>();
            try (java.net.Socket socket = new java.net.Socket(Constants.SERVER_IP, Constants.CONTROL_PORT);
                 java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(socket.getOutputStream());
                 java.io.ObjectInputStream in = new java.io.ObjectInputStream(socket.getInputStream())) {
                
                com.multilab.common.model.AdminRequest request = new com.multilab.common.model.AdminRequest(
                        com.multilab.common.model.AdminRequest.RequestType.GET_ALERTS, null, null);
                
                out.writeObject(request);
                out.flush();

                Object response = in.readObject();
                if (response instanceof java.util.List) {
                    alerts = (java.util.List<com.multilab.common.model.Alert>) response;
                }
            } catch (Exception e) {
                System.err.println("Could not fetch alerts for PDF: " + e.getMessage());
            }

            try {
                // Initialize OpenPDF Document
                com.lowagie.text.Document document = new com.lowagie.text.Document(com.lowagie.text.PageSize.A4, 36, 36, 54, 36);
                com.lowagie.text.pdf.PdfWriter.getInstance(document, new java.io.FileOutputStream(selectedFile));
                document.open();

                // Colors
                java.awt.Color primaryColor = new java.awt.Color(99, 102, 241); // Indigo #6366f1
                java.awt.Color darkSlate = new java.awt.Color(15, 23, 42); // Slate #0f172a
                java.awt.Color slateGray = new java.awt.Color(100, 116, 139); // Gray #64748b

                // Styles & Fonts
                com.lowagie.text.Font titleFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA_BOLD, 20, darkSlate);
                com.lowagie.text.Font subTitleFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA, 9, slateGray);
                com.lowagie.text.Font sectionFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA_BOLD, 13, primaryColor);
                com.lowagie.text.Font boldFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA_BOLD, 9, darkSlate);
                com.lowagie.text.Font normalFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA, 9, new java.awt.Color(51, 65, 85));
                com.lowagie.text.Font footerFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA_OBLIQUE, 8, slateGray);
                com.lowagie.text.Font cardTitleFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA_BOLD, 8, slateGray);
                com.lowagie.text.Font cardValueFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA_BOLD, 11, darkSlate);

                // Title
                com.lowagie.text.Paragraph title = new com.lowagie.text.Paragraph("MultiLab Central Management Health Report", titleFont);
                title.setAlignment(com.lowagie.text.Element.ALIGN_CENTER);
                title.setSpacingAfter(4);
                document.add(title);

                // Date
                com.lowagie.text.Paragraph datePara = new com.lowagie.text.Paragraph("Accreditation & Audit Ready | Generated: " + new java.util.Date().toString(), subTitleFont);
                datePara.setAlignment(com.lowagie.text.Element.ALIGN_CENTER);
                datePara.setSpacingAfter(15);
                document.add(datePara);

                // Modern separator line
                com.lowagie.text.pdf.draw.LineSeparator sep = new com.lowagie.text.pdf.draw.LineSeparator();
                sep.setLineColor(primaryColor);
                sep.setLineWidth(1.5f);
                document.add(sep);
                document.add(new com.lowagie.text.Paragraph(" ")); // spacing

                // 1. Executive Summary
                com.lowagie.text.Paragraph sec1 = new com.lowagie.text.Paragraph("1. Executive Summary", sectionFont);
                sec1.setSpacingAfter(10);
                document.add(sec1);

                int total = computerList.size();
                long active = computerList.stream().filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus())).count();
                long down = total - active;
                double avgCpu = total > 0 ? computerList.stream().mapToDouble(ComputerModel::getCpuUsage).average().orElse(0.0) : 0.0;
                double avgRam = total > 0 ? computerList.stream().mapToDouble(ComputerModel::getRamUsage).average().orElse(0.0) : 0.0;
                double avgDisk = total > 0 ? computerList.stream().mapToDouble(ComputerModel::getDiskUsage).average().orElse(0.0) : 0.0;

                // 3-Column KPI metrics cards
                com.lowagie.text.pdf.PdfPTable summaryTable = new com.lowagie.text.pdf.PdfPTable(3);
                summaryTable.setWidthPercentage(100);
                summaryTable.setSpacingAfter(20);
                
                // Card 1: System Status
                com.lowagie.text.pdf.PdfPCell card1 = new com.lowagie.text.pdf.PdfPCell();
                card1.setPadding(10f);
                card1.setBackgroundColor(new java.awt.Color(248, 250, 252));
                card1.setBorderColor(new java.awt.Color(226, 232, 240));
                com.lowagie.text.Paragraph c1Title = new com.lowagie.text.Paragraph("MONITORED SYSTEMS", cardTitleFont);
                c1Title.setSpacingAfter(5f);
                card1.addElement(c1Title);
                card1.addElement(new com.lowagie.text.Paragraph("Active: " + active + "\nOffline: " + down + "\nTotal: " + total, cardValueFont));
                summaryTable.addCell(card1);
                
                // Card 2: Avg Resource Load
                com.lowagie.text.pdf.PdfPCell card2 = new com.lowagie.text.pdf.PdfPCell();
                card2.setPadding(10f);
                card2.setBackgroundColor(new java.awt.Color(248, 250, 252));
                card2.setBorderColor(new java.awt.Color(226, 232, 240));
                com.lowagie.text.Paragraph c2Title = new com.lowagie.text.Paragraph("RESOURCE LOAD (AVG)", cardTitleFont);
                c2Title.setSpacingAfter(5f);
                card2.addElement(c2Title);
                card2.addElement(new com.lowagie.text.Paragraph("CPU: " + String.format("%.1f%%", avgCpu) + "\nRAM: " + String.format("%.1f%%", avgRam) + "\nDisk: " + String.format("%.1f%%", avgDisk), cardValueFont));
                summaryTable.addCell(card2);
                
                // Card 3: System Health
                com.lowagie.text.pdf.PdfPCell card3 = new com.lowagie.text.pdf.PdfPCell();
                card3.setPadding(10f);
                card3.setBackgroundColor(new java.awt.Color(248, 250, 252));
                card3.setBorderColor(new java.awt.Color(226, 232, 240));
                com.lowagie.text.Paragraph c3Title = new com.lowagie.text.Paragraph("SYSTEM HEALTH", cardTitleFont);
                c3Title.setSpacingAfter(5f);
                card3.addElement(c3Title);
                java.awt.Color healthColor = alerts.isEmpty() ? new java.awt.Color(16, 185, 129) : new java.awt.Color(239, 68, 68);
                com.lowagie.text.Font healthFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA_BOLD, 10, healthColor);
                card3.addElement(new com.lowagie.text.Paragraph("Active Alerts: " + alerts.size() + "\nStatus: " + (alerts.isEmpty() ? "OPTIMAL" : "WARNING"), healthFont));
                summaryTable.addCell(card3);
                
                document.add(summaryTable);

                // 2. Detailed Status
                com.lowagie.text.Paragraph sec2 = new com.lowagie.text.Paragraph("2. Detailed Machine Status", sectionFont);
                sec2.setSpacingAfter(10);
                document.add(sec2);

                com.lowagie.text.pdf.PdfPTable pcTablePdf = new com.lowagie.text.pdf.PdfPTable(7);
                pcTablePdf.setWidthPercentage(100);
                pcTablePdf.setSpacingAfter(20);
                float[] columnWidths = {2.5f, 2.0f, 1.5f, 1.2f, 1.2f, 1.2f, 3.5f};
                pcTablePdf.setWidths(columnWidths);

                String[] headers = {"Hostname", "IP Address", "Status", "CPU", "RAM", "Disk", "Last Status Message"};
                com.lowagie.text.Font headerFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA_BOLD, 9, java.awt.Color.WHITE);
                for (String h : headers) {
                    com.lowagie.text.pdf.PdfPCell cell = new com.lowagie.text.pdf.PdfPCell(new com.lowagie.text.Phrase(h, headerFont));
                    cell.setBackgroundColor(new java.awt.Color(30, 41, 59));
                    cell.setHorizontalAlignment(com.lowagie.text.Element.ALIGN_CENTER);
                    cell.setPadding(6f);
                    cell.setBorderColor(new java.awt.Color(71, 85, 105));
                    pcTablePdf.addCell(cell);
                }

                int rowIndex = 0;
                for (ComputerModel c : computerList) {
                    java.awt.Color rowBg = (rowIndex % 2 == 0) ? java.awt.Color.WHITE : new java.awt.Color(248, 250, 252);
                    
                    pcTablePdf.addCell(createStyledCell(c.getHostname(), normalFont, rowBg));
                    pcTablePdf.addCell(createStyledCell(c.getIpAddress(), normalFont, rowBg));
                    
                    com.lowagie.text.Font statusFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA_BOLD, 9, 
                        "ACTIVE".equalsIgnoreCase(c.getStatus()) ? new java.awt.Color(16, 185, 129) : new java.awt.Color(239, 68, 68));
                    pcTablePdf.addCell(createStyledCell(c.getStatus(), statusFont, rowBg));
                    
                    pcTablePdf.addCell(createStyledCell(String.format("%.1f%%", c.getCpuUsage()), normalFont, rowBg));
                    pcTablePdf.addCell(createStyledCell(String.format("%.1f%%", c.getRamUsage()), normalFont, rowBg));
                    pcTablePdf.addCell(createStyledCell(String.format("%.1f%%", c.getDiskUsage()), normalFont, rowBg));
                    pcTablePdf.addCell(createStyledCell(c.getLastMessage() != null ? c.getLastMessage() : "N/A", normalFont, rowBg));
                    
                    rowIndex++;
                }
                document.add(pcTablePdf);

                // 3. Alerts Log
                com.lowagie.text.Paragraph sec3 = new com.lowagie.text.Paragraph("3. Active System Alerts", sectionFont);
                sec3.setSpacingAfter(10);
                document.add(sec3);

                if (alerts.isEmpty()) {
                    com.lowagie.text.Paragraph healthyMsg = new com.lowagie.text.Paragraph("No active alerts or critical issues reported in the system. The laboratory computers are running optimally.", normalFont);
                    healthyMsg.setSpacingAfter(20);
                    document.add(healthyMsg);
                } else {
                    com.lowagie.text.pdf.PdfPTable alertTable = new com.lowagie.text.pdf.PdfPTable(4);
                    alertTable.setWidthPercentage(100);
                    alertTable.setSpacingAfter(20);
                    float[] alertWidths = {2.0f, 2.0f, 1.5f, 4.5f};
                    alertTable.setWidths(alertWidths);
                    
                    String[] alertHeaders = {"Machine", "Alert Type", "Severity", "Description"};
                    com.lowagie.text.Font alertHeaderFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA_BOLD, 9, new java.awt.Color(153, 27, 27));
                    for (String h : alertHeaders) {
                        com.lowagie.text.pdf.PdfPCell cell = new com.lowagie.text.pdf.PdfPCell(new com.lowagie.text.Phrase(h, alertHeaderFont));
                        cell.setBackgroundColor(new java.awt.Color(254, 226, 226));
                        cell.setHorizontalAlignment(com.lowagie.text.Element.ALIGN_CENTER);
                        cell.setPadding(6f);
                        cell.setBorderColor(new java.awt.Color(252, 165, 165));
                        alertTable.addCell(cell);
                    }
                    
                    int alertRowIndex = 0;
                    for (com.multilab.common.model.Alert alert : alerts) {
                        java.awt.Color rowBg = (alertRowIndex % 2 == 0) ? java.awt.Color.WHITE : new java.awt.Color(255, 250, 250);
                        
                        alertTable.addCell(createStyledCell(alert.getHostname(), normalFont, rowBg));
                        alertTable.addCell(createStyledCell(alert.getAlertType().toString(), normalFont, rowBg));
                        
                        com.lowagie.text.Font severityFont = com.lowagie.text.FontFactory.getFont(com.lowagie.text.FontFactory.HELVETICA_BOLD, 9, 
                            (alert.getSeverity() == com.multilab.common.model.Alert.Severity.CRITICAL || alert.getSeverity() == com.multilab.common.model.Alert.Severity.HIGH) 
                            ? new java.awt.Color(239, 68, 68) : new java.awt.Color(245, 158, 11));
                        alertTable.addCell(createStyledCell(alert.getSeverity().toString(), severityFont, rowBg));
                        
                        alertTable.addCell(createStyledCell(alert.getMessage(), normalFont, rowBg));
                        alertRowIndex++;
                    }
                    document.add(alertTable);
                }

                // Page Footer
                com.lowagie.text.Paragraph footer = new com.lowagie.text.Paragraph("MultiLab Automated central report. Confidential. College Management & Accreditation Audit Ready.", footerFont);
                footer.setAlignment(com.lowagie.text.Element.ALIGN_CENTER);
                footer.setSpacingBefore(30);
                document.add(footer);

                document.close();

                javafx.application.Platform.runLater(() -> {
                    statusLabel.setText("Report generated successfully!");
                    Alert successAlert = new Alert(Alert.AlertType.INFORMATION);
                    successAlert.setTitle("Report Generated");
                    successAlert.setHeaderText("PDF Report Created Successfully");
                    successAlert.setContentText("The report has been saved to:\n" + selectedFile.getAbsolutePath());
                    successAlert.showAndWait();
                    
                    addBotMessage("Automated report generated successfully at: " + selectedFile.getName());
                });
            } catch (Exception e) {
                javafx.application.Platform.runLater(() -> {
                    statusLabel.setText("Report generation failed!");
                    Alert errorAlert = new Alert(Alert.AlertType.ERROR);
                    errorAlert.setTitle("Report Failed");
                    errorAlert.setHeaderText("Failed to Generate PDF Report");
                    errorAlert.setContentText("An error occurred: " + e.getMessage());
                    errorAlert.showAndWait();
                });
                e.printStackTrace();
            }
        }).start();
    }

    private com.lowagie.text.pdf.PdfPCell createStyledCell(String text, com.lowagie.text.Font font, java.awt.Color bgColor) {
        com.lowagie.text.pdf.PdfPCell cell = new com.lowagie.text.pdf.PdfPCell(new com.lowagie.text.Phrase(text, font));
        cell.setBackgroundColor(bgColor);
        cell.setPadding(6f);
        cell.setBorderColor(new java.awt.Color(226, 232, 240));
        return cell;
    }

    @FXML
    public void openPowerScheduleDialog() {
        javafx.stage.Stage dialogStage = new javafx.stage.Stage();
        dialogStage.initOwner(mainContainer.getScene().getWindow());
        dialogStage.initModality(javafx.stage.Modality.APPLICATION_MODAL);
        dialogStage.setTitle("Scheduled Power Controls (Green Energy)");

        javafx.scene.layout.VBox layout = new javafx.scene.layout.VBox(15);
        layout.setPadding(new javafx.geometry.Insets(20));
        layout.getStyleClass().add("main-container");
        if (mainContainer.getStyleClass().contains("dark-mode")) {
            layout.getStyleClass().add("dark-mode");
        }

        // List of existing schedules
        ListView<String> scheduleListView = new ListView<>();
        scheduleListView.setPrefHeight(150);
        ObservableList<com.multilab.common.model.PowerSchedule> scheduleList = FXCollections.observableArrayList();
        
        // Load schedules from server
        loadSchedulesFromServer(scheduleListView, scheduleList);

        // Delete button
        Button deleteBtn = new Button("Delete Selected");
        deleteBtn.getStyleClass().add("action-btn");
        deleteBtn.setStyle("-fx-background-color: #ef4444;");
        deleteBtn.setOnAction(e -> {
            int selectedIdx = scheduleListView.getSelectionModel().getSelectedIndex();
            if (selectedIdx >= 0) {
                com.multilab.common.model.PowerSchedule selected = scheduleList.get(selectedIdx);
                deleteScheduleFromServer(selected.getId(), () -> loadSchedulesFromServer(scheduleListView, scheduleList));
            }
        });

        // Form to add
        javafx.scene.layout.GridPane form = new javafx.scene.layout.GridPane();
        form.setHgap(10);
        form.setVgap(10);

        ComboBox<String> actionCombo = new ComboBox<>(FXCollections.observableArrayList("SHUTDOWN", "REBOOT", "SUSPEND"));
        actionCombo.setValue("SHUTDOWN");

        TextField timeField = new TextField();
        timeField.setPromptText("HH:MM (e.g. 18:00)");

        // Days of week
        javafx.scene.layout.FlowPane daysPane = new javafx.scene.layout.FlowPane(5, 5);
        CheckBox mon = new CheckBox("Mon"); mon.setSelected(true);
        CheckBox tue = new CheckBox("Tue"); tue.setSelected(true);
        CheckBox wed = new CheckBox("Wed"); wed.setSelected(true);
        CheckBox thu = new CheckBox("Thu"); thu.setSelected(true);
        CheckBox fri = new CheckBox("Fri"); fri.setSelected(true);
        CheckBox sat = new CheckBox("Sat");
        CheckBox sun = new CheckBox("Sun");
        daysPane.getChildren().addAll(mon, tue, wed, thu, fri, sat, sun);

        CheckBox enabledCheck = new CheckBox("Enabled");
        enabledCheck.setSelected(true);

        form.add(new Label("Action:"), 0, 0);
        form.add(actionCombo, 1, 0);
        form.add(new Label("Time:"), 0, 1);
        form.add(timeField, 1, 1);
        form.add(new Label("Days:"), 0, 2);
        form.add(daysPane, 1, 2);
        form.add(enabledCheck, 1, 3);

        Button saveBtn = new Button("Save Schedule");
        saveBtn.getStyleClass().add("action-btn");
        saveBtn.setStyle("-fx-background-color: #10b981;");
        saveBtn.setOnAction(e -> {
            String time = timeField.getText().trim();
            if (!time.matches("^([01]?[0-9]|2[0-3]):[0-5][0-9]$")) {
                Alert alert = new Alert(Alert.AlertType.ERROR, "Invalid time format. Please use HH:MM (24-hour style, e.g., 18:00).");
                alert.initOwner(dialogStage);
                alert.showAndWait();
                return;
            }

            java.util.List<String> selectedDays = new java.util.ArrayList<>();
            if (mon.isSelected()) selectedDays.add("MON");
            if (tue.isSelected()) selectedDays.add("TUE");
            if (wed.isSelected()) selectedDays.add("WED");
            if (thu.isSelected()) selectedDays.add("THU");
            if (fri.isSelected()) selectedDays.add("FRI");
            if (sat.isSelected()) selectedDays.add("SAT");
            if (sun.isSelected()) selectedDays.add("SUN");

            if (selectedDays.isEmpty()) {
                Alert alert = new Alert(Alert.AlertType.ERROR, "Please select at least one day.");
                alert.initOwner(dialogStage);
                alert.showAndWait();
                return;
            }

            String daysStr = String.join(",", selectedDays);
            com.multilab.common.model.PowerSchedule newSchedule = new com.multilab.common.model.PowerSchedule(
                0, actionCombo.getValue(), time, daysStr, enabledCheck.isSelected()
            );

            saveScheduleToServer(newSchedule, () -> {
                timeField.clear();
                loadSchedulesFromServer(scheduleListView, scheduleList);
            });
        });

        layout.getChildren().addAll(
            new Label("Configured Schedules:"),
            scheduleListView,
            deleteBtn,
            new Separator(),
            new Label("Add New Power Control Schedule:"),
            form,
            saveBtn
        );

        javafx.scene.Scene scene = new javafx.scene.Scene(layout, 460, 530);
        scene.getStylesheets().add(getClass().getResource("/view/styles.css").toExternalForm());
        dialogStage.setScene(scene);
        dialogStage.showAndWait();
    }

    @SuppressWarnings("unchecked")
    private void loadSchedulesFromServer(ListView<String> listView, ObservableList<com.multilab.common.model.PowerSchedule> list) {
        new Thread(() -> {
            try (java.net.Socket socket = new java.net.Socket(Constants.SERVER_IP, Constants.CONTROL_PORT);
                 java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(socket.getOutputStream());
                 java.io.ObjectInputStream in = new java.io.ObjectInputStream(socket.getInputStream())) {
                
                com.multilab.common.model.AdminRequest request = new com.multilab.common.model.AdminRequest(
                        com.multilab.common.model.AdminRequest.RequestType.GET_POWER_SCHEDULES, null, null);
                out.writeObject(request);
                out.flush();

                Object response = in.readObject();
                if (response instanceof java.util.List) {
                    java.util.List<com.multilab.common.model.PowerSchedule> schedules = 
                        (java.util.List<com.multilab.common.model.PowerSchedule>) response;
                    
                    javafx.application.Platform.runLater(() -> {
                        list.clear();
                        listView.getItems().clear();
                        for (com.multilab.common.model.PowerSchedule s : schedules) {
                            list.add(s);
                            String status = s.isEnabled() ? "[Enabled]" : "[Disabled]";
                            listView.getItems().add(String.format("%s at %s on %s %s", 
                                s.getActionType(), s.getScheduleTime(), s.getDaysOfWeek(), status));
                        }
                    });
                }
            } catch (Exception e) {
                javafx.application.Platform.runLater(() -> {
                    listView.getItems().clear();
                    listView.getItems().add("Error loading schedules: " + e.getMessage());
                });
            }
        }).start();
    }

    private void saveScheduleToServer(com.multilab.common.model.PowerSchedule schedule, Runnable onSuccess) {
        new Thread(() -> {
            try (java.net.Socket socket = new java.net.Socket(Constants.SERVER_IP, Constants.CONTROL_PORT);
                 java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(socket.getOutputStream());
                 java.io.ObjectInputStream in = new java.io.ObjectInputStream(socket.getInputStream())) {
                
                com.multilab.common.model.AdminRequest request = new com.multilab.common.model.AdminRequest(
                        com.multilab.common.model.AdminRequest.RequestType.SAVE_POWER_SCHEDULE, null, schedule);
                out.writeObject(request);
                out.flush();

                Object response = in.readObject();
                javafx.application.Platform.runLater(() -> {
                    statusLabel.setText("Schedule Saved: " + response);
                    onSuccess.run();
                });
            } catch (Exception e) {
                javafx.application.Platform.runLater(() -> statusLabel.setText("Failed to save schedule: " + e.getMessage()));
            }
        }).start();
    }

    private void deleteScheduleFromServer(int id, Runnable onSuccess) {
        new Thread(() -> {
            try (java.net.Socket socket = new java.net.Socket(Constants.SERVER_IP, Constants.CONTROL_PORT);
                 java.io.ObjectOutputStream out = new java.io.ObjectOutputStream(socket.getOutputStream());
                 java.io.ObjectInputStream in = new java.io.ObjectInputStream(socket.getInputStream())) {
                
                com.multilab.common.model.AdminRequest request = new com.multilab.common.model.AdminRequest(
                        com.multilab.common.model.AdminRequest.RequestType.DELETE_POWER_SCHEDULE, null, id);
                out.writeObject(request);
                out.flush();

                Object response = in.readObject();
                javafx.application.Platform.runLater(() -> {
                    statusLabel.setText("Schedule Deleted: " + response);
                    onSuccess.run();
                });
            } catch (Exception e) {
                javafx.application.Platform.runLater(() -> statusLabel.setText("Failed to delete schedule: " + e.getMessage()));
            }
        }).start();
    }
}
