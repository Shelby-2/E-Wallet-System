import javafx.application.Application;

import javafx.geometry.Insets;

import javafx.geometry.Pos;

import javafx.scene.Scene;

import javafx.scene.control.*;

import javafx.scene.layout.*;

import javafx.stage.FileChooser;

import javafx.stage.Stage;

import java.io.File;

import java.io.FileWriter;

import java.io.IOException;

import java.sql.*;

import java.util.ArrayList;

class User {

    int userId;

    String name;

    String email;

    String password;

    String role;

    double personalWallet;

    ArrayList<String> statement = new ArrayList<>();

    User(int userId, String name, String email, String password, String role, double personalWallet) {

        this.userId = userId;

        this.name = name;

        this.email = email;

        this.password = password;

        this.role = role;

        this.personalWallet = personalWallet;

    }

    void deposit(double amount) {

        personalWallet += amount;

        statement.add("Deposited to personal wallet: " + amount);

    }

    void deduct(double amount) {

        personalWallet -= amount;

        statement.add("Group savings contribution deducted: " + amount);

    }

    void receive(double amount) {

        personalWallet += amount;

        statement.add("Received merry-go-round payout: " + amount);

    }

}

public class EWalletFX extends Application {

    private static final String DB_URL = "jdbc:sqlite:data/ewallet.db";

    private Connection connect() throws SQLException {

        try {

            Class.forName("org.sqlite.JDBC");

        } catch (ClassNotFoundException e) {

            throw new SQLException("SQLite JDBC driver not found. Check your jar file.", e);

        }

        return DriverManager.getConnection(DB_URL);

    }

    private Stage window;

    private User loggedInUser;

    private Label dashboardTitle = new Label();

    private Label balanceLabel = new Label();

    @Override

    public void start(Stage stage) {

        window = stage;

        window.setTitle("E-Wallet System");

        initializeAppDatabase();

        showLoginScene();

        window.show();

    }

    private void initializeAppDatabase() {

        String usersSql = "CREATE TABLE IF NOT EXISTS users ("

                + "user_id INTEGER PRIMARY KEY AUTOINCREMENT,"

                + "name TEXT NOT NULL,"

                + "email TEXT UNIQUE NOT NULL,"

                + "password TEXT NOT NULL,"

                + "personal_wallet REAL NOT NULL DEFAULT 0,"

                + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP"

                + ")";

        String personalStatementsSql = "CREATE TABLE IF NOT EXISTS personal_statements ("

                + "statement_id INTEGER PRIMARY KEY AUTOINCREMENT,"

                + "user_id INTEGER NOT NULL,"

                + "record TEXT NOT NULL,"

                + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,"

                + "FOREIGN KEY (user_id) REFERENCES users(user_id)"

                + ")";

        String groupSavingAccountsSql = "CREATE TABLE IF NOT EXISTS group_saving_accounts ("

                + "group_id INTEGER PRIMARY KEY AUTOINCREMENT,"

                + "group_name TEXT UNIQUE NOT NULL,"

                + "monthly_contribution REAL NOT NULL,"

                + "group_balance REAL NOT NULL DEFAULT 0,"

                + "payout_index INTEGER NOT NULL DEFAULT 0,"

                + "creator_user_id INTEGER NOT NULL,"

                + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,"

                + "FOREIGN KEY (creator_user_id) REFERENCES users(user_id)"

                + ")";

        String groupMembersSql = "CREATE TABLE IF NOT EXISTS group_members ("

                + "member_id INTEGER PRIMARY KEY AUTOINCREMENT,"

                + "group_id INTEGER NOT NULL,"

                + "user_id INTEGER NOT NULL,"

                + "joined_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,"

                + "FOREIGN KEY (group_id) REFERENCES group_saving_accounts(group_id),"

                + "FOREIGN KEY (user_id) REFERENCES users(user_id)"

                + ")";

        String groupStatementsSql = "CREATE TABLE IF NOT EXISTS group_statements ("

                + "statement_id INTEGER PRIMARY KEY AUTOINCREMENT,"

                + "group_id INTEGER NOT NULL,"

                + "record TEXT NOT NULL,"

                + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,"

                + "FOREIGN KEY (group_id) REFERENCES group_saving_accounts(group_id)"

                + ")";

        String mpesaMessagesSql = "CREATE TABLE IF NOT EXISTS mpesa_messages ("

                + "message_id INTEGER PRIMARY KEY AUTOINCREMENT,"

                + "user_id INTEGER,"

                + "phone_number TEXT,"

                + "transaction_code TEXT UNIQUE,"

                + "transaction_type TEXT NOT NULL,"

                + "amount REAL,"

                + "sender_receiver TEXT,"

                + "raw_message TEXT NOT NULL,"

                + "processed INTEGER NOT NULL DEFAULT 0,"

                + "received_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,"

                + "FOREIGN KEY (user_id) REFERENCES users(user_id)"

                + ")";

        String smsOutboxSql = "CREATE TABLE IF NOT EXISTS sms_outbox ("

                + "sms_id INTEGER PRIMARY KEY AUTOINCREMENT,"

                + "message_id INTEGER,"

                + "phone_number TEXT NOT NULL,"

                + "message_body TEXT NOT NULL,"

                + "status TEXT NOT NULL DEFAULT 'QUEUED',"

                + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,"

                + "FOREIGN KEY (message_id) REFERENCES mpesa_messages(message_id)"

                + ")";

        String emailOutboxSql = "CREATE TABLE IF NOT EXISTS email_outbox ("

                + "email_id INTEGER PRIMARY KEY AUTOINCREMENT,"

                + "user_id INTEGER NOT NULL,"

                + "email_address TEXT NOT NULL,"

                + "subject TEXT NOT NULL,"

                + "message_body TEXT NOT NULL,"

                + "status TEXT NOT NULL DEFAULT 'QUEUED',"

                + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,"

                + "FOREIGN KEY (user_id) REFERENCES users(user_id)"

                + ")";

        try (Connection conn = connect();

             Statement stmt = conn.createStatement()) {

            stmt.execute(usersSql);

            stmt.execute(personalStatementsSql);

            stmt.execute(groupSavingAccountsSql);

            stmt.execute(groupMembersSql);

            stmt.execute(groupStatementsSql);

            stmt.execute(mpesaMessagesSql);

            stmt.execute(smsOutboxSql);

            stmt.execute(emailOutboxSql);

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

        }

    }

    private void showLoginScene() {

        Label title = new Label("E-Wallet Login");

        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");

        TextField emailField = new TextField();

        emailField.setPromptText("Email");

        PasswordField passwordField = new PasswordField();

        passwordField.setPromptText("Password");

        Button loginButton = new Button("Login");

        Button createAccountButton = new Button("Create Account");

        loginButton.setMaxWidth(Double.MAX_VALUE);

        createAccountButton.setMaxWidth(Double.MAX_VALUE);

        loginButton.setOnAction(e -> {

            User user = findUserByEmail(emailField.getText());

            if (user != null && user.password.equals(passwordField.getText())) {

                loggedInUser = user;

                if ("ADMIN".equalsIgnoreCase(user.role)) {

                    showAdminDashboard();

                } else {

                    showDashboardScene();

                }

            } else {

                showMessage("Login Failed", "Invalid email or password.");

            }

        });

        createAccountButton.setOnAction(e -> showRegisterScene());

        VBox layout = new VBox(12, title, emailField, passwordField, loginButton, createAccountButton);

        layout.setPadding(new Insets(40));

        layout.setAlignment(Pos.CENTER);

        window.setScene(new Scene(layout, 420, 420));

    }

    private void showRegisterScene() {

        Label title = new Label("Create Account");

        title.setStyle("-fx-font-size: 24px; -fx-font-weight: bold;");

        TextField nameField = new TextField();

        nameField.setPromptText("Name");

        TextField emailField = new TextField();

        emailField.setPromptText("Email");

        PasswordField passwordField = new PasswordField();

        passwordField.setPromptText("Password");

        Button registerButton = new Button("Register");

        Button backButton = new Button("Back to Login");

        registerButton.setMaxWidth(Double.MAX_VALUE);

        backButton.setMaxWidth(Double.MAX_VALUE);

        registerButton.setOnAction(e -> {

            String name = nameField.getText();

            String email = emailField.getText();

            String password = passwordField.getText();

            if (name.isEmpty() || email.isEmpty() || password.isEmpty()) {

                showMessage("Missing Details", "Please fill all fields.");

                return;

            }

            if (findUserByEmail(email) != null) {

                showMessage("Account Exists", "Account already exists with this email.");

                return;

            }

            String sql = "INSERT INTO users (name, email, password, personal_wallet) VALUES (?, ?, ?, 0)";

            try (Connection conn = connect();

                 PreparedStatement stmt = conn.prepareStatement(sql)) {

                stmt.setString(1, name);

                stmt.setString(2, email);

                stmt.setString(3, password);

                stmt.executeUpdate();

                showMessage("Success", "Account created successfully.");

                showLoginScene();

            } catch (SQLException ex) {

                showMessage("Database Error", ex.getMessage());

            }

        });

        backButton.setOnAction(e -> showLoginScene());

        VBox layout = new VBox(12, title, nameField, emailField, passwordField, registerButton, backButton);

        layout.setPadding(new Insets(40));

        layout.setAlignment(Pos.CENTER);

        window.setScene(new Scene(layout, 420, 460));

    }

    private void showDashboardScene() {

        dashboardTitle.setText("Welcome, " + loggedInUser.name);

        dashboardTitle.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        updateBalanceLabel();

        // WALLET SECTION

        VBox walletBox = new VBox(10);

        Button depositButton = new Button("Deposit");

        Button withdrawButton = new Button("Withdraw");

        Button statementButton = new Button("Statement");

        depositButton.setMaxWidth(Double.MAX_VALUE);

        withdrawButton.setMaxWidth(Double.MAX_VALUE);

        statementButton.setMaxWidth(Double.MAX_VALUE);

        depositButton.setOnAction(e -> depositMoney());

        withdrawButton.setOnAction(e -> withdrawMoney());

        statementButton.setOnAction(e -> viewPersonalStatement());

        walletBox.getChildren().addAll(

            depositButton,

            withdrawButton,

            statementButton

        );

        TitledPane walletPane = new TitledPane("Wallet", walletBox);

        // GROUP SECTION

        VBox groupBox = new VBox(10);

        Button createGroupButton = new Button("Create Group");

        Button joinGroupButton = new Button("Join Group");

        Button myGroupsButton = new Button("My Groups");

        createGroupButton.setMaxWidth(Double.MAX_VALUE);

        joinGroupButton.setMaxWidth(Double.MAX_VALUE);

        myGroupsButton.setMaxWidth(Double.MAX_VALUE);

        createGroupButton.setOnAction(e -> createGroup());

        joinGroupButton.setOnAction(e -> joinGroup());

        myGroupsButton.setOnAction(e -> viewMyGroups());

        groupBox.getChildren().addAll(

            joinGroupButton,

            myGroupsButton

        );

        TitledPane groupPane = new TitledPane("Groups", groupBox);

        // GROUP OPERATIONS

        VBox operationsBox = new VBox(10);

        Button viewGroupButton = new Button("View Group");

        Button collectButton = new Button("Collect Savings");

        Button payoutButton = new Button("Make Payout");

        Button groupStatementButton = new Button("Group Statement");

        viewGroupButton.setMaxWidth(Double.MAX_VALUE);

        collectButton.setMaxWidth(Double.MAX_VALUE);

        payoutButton.setMaxWidth(Double.MAX_VALUE);

        groupStatementButton.setMaxWidth(Double.MAX_VALUE);

        viewGroupButton.setOnAction(e -> viewGroupAccount());

        collectButton.setOnAction(e -> collectSavings());

        payoutButton.setOnAction(e -> makePayout());

        groupStatementButton.setOnAction(e -> viewGroupStatement());

        operationsBox.getChildren().addAll(

            viewGroupButton

        );

        TitledPane operationsPane =

            new TitledPane("Group Operations", operationsBox);

        Accordion accordion = new Accordion(

            walletPane,

            groupPane,

            operationsPane

        );

        Button logoutButton = new Button("Logout");

        logoutButton.setOnAction(e -> {

            loggedInUser = null;

            showLoginScene();

        });

        VBox layout = new VBox(20);

        layout.setPadding(new Insets(25));

        layout.setAlignment(Pos.TOP_CENTER);

        layout.getChildren().addAll(

            dashboardTitle,

            balanceLabel,

            accordion,

            logoutButton

        );

        window.setScene(new Scene(layout, 500, 550));

    }

    private void depositMoney() {

        TextInputDialog dialog = new TextInputDialog();

        dialog.setTitle("Deposit Money");

        dialog.setHeaderText("Enter amount to deposit");

        dialog.showAndWait().ifPresent(value -> {

            try {

                double amount = Double.parseDouble(value);

                if (amount <= 0) {

                    showMessage("Invalid Amount", "Amount must be greater than zero.");

                    return;

                }

                String updateWalletSql =

                        "UPDATE users SET personal_wallet = personal_wallet + ? WHERE user_id = ?";

                String statementSql =

                        "INSERT INTO personal_statements (user_id, record) VALUES (?, ?)";

                try (Connection conn = connect()) {

                    conn.setAutoCommit(false);

                    try (PreparedStatement walletStmt = conn.prepareStatement(updateWalletSql);

                         PreparedStatement statementStmt = conn.prepareStatement(statementSql)) {

                        walletStmt.setDouble(1, amount);

                        walletStmt.setInt(2, loggedInUser.userId);

                        walletStmt.executeUpdate();

                        statementStmt.setInt(1, loggedInUser.userId);

                        statementStmt.setString(2, "Deposited to personal wallet: " + amount);

                        statementStmt.executeUpdate();

                        conn.commit();

                        loggedInUser.personalWallet += amount;

                        updateBalanceLabel();

                        showMessage("Success", "Deposit successful.");

                    } catch (SQLException ex) {

                        conn.rollback();

                        showMessage("Database Error", ex.getMessage());

                    }

                }

            } catch (NumberFormatException e) {

                showMessage("Invalid Input", "Please enter a valid number.");

            } catch (SQLException e) {

                showMessage("Database Error", e.getMessage());

            }

        });

    }

    private void withdrawMoney() {

        TextInputDialog dialog = new TextInputDialog();

        dialog.setTitle("Withdraw Money");

        dialog.setHeaderText("Enter amount to withdraw");

        dialog.showAndWait().ifPresent(value -> {

            try {

                double amount = Double.parseDouble(value);

                if (amount <= 0) {

                    showMessage("Invalid Amount", "Amount must be greater than zero.");

                    return;

                }

                if (amount > loggedInUser.personalWallet) {

                    showMessage("Insufficient Balance", "You do not have enough money in your wallet.");

                    return;

                }

                String updateWalletSql =

                        "UPDATE users SET personal_wallet = personal_wallet - ? WHERE user_id = ?";

                String statementSql =

                        "INSERT INTO personal_statements (user_id, record) VALUES (?, ?)";

                try (Connection conn = connect()) {

                    conn.setAutoCommit(false);

                    try (PreparedStatement walletStmt = conn.prepareStatement(updateWalletSql);

                         PreparedStatement statementStmt = conn.prepareStatement(statementSql)) {

                        walletStmt.setDouble(1, amount);

                        walletStmt.setInt(2, loggedInUser.userId);

                        walletStmt.executeUpdate();

                        statementStmt.setInt(1, loggedInUser.userId);

                        statementStmt.setString(2, "Withdrawn from personal wallet: " + amount);

                        statementStmt.executeUpdate();

                        conn.commit();

                        loggedInUser.personalWallet -= amount;

                        updateBalanceLabel();

                        showMessage("Success", "Withdrawal successful.");

                    } catch (SQLException ex) {

                        conn.rollback();

                        showMessage("Database Error", ex.getMessage());

                    }

                }

            } catch (NumberFormatException e) {

                showMessage("Invalid Input", "Please enter a valid number.");

            } catch (SQLException e) {

                showMessage("Database Error", e.getMessage());

            }

        });

    }

    private void viewPersonalStatement() {

        String statement = loadPersonalStatement();

        if (statement == null) {

            return;

        }

        showStatementWindow(statement);

    }

    private String loadPersonalStatement() {

        String sql = "SELECT record, created_at FROM personal_statements WHERE user_id = ? ORDER BY statement_id";

        StringBuilder statement = new StringBuilder();

        try (Connection conn = connect();

             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, loggedInUser.userId);

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {

                statement.append("- ")

                        .append(rs.getString("record"))

                        .append(" (")

                        .append(rs.getString("created_at"))

                        .append(")\n");

            }

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

            return null;

        }

        if (statement.length() == 0) {

            statement.append("No statement records yet.");

        }

        return statement.toString();

    }

    private void showStatementWindow(String statement) {

        TextArea textArea = new TextArea(statement);

        textArea.setEditable(false);

        textArea.setWrapText(true);

        ButtonType saveButton = new ButtonType("Save", ButtonBar.ButtonData.OTHER);

        ButtonType sendEmailButton = new ButtonType("Send Email", ButtonBar.ButtonData.OTHER);

        ButtonType sendPhoneButton = new ButtonType("Send Phone", ButtonBar.ButtonData.OTHER);

        Dialog<ButtonType> dialog = new Dialog<>();

        dialog.setTitle("Personal Statement");

        dialog.getDialogPane().setContent(textArea);

        dialog.getDialogPane().setPrefSize(520, 360);

        dialog.getDialogPane().getButtonTypes().addAll(saveButton, sendEmailButton, sendPhoneButton, ButtonType.CLOSE);

        dialog.showAndWait().ifPresent(result -> {

            if (result == saveButton) {

                saveStatementToFile(statement);

            } else if (result == sendEmailButton) {

                queueStatementEmail(statement);

            } else if (result == sendPhoneButton) {

                queueStatementSms(statement);

            }

        });

    }

    private void saveStatementToFile(String statement) {

        FileChooser fileChooser = new FileChooser();

        fileChooser.setTitle("Save Personal Statement");

        fileChooser.setInitialFileName("personal-statement-" + loggedInUser.userId + ".txt");

        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text Files", "*.txt"));

        File file = fileChooser.showSaveDialog(window);

        if (file == null) {

            return;

        }

        try (FileWriter writer = new FileWriter(file)) {

            writer.write("Personal Statement for " + loggedInUser.name + "\n");

            writer.write("Email: " + loggedInUser.email + "\n");

            writer.write("Wallet Balance: " + loggedInUser.personalWallet + "\n\n");

            writer.write(statement);

            showMessage("Statement Saved", "Statement saved successfully.");

        } catch (IOException e) {

            showMessage("Save Error", e.getMessage());

        }

    }

    private void queueStatementEmail(String statement) {

        TextInputDialog dialog = new TextInputDialog(loggedInUser.email);

        dialog.setTitle("Send Statement to Email");

        dialog.setHeaderText("Enter the email address to receive this statement");

        dialog.showAndWait().ifPresent(email -> {

            String cleanedEmail = email.trim();

            if (!cleanedEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {

                showMessage("Invalid Email", "Enter a valid email address.");

                return;

            }

            String sql = "INSERT INTO email_outbox (user_id, email_address, subject, message_body, status) "

                    + "VALUES (?, ?, ?, ?, 'QUEUED')";

            try (Connection conn = connect();

                 PreparedStatement stmt = conn.prepareStatement(sql)) {

                stmt.setInt(1, loggedInUser.userId);

                stmt.setString(2, cleanedEmail);

                stmt.setString(3, "E-Wallet Personal Statement");

                stmt.setString(4, buildStatementMessage(statement));

                stmt.executeUpdate();

                showMessage("Email Queued", "The statement has been queued for " + cleanedEmail + ".");

            } catch (SQLException e) {

                showMessage("Database Error", e.getMessage());

            }

        });

    }

    private void queueStatementSms(String statement) {

        TextInputDialog dialog = new TextInputDialog();

        dialog.setTitle("Send Statement to Phone");

        dialog.setHeaderText("Enter the phone number to receive this statement");

        dialog.showAndWait().ifPresent(phoneNumber -> {

            String cleanedPhoneNumber = phoneNumber.trim();

            if (!cleanedPhoneNumber.matches("\\+?[0-9]{10,15}")) {

                showMessage("Invalid Phone Number", "Enter a valid phone number, for example 254712345678.");

                return;

            }

            String sql = "INSERT INTO sms_outbox (message_id, phone_number, message_body, status) "

                    + "VALUES (NULL, ?, ?, 'QUEUED')";

            try (Connection conn = connect();

                 PreparedStatement stmt = conn.prepareStatement(sql)) {

                stmt.setString(1, cleanedPhoneNumber);

                stmt.setString(2, buildStatementMessage(statement));

                stmt.executeUpdate();

                showMessage("SMS Queued", "The statement has been queued for " + cleanedPhoneNumber + ".");

            } catch (SQLException e) {

                showMessage("Database Error", e.getMessage());

            }

        });

    }

    private String buildStatementMessage(String statement) {

        return "Personal Statement for " + loggedInUser.name + "\n"

                + "Wallet Balance: " + loggedInUser.personalWallet + "\n\n"

                + statement;

    }

    private void showAdminDashboard() {

        Label title = new Label("Administrator Dashboard");

        title.setStyle("-fx-font-size: 22px; -fx-font-weight: bold;");

        Button createGroupBtn = new Button("Create Group");

        Button viewGroupsBtn = new Button("View Groups");

        Button collectBtn = new Button("Collect Contributions");

        Button payoutBtn = new Button("Make Payout");

        Button statementBtn = new Button("Group Statements");

        Button deleteGroupBtn = new Button("Delete Group");

        Button logoutBtn = new Button("Logout");

        createGroupBtn.setMaxWidth(Double.MAX_VALUE);

        viewGroupsBtn.setMaxWidth(Double.MAX_VALUE);

        collectBtn.setMaxWidth(Double.MAX_VALUE);

        payoutBtn.setMaxWidth(Double.MAX_VALUE);

        statementBtn.setMaxWidth(Double.MAX_VALUE);

        deleteGroupBtn.setMaxWidth(Double.MAX_VALUE);

        logoutBtn.setMaxWidth(Double.MAX_VALUE);

        createGroupBtn.setOnAction(e -> createGroup());

        viewGroupsBtn.setOnAction(e -> viewAllGroups());

        collectBtn.setOnAction(e -> collectSavings());

        payoutBtn.setOnAction(e -> makePayout());

        statementBtn.setOnAction(e -> viewGroupStatement());

        deleteGroupBtn.setOnAction(e -> deleteGroup());

        logoutBtn.setOnAction(e -> {

            loggedInUser = null;

            showLoginScene();

        });

        VBox layout = new VBox(10, title, createGroupBtn, viewGroupsBtn, collectBtn, payoutBtn, statementBtn, deleteGroupBtn, logoutBtn);

        layout.setPadding(new Insets(20));

        window.setScene(new Scene(layout, 500, 500));

    }

    private void createGroup() {

        if (!"ADMIN".equalsIgnoreCase(loggedInUser.role)) {

            showMessage("Access Denied", "Administrator access required.");

            return;

        }

        TextInputDialog nameDialog = new TextInputDialog();

        nameDialog.setTitle("Create Group");

        nameDialog.setHeaderText("Enter group name");

        nameDialog.showAndWait().ifPresent(groupName -> {

            String cleanedGroupName = groupName.trim();

            if (cleanedGroupName.isEmpty()) {

                showMessage("Invalid Name", "Group name cannot be empty.");

                return;

            }

            if (findGroupByName(cleanedGroupName) != null) {

                showMessage("Group Exists", "A group with this name already exists.");

                return;

            }

            TextInputDialog contributionDialog = new TextInputDialog();

            contributionDialog.setTitle("Monthly Contribution");

            contributionDialog.setHeaderText("Enter fixed monthly contribution");

            contributionDialog.showAndWait().ifPresent(value -> {

                try {

                    double contribution = Double.parseDouble(value);

                    if (contribution <= 0) {

                        showMessage("Invalid Amount", "Contribution must be greater than zero.");

                        return;

                    }

                    saveGroup(cleanedGroupName, contribution);

                } catch (NumberFormatException e) {

                    showMessage("Invalid Input", "Please enter a valid number.");

                }

            });

        });

    }

    private void saveGroup(String groupName, double contribution) {

        String groupSql = "INSERT INTO group_saving_accounts "

                + "(group_name, monthly_contribution, creator_user_id) VALUES (?, ?, ?)";

        String memberSql = "INSERT INTO group_members (group_id, user_id) VALUES (?, ?)";

        String statementSql = "INSERT INTO group_statements (group_id, record) VALUES (?, ?)";

        try (Connection conn = connect()) {

            conn.setAutoCommit(false);

            try (PreparedStatement groupStmt = conn.prepareStatement(groupSql, Statement.RETURN_GENERATED_KEYS);

                 PreparedStatement memberStmt = conn.prepareStatement(memberSql);

                 PreparedStatement statementStmt = conn.prepareStatement(statementSql)) {

                groupStmt.setString(1, groupName);

                groupStmt.setDouble(2, contribution);

                groupStmt.setInt(3, loggedInUser.userId);

                groupStmt.executeUpdate();

                int groupId;

                try (ResultSet keys = groupStmt.getGeneratedKeys()) {

                    if (!keys.next()) {

                        throw new SQLException("Could not create group account.");

                    }

                    groupId = keys.getInt(1);

                }

                memberStmt.setInt(1, groupId);

                memberStmt.setInt(2, loggedInUser.userId);

                memberStmt.executeUpdate();

                statementStmt.setInt(1, groupId);

                statementStmt.setString(2, "Group account created: " + groupName + " by " + loggedInUser.name);

                statementStmt.executeUpdate();

                statementStmt.setInt(1, groupId);

                statementStmt.setString(2, loggedInUser.name + " joined the group.");

                statementStmt.executeUpdate();

                conn.commit();

                showMessage("Success", "Group saving account created successfully.");

            } catch (SQLException e) {

                conn.rollback();

                showMessage("Database Error", e.getMessage());

            } finally {

                conn.setAutoCommit(true);

            }

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

        }

    }

    private void joinGroup() {

        TextInputDialog dialog = new TextInputDialog();

        dialog.setTitle("Join Group");

        dialog.setHeaderText("Enter group name to join");

        dialog.showAndWait().ifPresent(groupName -> {

            GroupRecord group = findGroupByName(groupName.trim());

            if (group == null) {

                showMessage("Not Found", "Group not found.");

                return;

            }

            if (isGroupMember(group.groupId, loggedInUser.userId)) {

                showMessage("Already Joined", "You are already a member of this group.");

                return;

            }

            String memberSql = "INSERT INTO group_members (group_id, user_id) VALUES (?, ?)";

            String statementSql = "INSERT INTO group_statements (group_id, record) VALUES (?, ?)";

            try (Connection conn = connect()) {

                conn.setAutoCommit(false);

                try (PreparedStatement memberStmt = conn.prepareStatement(memberSql);

                     PreparedStatement statementStmt = conn.prepareStatement(statementSql)) {

                    memberStmt.setInt(1, group.groupId);

                    memberStmt.setInt(2, loggedInUser.userId);

                    memberStmt.executeUpdate();

                    statementStmt.setInt(1, group.groupId);

                    statementStmt.setString(2, loggedInUser.name + " joined the group.");

                    statementStmt.executeUpdate();

                    conn.commit();

                    showMessage("Success", "Joined group successfully.");

                } catch (SQLException e) {

                    conn.rollback();

                    showMessage("Database Error", e.getMessage());

                } finally {

                    conn.setAutoCommit(true);

                }

            } catch (SQLException e) {

                showMessage("Database Error", e.getMessage());

            }

        });

    }

    private void viewMyGroups() {

        String sql = "SELECT g.group_name, g.monthly_contribution, g.group_balance "

                + "FROM group_saving_accounts g "

                + "JOIN group_members m ON g.group_id = m.group_id "

                + "WHERE m.user_id = ? "

                + "ORDER BY g.group_name";

        StringBuilder groups = new StringBuilder();

        try (Connection conn = connect();

             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, loggedInUser.userId);

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {

                groups.append("- ")

                        .append(rs.getString("group_name"))

                        .append(" | Contribution: ")

                        .append(rs.getDouble("monthly_contribution"))

                        .append(" | Balance: ")

                        .append(rs.getDouble("group_balance"))

                        .append("\n");

            }

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

            return;

        }

        if (groups.length() == 0) {

            groups.append("You have not joined any group.");

        }

        showTextWindow("My Groups", groups.toString());

    }

    private void viewAllGroups() {

        String sql = "SELECT g.group_name, g.monthly_contribution, g.group_balance, u.name AS creator_name, COUNT(m.user_id) AS member_count "

                + "FROM group_saving_accounts g "

                + "JOIN users u ON g.creator_user_id = u.user_id "

                + "LEFT JOIN group_members m ON g.group_id = m.group_id "

                + "GROUP BY g.group_id "

                + "ORDER BY g.group_name";

        StringBuilder groups = new StringBuilder();

        try (Connection conn = connect();

             PreparedStatement stmt = conn.prepareStatement(sql)) {

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {

                groups.append("- ")

                        .append(rs.getString("group_name"))

                        .append(" | Creator: ")

                        .append(rs.getString("creator_name"))

                        .append(" | Contribution: ")

                        .append(rs.getDouble("monthly_contribution"))

                        .append(" | Balance: ")

                        .append(rs.getDouble("group_balance"))

                        .append(" | Members: ")

                        .append(rs.getInt("member_count"))

                        .append("\n");

            }

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

            return;

        }

        if (groups.length() == 0) {

            groups.append("No groups have been created yet.");

        }

        showTextWindow("All Groups", groups.toString());

    }

    private void viewGroupAccount() {

        GroupRecord group = selectUserGroup();

        if (group == null) return;

        int memberCount = getGroupMemberCount(group.groupId);

        String nextReceiver = getNextPayoutReceiverName(group.groupId, group.payoutIndex);

        String details =

                "Group Name: " + group.groupName + "\n" +

                "Created By: " + group.creatorName + "\n" +

                "Monthly Contribution: " + group.monthlyContribution + "\n" +

                "Group Balance: " + group.groupBalance + "\n" +

                "Members: " + memberCount + "\n";

        if (nextReceiver != null) {

            details += "Next Payout Receiver: " + nextReceiver;

        }

        showTextWindow("Group Account", details);

    }

    private void collectSavings() {

        if (!"ADMIN".equalsIgnoreCase(loggedInUser.role)) {

            showMessage("Access Denied", "Administrator access required.");

            return;

        }

        GroupRecord group = selectUserGroup();

        if (group == null) return;

        String membersSql = "SELECT u.user_id, u.name, u.personal_wallet "

                + "FROM users u "

                + "JOIN group_members m ON u.user_id = m.user_id "

                + "WHERE m.group_id = ? "

                + "ORDER BY m.joined_at, u.user_id";

        String updateWalletSql = "UPDATE users SET personal_wallet = personal_wallet - ? WHERE user_id = ?";

        String updateGroupSql = "UPDATE group_saving_accounts SET group_balance = group_balance + ? WHERE group_id = ?";

        String personalStatementSql = "INSERT INTO personal_statements (user_id, record) VALUES (?, ?)";

        String groupStatementSql = "INSERT INTO group_statements (group_id, record) VALUES (?, ?)";

        try (Connection conn = connect()) {

            conn.setAutoCommit(false);

            try (PreparedStatement membersStmt = conn.prepareStatement(membersSql);

                 PreparedStatement walletStmt = conn.prepareStatement(updateWalletSql);

                 PreparedStatement groupStmt = conn.prepareStatement(updateGroupSql);

                 PreparedStatement personalStmt = conn.prepareStatement(personalStatementSql);

                 PreparedStatement groupStatementStmt = conn.prepareStatement(groupStatementSql)) {

                membersStmt.setInt(1, group.groupId);

                double totalCollected = 0;

                ResultSet rs = membersStmt.executeQuery();

                while (rs.next()) {

                    int userId = rs.getInt("user_id");

                    String memberName = rs.getString("name");

                    double walletBalance = rs.getDouble("personal_wallet");

                    if (walletBalance >= group.monthlyContribution) {

                        walletStmt.setDouble(1, group.monthlyContribution);

                        walletStmt.setInt(2, userId);

                        walletStmt.executeUpdate();

                        personalStmt.setInt(1, userId);

                        personalStmt.setString(2, "Group savings contribution deducted for "

                                + group.groupName + ": " + group.monthlyContribution);

                        personalStmt.executeUpdate();

                        groupStatementStmt.setInt(1, group.groupId);

                        groupStatementStmt.setString(2, memberName + " contributed " + group.monthlyContribution);

                        groupStatementStmt.executeUpdate();

                        totalCollected += group.monthlyContribution;

                    } else {

                        groupStatementStmt.setInt(1, group.groupId);

                        groupStatementStmt.setString(2, memberName + " failed to contribute due to low balance.");

                        groupStatementStmt.executeUpdate();

                    }

                }

                groupStmt.setDouble(1, totalCollected);

                groupStmt.setInt(2, group.groupId);

                groupStmt.executeUpdate();

                conn.commit();

                loggedInUser = findUserByEmail(loggedInUser.email);

                updateBalanceLabel();

                showMessage("Success", "Monthly savings collected: " + totalCollected);

            } catch (SQLException e) {

                conn.rollback();

                showMessage("Database Error", e.getMessage());

            } finally {

                conn.setAutoCommit(true);

            }

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

        }

    }

    private void makePayout() {

        if (!"ADMIN".equalsIgnoreCase(loggedInUser.role)) {

            showMessage("Access Denied", "Administrator access required.");

            return;

        }

        GroupRecord group = selectUserGroup();

        if (group == null) return;

        if (group.groupBalance <= 0) {

            showMessage("No Funds", "Group has no money for payout.");

            return;

        }

        ArrayList<Integer> memberIds = getGroupMemberIds(group.groupId);

        if (memberIds.isEmpty()) {

            showMessage("No Members", "No members available for payout.");

            return;

        }

        int receiverIndex = group.payoutIndex % memberIds.size();

        int receiverUserId = memberIds.get(receiverIndex);

        String receiverName = getUserName(receiverUserId);

        int nextPayoutIndex = (receiverIndex + 1) % memberIds.size();

        String updateReceiverSql = "UPDATE users SET personal_wallet = personal_wallet + ? WHERE user_id = ?";

        String updateGroupSql = "UPDATE group_saving_accounts SET group_balance = 0, payout_index = ? WHERE group_id = ?";

        String personalStatementSql = "INSERT INTO personal_statements (user_id, record) VALUES (?, ?)";

        String groupStatementSql = "INSERT INTO group_statements (group_id, record) VALUES (?, ?)";

        try (Connection conn = connect()) {

            conn.setAutoCommit(false);

            try (PreparedStatement receiverStmt = conn.prepareStatement(updateReceiverSql);

                 PreparedStatement groupStmt = conn.prepareStatement(updateGroupSql);

                 PreparedStatement personalStmt = conn.prepareStatement(personalStatementSql);

                 PreparedStatement groupStatementStmt = conn.prepareStatement(groupStatementSql)) {

                receiverStmt.setDouble(1, group.groupBalance);

                receiverStmt.setInt(2, receiverUserId);

                receiverStmt.executeUpdate();

                groupStmt.setInt(1, nextPayoutIndex);

                groupStmt.setInt(2, group.groupId);

                groupStmt.executeUpdate();

                personalStmt.setInt(1, receiverUserId);

                personalStmt.setString(2, "Received merry-go-round payout from "

                        + group.groupName + ": " + group.groupBalance);

                personalStmt.executeUpdate();

                groupStatementStmt.setInt(1, group.groupId);

                groupStatementStmt.setString(2, receiverName + " received merry-go-round payout of " + group.groupBalance);

                groupStatementStmt.executeUpdate();

                conn.commit();

                loggedInUser = findUserByEmail(loggedInUser.email);

                updateBalanceLabel();

                showMessage("Success", receiverName + " received payout of " + group.groupBalance);

            } catch (SQLException e) {

                conn.rollback();

                showMessage("Database Error", e.getMessage());

            } finally {

                conn.setAutoCommit(true);

            }

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

        }

    }

    private void viewGroupStatement() {

        if (!"ADMIN".equalsIgnoreCase(loggedInUser.role)) {

            showMessage("Access Denied", "Administrator access required.");

            return;

        }

        GroupRecord group = selectUserGroup();

        if (group == null) return;

        String sql = "SELECT record, created_at FROM group_statements WHERE group_id = ? ORDER BY statement_id";

        StringBuilder statement = new StringBuilder();

        try (Connection conn = connect();

             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, group.groupId);

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {

                statement.append("- ")

                        .append(rs.getString("record"))

                        .append(" (")

                        .append(rs.getString("created_at"))

                        .append(")\n");

            }

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

            return;

        }

        if (statement.length() == 0) {

            statement.append("No group statement records yet.");

        }

        showTextWindow("Group Statement", statement.toString());

    }

        private void deleteGroup() {

        GroupRecord group = selectUserGroup();

        if (group == null)
            return;

        Alert confirm =
            new Alert(
                Alert.AlertType.CONFIRMATION,
                "Delete group " + group.groupName + "?",
                ButtonType.YES,
                ButtonType.NO
            );

        confirm.showAndWait();

        if (confirm.getResult() != ButtonType.YES)
            return;

        try (Connection conn = connect()) {

            conn.setAutoCommit(false);

            PreparedStatement s1 =
                conn.prepareStatement(
                    "DELETE FROM group_members WHERE group_id=?"
                );

            PreparedStatement s2 =
                conn.prepareStatement(
                    "DELETE FROM group_statements WHERE group_id=?"
                );

            PreparedStatement s3 =
                conn.prepareStatement(
                    "DELETE FROM group_saving_accounts WHERE group_id=?"
                );

            s1.setInt(1, group.groupId);
            s2.setInt(1, group.groupId);
            s3.setInt(1, group.groupId);

            s1.executeUpdate();
            s2.executeUpdate();
            s3.executeUpdate();

            conn.commit();

            showMessage(
                "Success",
                "Group deleted successfully."
            );

        } catch (Exception e) {

            showMessage(
                "Database Error",
                e.getMessage()
            );
        }
        }

    private GroupRecord selectUserGroup() {

        TextInputDialog dialog = new TextInputDialog();

        dialog.setTitle("Select Group");

        dialog.setHeaderText("Enter group name");

        String groupName = dialog.showAndWait().orElse(null);

        if (groupName == null || groupName.isEmpty()) {

            return null;

        }

        GroupRecord group = findGroupByName(groupName.trim());

        if (group == null) {

            showMessage("Not Found", "Group not found.");

            return null;

        }

        if (!"ADMIN".equalsIgnoreCase(loggedInUser.role)
                && !isGroupMember(group.groupId, loggedInUser.userId)) {

            showMessage(
                    "Access Denied",
                    "You are not a member of this group."
            );

            return null;

        }

        return group;

    }

    private void updateBalanceLabel() {

        balanceLabel.setText("Personal Wallet Balance: " + loggedInUser.personalWallet);

        balanceLabel.setStyle("-fx-font-size: 16px;");

    }

    private User findUserByEmail(String email) {

        String sql = "SELECT * FROM users WHERE LOWER(email) = LOWER(?)";

        try (Connection conn = connect();

             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, email);

            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {

                return new User(

                        rs.getInt("user_id"),

                        rs.getString("name"),

                        rs.getString("email"),

                        rs.getString("password"),

                        rs.getString("role"),

                        rs.getDouble("personal_wallet")

                );

            }

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

        }

        return null;

    }

    private GroupRecord findGroupByName(String groupName) {

        String sql = "SELECT g.group_id, g.group_name, g.monthly_contribution, g.group_balance, "

                + "g.payout_index, u.name AS creator_name "

                + "FROM group_saving_accounts g "

                + "JOIN users u ON g.creator_user_id = u.user_id "

                + "WHERE LOWER(g.group_name) = LOWER(?)";

        try (Connection conn = connect();

             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setString(1, groupName);

            ResultSet rs = stmt.executeQuery();

            if (rs.next()) {

                return new GroupRecord(

                        rs.getInt("group_id"),

                        rs.getString("group_name"),

                        rs.getDouble("monthly_contribution"),

                        rs.getDouble("group_balance"),

                        rs.getInt("payout_index"),

                        rs.getString("creator_name")

                );

            }

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

        }

        return null;

    }

    private boolean isGroupMember(int groupId, int userId) {

        String sql = "SELECT 1 FROM group_members WHERE group_id = ? AND user_id = ?";

        try (Connection conn = connect();

             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, groupId);

            stmt.setInt(2, userId);

            return stmt.executeQuery().next();

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

            return false;

        }

    }

    private int getGroupMemberCount(int groupId) {

        String sql = "SELECT COUNT(*) FROM group_members WHERE group_id = ?";

        try (Connection conn = connect();

             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, groupId);

            ResultSet rs = stmt.executeQuery();

            return rs.next() ? rs.getInt(1) : 0;

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

            return 0;

        }

    }

    private ArrayList<Integer> getGroupMemberIds(int groupId) {

        String sql = "SELECT user_id FROM group_members WHERE group_id = ? ORDER BY joined_at, user_id";

        ArrayList<Integer> memberIds = new ArrayList<>();

        try (Connection conn = connect();

             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, groupId);

            ResultSet rs = stmt.executeQuery();

            while (rs.next()) {

                memberIds.add(rs.getInt("user_id"));

            }

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

        }

        return memberIds;

    }

    private String getNextPayoutReceiverName(int groupId, int payoutIndex) {

        ArrayList<Integer> memberIds = getGroupMemberIds(groupId);

        if (memberIds.isEmpty()) {

            return null;

        }

        return getUserName(memberIds.get(payoutIndex % memberIds.size()));

    }

    private String getUserName(int userId) {

        String sql = "SELECT name FROM users WHERE user_id = ?";

        try (Connection conn = connect();

             PreparedStatement stmt = conn.prepareStatement(sql)) {

            stmt.setInt(1, userId);

            ResultSet rs = stmt.executeQuery();

            return rs.next() ? rs.getString("name") : "Unknown User";

        } catch (SQLException e) {

            showMessage("Database Error", e.getMessage());

            return "Unknown User";

        }

    }

    private void showMessage(String title, String message) {

        Alert alert = new Alert(Alert.AlertType.INFORMATION);

        alert.setTitle(title);

        alert.setHeaderText(null);

        alert.setContentText(message);

        alert.showAndWait();

    }

    private void showTextWindow(String title, String content) {

        TextArea textArea = new TextArea(content);

        textArea.setEditable(false);

        textArea.setWrapText(true);

        Dialog<Void> dialog = new Dialog<>();

        dialog.setTitle(title);

        dialog.getDialogPane().setContent(textArea);

        dialog.getDialogPane().setPrefSize(430, 300);

        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);

        dialog.showAndWait();

    }

    private static class GroupRecord {

        int groupId;

        String groupName;

        double monthlyContribution;

        double groupBalance;

        int payoutIndex;

        String creatorName;

        GroupRecord(

                int groupId,

                String groupName,

                double monthlyContribution,

                double groupBalance,

                int payoutIndex,

                String creatorName

        ) {

            this.groupId = groupId;

            this.groupName = groupName;

            this.monthlyContribution = monthlyContribution;

            this.groupBalance = groupBalance;

            this.payoutIndex = payoutIndex;

            this.creatorName = creatorName;

        }

    }

    public static void main(String[] args) {

        launch(args);

    }

}

