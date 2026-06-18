import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URL;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MpesaMessageApiServer {

    private static final String DEFAULT_DB_URL = "jdbc:sqlite:data/ewallet.db";
    private static final int DEFAULT_PORT = 8080;

    private static final String API_KEY = "mysecret123";

    private static final String AT_API_KEY =
            "atsk_f712f08f8be51eb6c74de79471c53f0d4726110c0f0910e63ec63d9843f503111209d6c3";

    private static final ObjectMapper OBJECT_MAPPER =
            new ObjectMapper();

    private static final Pattern AMOUNT_PATTERN =
            Pattern.compile("(?i)\\bKsh\\s*([0-9,]+(?:\\.\\d{1,2})?)");

    private static final Pattern TRANSACTION_CODE_PATTERN =
            Pattern.compile("^\\s*([A-Z0-9]{8,12})\\b");

    private static final Pattern FROM_PATTERN =
            Pattern.compile("(?i)\\bfrom\\s+(.+?)(?:\\s+on\\s+|\\.\\s*New|$)");

    private static final Pattern TO_PATTERN =
            Pattern.compile("(?i)\\bto\\s+(.+?)(?:\\s+on\\s+|\\.\\s*New|$)");

    public static void main(String[] args) throws Exception {

        int port = args.length > 0
                ? Integer.parseInt(args[0])
                : DEFAULT_PORT;

        Class.forName("org.sqlite.JDBC");

        initializeDatabase();

        HttpServer server = HttpServer.create(
                new InetSocketAddress("0.0.0.0", port),
                0
        );

        server.createContext(
                "/api/health",
                MpesaMessageApiServer::handleHealth
        );

        server.createContext(
                "/api/mpesa/messages",
                MpesaMessageApiServer::handleMpesaMessages
        );

        server.createContext(
                "/api/mpesa/stkcallback",
                MpesaMessageApiServer::handleStkCallback
        );

        server.setExecutor(
                Executors.newFixedThreadPool(8)
        );
        
        server.start();

        Executors.newSingleThreadExecutor()
                .submit(() -> {
                    while (true) {
                        try {
                            processSmsOutbox();
                            Thread.sleep(5000);
                        } catch (Exception e) {
                            e.printStackTrace();
                        }
                    }
                });

        System.out.println(
                "Mpesa Message API running at http://localhost:" + port
        );
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(databaseUrl());
    }

    private static String databaseUrl() {

        String systemPropertyUrl =
                System.getProperty("ewallet.db.url");

        if (!isBlank(systemPropertyUrl)) {
            return systemPropertyUrl;
        }

        String environmentUrl =
                System.getenv("EWALLET_DB_URL");

        if (!isBlank(environmentUrl)) {
            return environmentUrl;
        }

        return DEFAULT_DB_URL;
    }

    private static void initializeDatabase() throws SQLException {

        String sql = "CREATE TABLE IF NOT EXISTS mpesa_messages ("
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
                + "phone_number TEXT NOT NULL,"
                + "message_body TEXT NOT NULL,"
                + "status TEXT NOT NULL DEFAULT 'QUEUED',"
                + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP"
                + ")";

        try (
                Connection conn = connect();
                Statement stmt = conn.createStatement()
        ) {
            stmt.execute(sql);
            stmt.execute(smsOutboxSql);
        }
    }

    private static void processSmsOutbox() {

        String selectSql =
                "SELECT sms_id, phone_number, message_body " +
                        "FROM sms_outbox " +
                        "WHERE status='QUEUED'";

        try (
                Connection conn = connect();
                PreparedStatement stmt = conn.prepareStatement(selectSql);
                ResultSet rs = stmt.executeQuery()
        ) {

            while (rs.next()) {

                int smsId = rs.getInt("sms_id");

                String phone = rs.getString("phone_number");

                String message = rs.getString("message_body");

                boolean sent = sendSms(phone, message);

                String updateSql =
                        "UPDATE sms_outbox " +
                                "SET status=? " +
                                "WHERE sms_id=?";

                try (
                        PreparedStatement updateStmt =
                                conn.prepareStatement(updateSql)
                ) {
                    updateStmt.setString(
                            1,
                            sent ? "SENT" : "FAILED"
                    );

                    updateStmt.setInt(2, smsId);

                    updateStmt.executeUpdate();
                }
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

        private static boolean sendSms(
            String phoneNumber,
            String message
    ) {

        try {

            String username = "sandbox";

            URL url = new URL(
                    "https://api.sandbox.africastalking.com/version1/messaging"
            );

            HttpURLConnection conn =
                    (HttpURLConnection)
                            url.openConnection();

            conn.setRequestMethod("POST");
            conn.setDoOutput(true);

            conn.setRequestProperty(
                    "apiKey",
                    AT_API_KEY
            );

            conn.setRequestProperty(
                    "Content-Type",
                    "application/x-www-form-urlencoded"
            );

            String body =
                    "username=" +
                    URLEncoder.encode(username, "UTF-8")
                    + "&to=" +
                    URLEncoder.encode(phoneNumber, "UTF-8")
                    + "&message=" +
                    URLEncoder.encode(message, "UTF-8");

            try (OutputStream os =
                         conn.getOutputStream()) {

                os.write(body.getBytes(StandardCharsets.UTF_8));
            }

            int responseCode =
                    conn.getResponseCode();

            System.out.println(
                    "[SMS] Response Code: "
                            + responseCode
            );

            BufferedReader reader =
                    new BufferedReader(
                            new InputStreamReader(
                                    responseCode >= 400
                                            ? conn.getErrorStream()
                                            : conn.getInputStream()
                            )
                    );

            String line;

            while ((line = reader.readLine()) != null) {
                System.out.println(line);
            }

            reader.close();

            return responseCode == 200
                    || responseCode == 201;

        } catch (Exception e) {

            e.printStackTrace();

            return false;
        }
    }

    private static void handleHealth(HttpExchange exchange)
            throws IOException {

        if (!"GET".equals(exchange.getRequestMethod())) {

            sendJson(
                    exchange,
                    405,
                    "{\"error\":\"Method not allowed\"}"
            );

            return;
        }

        sendJson(
                exchange,
                200,
                "{\"status\":\"ok\",\"timestamp\":\""
                        + System.currentTimeMillis()
                        + "\"}"
        );
    }

    private static void handleMpesaMessages(HttpExchange exchange)
            throws IOException {

        try {

            String apiKey =
                    exchange.getRequestHeaders()
                            .getFirst("X-API-KEY");

            if (!API_KEY.equals(apiKey)) {

                sendJson(
                        exchange,
                        401,
                        "{\"error\":\"Unauthorized\"}"
                );

                return;
            }

            String method = exchange.getRequestMethod();

            String path = exchange.getRequestURI().getPath();

            String basePath = "/api/mpesa/messages";

            String remainingPath =
                    path.length() > basePath.length()
                            ? path.substring(basePath.length())
                            : "";

            if (remainingPath.isEmpty()
                    || "/".equals(remainingPath)) {

                if ("POST".equals(method)) {
                    createMessage(exchange);
                    return;
                }

                if ("GET".equals(method)) {
                    listMessages(exchange);
                    return;
                }
            }

            String[] parts = remainingPath.split("/");

            if (parts.length >= 2 && !parts[1].isBlank()) {

                int messageId = Integer.parseInt(parts[1]);

                if (parts.length == 2 && "GET".equals(method)) {
                    getMessage(exchange, messageId);
                    return;
                }

                if (
                        parts.length == 3
                                && "process".equals(parts[2])
                                && "POST".equals(method)
                ) {
                    processMessage(exchange, messageId);
                    return;
                }
            }

            sendJson(
                    exchange,
                    404,
                    "{\"error\":\"Endpoint not found\"}"
            );

        } catch (NumberFormatException e) {

            sendJson(
                    exchange,
                    400,
                    "{\"error\":\"Invalid message id\"}"
            );

        } catch (IllegalArgumentException e) {

            sendJson(
                    exchange,
                    400,
                    "{\"error\":\""
                            + jsonEscape(e.getMessage())
                            + "\"}"
            );

        } catch (SQLException e) {

            sendJson(
                    exchange,
                    500,
                    "{\"error\":\"Database error: "
                            + jsonEscape(e.getMessage())
                            + "\"}"
            );
        }
    }

    private static void handleStkCallback(
            HttpExchange exchange)
            throws IOException {
                String body = new String(
                                exchange.getRequestBody().readAllBytes(),
                                StandardCharsets.UTF_8
                );

                System.out.println("STK CALLBACK:");
                System.out.println(body);

                // Try to parse common STK callback structure and extract metadata
                BigDecimal amount = null;
                String receipt = null;
                String phone = null;

                try {
                        Map<String, Object> payload = OBJECT_MAPPER.readValue(
                                        body,
                                        new TypeReference<Map<String, Object>>() {}
                        );

                        Object bodyObj = payload.get("Body");

                        if (bodyObj instanceof Map) {
                                Map<?, ?> bodyMap = (Map<?, ?>) bodyObj;
                                Object stkObj = bodyMap.get("stkCallback");

                                if (stkObj instanceof Map) {
                                        Map<?, ?> stkMap = (Map<?, ?>) stkObj;
                                        Object cbMeta = stkMap.get("CallbackMetadata");

                                        if (cbMeta instanceof Map) {
                                                Object itemsObj = ((Map<?, ?>) cbMeta).get("Item");

                                                if (itemsObj instanceof Iterable) {
                                                        for (Object itemObj : (Iterable<?>) itemsObj) {
                                                                if (!(itemObj instanceof Map)) continue;

                                                                Map<?, ?> item = (Map<?, ?>) itemObj;
                                                                Object nameObj = item.get("Name");
                                                                Object valueObj = item.get("Value");

                                                                String name = nameObj == null ? "" : nameObj.toString();

                                                                if (valueObj != null) {
                                                                        if ("Amount".equalsIgnoreCase(name)) {
                                                                                try {
                                                                                        amount = new BigDecimal(valueObj.toString());
                                                                                } catch (Exception ignored) {
                                                                                }
                                                                        } else if (name.toLowerCase(Locale.ROOT).contains("receipt")) {
                                                                                receipt = valueObj.toString();
                                                                        } else if (name.toLowerCase(Locale.ROOT).contains("phone")) {
                                                                                phone = valueObj.toString();
                                                                        }
                                                                }
                                                        }

                                                        // Immediately after the loop, print the extracted values
                                                        System.out.println("==============");
                                                        System.out.println("Amount  : " + amount);
                                                        System.out.println("Receipt : " + receipt);
                                                        System.out.println("Phone   : " + phone);
                                                        System.out.println("==============");
                                                }
                                        }
                                }
                        }

                } catch (IOException e) {
                    // ignore parsing errors beyond logging
                    System.out.println("Failed to parse STK callback JSON: " + e.getMessage());
                }

                // Additional debugging and DB update flow
                try {

                    com.fasterxml.jackson.databind.JsonNode root =
                            OBJECT_MAPPER.readTree(body);

                    com.fasterxml.jackson.databind.JsonNode callback = root
                            .path("Body")
                            .path("stkCallback");

                    int resultCode = callback.path("ResultCode").asInt();

                    if (resultCode == 0) {

                        System.out.println("Payment successful");

                        // Extract Amount, Receipt, Phone

                        System.out.println("Amount  : " + amount);
                        System.out.println("Receipt : " + receipt);
                        System.out.println("Phone   : " + phone);

                        System.out.println("About to connect to database...");

                        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:data/ewallet.db");
                             PreparedStatement ps = conn.prepareStatement(
                                     "UPDATE users SET personal_wallet = personal_wallet + ? WHERE phone = ?"
                             )) {

                            System.out.println("Database connected.");

                            ps.setDouble(1, amount == null ? 0.0 : amount.doubleValue());
                            ps.setString(2, phone);

                            int updated = ps.executeUpdate();

                            System.out.println("Wallets updated: " + updated);
                            PreparedStatement txStmt = conn.prepareStatement(
                                    "INSERT INTO mpesa_transactions " +
                                    "(receipt_no, phone, amount, transaction_type, created_at) " +
                                    "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)"
                            );

                            txStmt.setString(1, receipt);
                            txStmt.setString(2, phone);
                            txStmt.setBigDecimal(3, amount);
                            txStmt.setString(4, "DEPOSIT");

                            txStmt.executeUpdate();

                            System.out.println("Transaction saved.");
                        }
                    }

                } catch (Exception e) {

                    System.out.println("ERROR OCCURRED:");
                    e.printStackTrace();
                }

                sendJson(
                        exchange,
                        200,
                        "{\"ResultCode\":0,\"ResultDesc\":\"Accepted\"}"
                );
        }

    private static void createMessage(HttpExchange exchange)
            throws IOException, SQLException {

        Map<String, String> payload = readPayload(exchange);

        String rawMessage = firstNonBlank(
                payload.get("message"),
                payload.get("rawMessage")
        );

        if (isBlank(rawMessage)) {
            throw new IllegalArgumentException(
                    "message is required"
            );
        }

        MpesaMessage message = parseMpesaMessage(rawMessage);

        message.userId = parseOptionalInt(payload.get("userId"));

        message.phoneNumber = trimToNull(
                firstNonBlank(
                        payload.get("phoneNumber"),
                        payload.get("phone")
                )
        );

        message.transactionCode = trimToNull(
                firstNonBlank(
                        payload.get("transactionCode"),
                        message.transactionCode
                )
        );

        message.transactionType = firstNonBlank(
                payload.get("transactionType"),
                message.transactionType
        );

        message.amount = parseOptionalBigDecimal(
                firstNonBlank(
                        payload.get("amount"),
                        valueOf(message.amount)
                )
        );

        message.senderReceiver = trimToNull(
                firstNonBlank(
                        payload.get("senderReceiver"),
                        message.senderReceiver
                )
        );

        message.rawMessage = rawMessage;

        System.out.println(
                "[MPESA] Incoming message: " + rawMessage
        );

        System.out.println(
                "[MPESA] Parsed amount: " + message.amount
        );

        System.out.println(
                "[MPESA] Parsed type: " + message.transactionType
        );

        String sql = "INSERT INTO mpesa_messages "
                + "(user_id, phone_number, transaction_code, transaction_type, amount, sender_receiver, raw_message) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (
                Connection conn = connect();
                PreparedStatement stmt = conn.prepareStatement(
                        sql,
                        Statement.RETURN_GENERATED_KEYS
                )
        ) {

            try {

                setNullableInt(stmt, 1, message.userId);
                stmt.setString(2, message.phoneNumber);
                stmt.setString(3, message.transactionCode);
                stmt.setString(4, message.transactionType);
                setNullableBigDecimal(stmt, 5, message.amount);
                stmt.setString(6, message.senderReceiver);
                stmt.setString(7, message.rawMessage);

                stmt.executeUpdate();

                try (ResultSet keys = stmt.getGeneratedKeys()) {
                    if (keys.next()) {
                        message.messageId = keys.getInt(1);
                    }
                }

            } catch (SQLException e) {

                if (
                        e.getMessage() != null
                                && e.getMessage().contains("UNIQUE")
                ) {

                    sendJson(
                            exchange,
                            409,
                            "{\"error\":\"Duplicate transaction\"}"
                    );

                    return;
                }

                throw e;
            }
        }

        if (
                message.userId != null
                        && message.amount != null
                        && (
                        "RECEIVED".equals(message.transactionType)
                                || "DEPOSIT".equals(message.transactionType)
                )
        ) {

            try (Connection conn = connect()) {

                conn.setAutoCommit(false);

                try {

                    updateWallet(conn, message);

                    markProcessed(conn, message.messageId);

                    conn.commit();

                    message.processed = true;

                    System.out.println(
                            "[MPESA] Wallet updated successfully"
                    );

                } catch (SQLException e) {

                    conn.rollback();

                    throw e;

                } finally {

                    conn.setAutoCommit(true);
                }
            }
        }

        sendJson(exchange, 201, messageToJson(message));
    }

    private static MpesaMessage parseMpesaMessage(
            String rawMessage
    ) {

        MpesaMessage message = new MpesaMessage();

        String lower = rawMessage.toLowerCase(Locale.ROOT);

        Matcher codeMatcher =
                TRANSACTION_CODE_PATTERN.matcher(rawMessage);

        if (codeMatcher.find()) {
            message.transactionCode = codeMatcher.group(1);
        }

        Matcher amountMatcher =
                AMOUNT_PATTERN.matcher(rawMessage);

        if (amountMatcher.find()) {

            message.amount = new BigDecimal(
                    amountMatcher.group(1)
                            .replace(",", "")
            );
        }

        if (lower.contains("received")) {

            message.transactionType = "RECEIVED";

            message.senderReceiver =
                    matchGroup(FROM_PATTERN, rawMessage);

        } else if (
                lower.contains("sent")
                        || lower.contains("paid")
        ) {

            message.transactionType = "SENT";

            message.senderReceiver =
                    matchGroup(TO_PATTERN, rawMessage);

        } else if (
                lower.contains("withdraw")
                        || lower.contains("withdrawn")
                        || lower.contains("withdrawal")
        ) {

            message.transactionType = "WITHDRAWAL";

        } else {

            message.transactionType = "UNKNOWN";
        }

        return message;
    }

    private static Map<String, String> parseFlatJson(
            String json
    ) {

        try {

            return OBJECT_MAPPER.readValue(
                    json,
                    new TypeReference<Map<String, String>>() {}
            );

        } catch (Exception e) {

            throw new IllegalArgumentException(
                    "Invalid JSON payload"
            );
        }
    }

    private static Map<String, String> readPayload(
            HttpExchange exchange
    ) throws IOException {

        String body = readBody(exchange.getRequestBody());

        String contentType =
                exchange.getRequestHeaders()
                        .getFirst("Content-Type");

        if (
                contentType != null
                        && contentType.toLowerCase(Locale.ROOT)
                        .contains("application/json")
        ) {
            return parseFlatJson(body);
        }

        return parseQuery(body);
    }

    private static String readBody(InputStream input)
            throws IOException {

        return new String(
                input.readAllBytes(),
                StandardCharsets.UTF_8
        );
    }

    private static void sendJson(
            HttpExchange exchange,
            int statusCode,
            String body
    ) throws IOException {

        byte[] bytes =
                body.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=utf-8"
        );

        exchange.getResponseHeaders().set(
                "Access-Control-Allow-Origin",
                "*"
        );

        exchange.sendResponseHeaders(
                statusCode,
                bytes.length
        );

        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private static void listMessages(HttpExchange exchange)
            throws IOException, SQLException {

        String sql = "SELECT * FROM mpesa_messages "
                + "ORDER BY received_at DESC";

        List<MpesaMessage> messages = new ArrayList<>();

        try (
                Connection conn = connect();
                PreparedStatement stmt = conn.prepareStatement(sql);
                ResultSet rs = stmt.executeQuery()
        ) {
            while (rs.next()) {
                messages.add(mapMessage(rs));
            }
        }

        sendJson(
                exchange,
                200,
                OBJECT_MAPPER.writeValueAsString(messages)
        );
    }

    private static void getMessage(
            HttpExchange exchange,
            int messageId
    ) throws IOException, SQLException {

        String sql = "SELECT * FROM mpesa_messages "
                + "WHERE message_id = ?";

        try (
                Connection conn = connect();
                PreparedStatement stmt = conn.prepareStatement(sql)
        ) {
            stmt.setInt(1, messageId);

            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    sendJson(
                            exchange,
                            404,
                            "{\"error\":\"Message not found\"}"
                    );
                    return;
                }

                sendJson(
                        exchange,
                        200,
                        OBJECT_MAPPER.writeValueAsString(
                                mapMessage(rs)
                        )
                );
            }
        }
    }

    private static void processMessage(
            HttpExchange exchange,
            int messageId
    ) throws IOException, SQLException {

        try (Connection conn = connect()) {
            int updated;

            try (PreparedStatement stmt = conn.prepareStatement(
                    "UPDATE mpesa_messages SET processed = 1 "
                            + "WHERE message_id = ?"
            )) {
                stmt.setInt(1, messageId);
                updated = stmt.executeUpdate();
            }

            if (updated == 0) {
                sendJson(
                        exchange,
                        404,
                        "{\"error\":\"Message not found\"}"
                );
                return;
            }
        }

        sendJson(
                exchange,
                200,
                "{\"status\":\"processed\"}"
        );
    }

    private static void updateWallet(
            Connection conn,
            MpesaMessage message
    ) throws SQLException {

        if (message.userId == null || message.amount == null) {
            throw new SQLException("Missing wallet update context");
        }

        String sql = "UPDATE users SET personal_wallet = personal_wallet + ? "
                + "WHERE user_id = ?";

        try (PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setBigDecimal(1, message.amount);
            stmt.setInt(2, message.userId);

                        int updated = stmt.executeUpdate();

                        System.out.println("Wallets updated: " + updated);

                        if (updated == 0) {
                                throw new SQLException("User not found");
                        }
        }
    }

    private static void markProcessed(
            Connection conn,
            int messageId
    ) throws SQLException {

        try (PreparedStatement stmt = conn.prepareStatement(
                "UPDATE mpesa_messages SET processed = 1 "
                        + "WHERE message_id = ?"
        )) {
            stmt.setInt(1, messageId);
            stmt.executeUpdate();
        }
    }

    private static String messageToJson(MpesaMessage message)
            throws IOException {

        return OBJECT_MAPPER.writeValueAsString(message);
    }

    private static MpesaMessage mapMessage(ResultSet rs)
            throws SQLException {

        MpesaMessage message = new MpesaMessage();

        message.messageId = rs.getInt("message_id");
        message.userId = rs.getObject("user_id") == null
                ? null
                : rs.getInt("user_id");
        message.phoneNumber = rs.getString("phone_number");
        message.transactionCode = rs.getString("transaction_code");
        message.transactionType = rs.getString("transaction_type");
        message.amount = rs.getBigDecimal("amount");
        message.senderReceiver = rs.getString("sender_receiver");
        message.rawMessage = rs.getString("raw_message");
        message.processed = rs.getInt("processed") == 1;

        return message;
    }

    private static String matchGroup(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(1).trim() : null;
    }

    private static Map<String, String> parseQuery(String query) {

        Map<String, String> values = new HashMap<>();

        if (isBlank(query)) {
            return values;
        }

        String[] pairs = query.split("&");

        for (String pair : pairs) {

            int separator = pair.indexOf('=');

            String key = separator >= 0
                    ? pair.substring(0, separator)
                    : pair;

            String value = separator >= 0
                    ? pair.substring(separator + 1)
                    : "";

            values.put(
                    urlDecode(key),
                    urlDecode(value)
            );
        }

        return values;
    }

    private static String urlDecode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String trimToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    private static String firstNonBlank(
            String first,
            String second
    ) {
        return !isBlank(first) ? first : second;
    }

    private static Integer parseOptionalInt(String value) {
        return isBlank(value)
                ? null
                : Integer.parseInt(value.trim());
    }

    private static BigDecimal parseOptionalBigDecimal(
            String value
    ) {
        return isBlank(value)
                ? null
                : new BigDecimal(
                value.trim().replace(",", "")
        );
    }

    private static String valueOf(BigDecimal value) {
        return value == null
                ? null
                : value.toPlainString();
    }

    private static void setNullableInt(
            PreparedStatement stmt,
            int index,
            Integer value
    ) throws SQLException {

        if (value == null) {
            stmt.setObject(index, null);
        } else {
            stmt.setInt(index, value);
        }
    }

    private static void setNullableBigDecimal(
            PreparedStatement stmt,
            int index,
            BigDecimal value
    ) throws SQLException {

        if (value == null) {
            stmt.setObject(index, null);
        } else {
            stmt.setBigDecimal(index, value);
        }
    }

    private static String jsonEscape(String value) {

        if (value == null) {
            return "";
        }

        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n");
    }

    private static class MpesaMessage {

        int messageId;
        Integer userId;
        String phoneNumber;
        String transactionCode;
        String transactionType;
        BigDecimal amount;
        String senderReceiver;
        String rawMessage;
        boolean processed;
    }
}