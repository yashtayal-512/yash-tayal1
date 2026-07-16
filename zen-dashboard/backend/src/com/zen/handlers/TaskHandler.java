package com.zen.handlers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TaskHandler implements HttpHandler {
    private static final String DATA_FILE = "data/tasks.json";

    public static class Task {
        public String id;
        public String title;
        public boolean completed;

        public Task(String id, String title, boolean completed) {
            this.id = id;
            this.title = title;
            this.completed = completed;
        }

        public String toJson() {
            return String.format("{\"id\":\"%s\",\"title\":\"%s\",\"completed\":%b}",
                    escapeJson(id), escapeJson(title), completed);
        }
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        // Handle preflight OPTIONS request
        if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
            setCorsHeaders(exchange);
            exchange.sendResponseHeaders(204, -1);
            return;
        }

        setCorsHeaders(exchange);
        String method = exchange.getRequestMethod();

        try {
            if ("GET".equalsIgnoreCase(method)) {
                handleGet(exchange);
            } else if ("POST".equalsIgnoreCase(method)) {
                handlePost(exchange);
            } else if ("PUT".equalsIgnoreCase(method)) {
                handlePut(exchange);
            } else if ("DELETE".equalsIgnoreCase(method)) {
                handleDelete(exchange);
            } else {
                sendResponse(exchange, 405, "Method Not Allowed");
            }
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "Internal Server Error: " + e.getMessage());
        }
    }

    private void handleGet(HttpExchange exchange) throws IOException {
        List<Task> tasks = loadTasks();
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < tasks.size(); i++) {
            sb.append(tasks.get(i).toJson());
            if (i < tasks.size() - 1) {
                sb.append(",");
            }
        }
        sb.append("]");
        sendJsonResponse(exchange, 200, sb.toString());
    }

    private void handlePost(HttpExchange exchange) throws IOException {
        String body = readRequestBody(exchange);
        String title = getValueOfJson(body, "title");
        if (title == null || title.trim().isEmpty()) {
            sendResponse(exchange, 400, "Bad Request: title is required");
            return;
        }

        List<Task> tasks = loadTasks();
        Task newTask = new Task(UUID.randomUUID().toString(), title.trim(), false);
        tasks.add(newTask);
        saveTasks(tasks);

        sendJsonResponse(exchange, 201, newTask.toJson());
    }

    private void handlePut(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getQuery();
        String id = getQueryParam(query, "id");
        if (id == null) {
            sendResponse(exchange, 400, "Bad Request: id query parameter is required");
            return;
        }

        List<Task> tasks = loadTasks();
        Task targetTask = null;
        for (Task task : tasks) {
            if (task.id.equals(id)) {
                task.completed = !task.completed; // Toggle status
                targetTask = task;
                break;
            }
        }

        if (targetTask == null) {
            sendResponse(exchange, 404, "Task Not Found");
            return;
        }

        saveTasks(tasks);
        sendJsonResponse(exchange, 200, targetTask.toJson());
    }

    private void handleDelete(HttpExchange exchange) throws IOException {
        String query = exchange.getRequestURI().getQuery();
        String id = getQueryParam(query, "id");
        if (id == null) {
            sendResponse(exchange, 400, "Bad Request: id query parameter is required");
            return;
        }

        List<Task> tasks = loadTasks();
        boolean removed = tasks.removeIf(task -> task.id.equals(id));

        if (!removed) {
            sendResponse(exchange, 404, "Task Not Found");
            return;
        }

        saveTasks(tasks);
        sendJsonResponse(exchange, 200, "{\"success\":true}");
    }

    // Helper Methods for Tasks Persistence & JSON Parsing
    private synchronized List<Task> loadTasks() {
        List<Task> list = new ArrayList<>();
        File file = new File(DATA_FILE);
        if (!file.exists()) {
            return list;
        }

        try {
            String json = new String(Files.readAllBytes(Paths.get(DATA_FILE)), StandardCharsets.UTF_8);
            // Matches: {"id":"...","title":"...","completed":...}
            Pattern pattern = Pattern.compile("\\{\\s*\"id\"\\s*:\\s*\"([^\"]*)\"\\s*,\\s*\"title\"\\s*:\\s*\"([^\"]*)\"\\s*,\\s*\"completed\"\\s*:\\s*(true|false)\\s*\\}");
            Matcher matcher = pattern.matcher(json);
            while (matcher.find()) {
                String id = matcher.group(1);
                String title = matcher.group(2);
                boolean completed = Boolean.parseBoolean(matcher.group(3));
                list.add(new Task(id, title, completed));
            }
        } catch (IOException e) {
            System.err.println("Error reading tasks file: " + e.getMessage());
        }
        return list;
    }

    private synchronized void saveTasks(List<Task> tasks) {
        File file = new File(DATA_FILE);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        StringBuilder sb = new StringBuilder("[\n");
        for (int i = 0; i < tasks.size(); i++) {
            sb.append("  ").append(tasks.get(i).toJson());
            if (i < tasks.size() - 1) {
                sb.append(",\n");
            }
        }
        sb.append("\n]");

        try (FileWriter writer = new FileWriter(file)) {
            writer.write(sb.toString());
        } catch (IOException e) {
            System.err.println("Error writing tasks file: " + e.getMessage());
        }
    }

    private String readRequestBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody();
             ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[1024];
            int length;
            while ((length = is.read(buffer)) != -1) {
                bos.write(buffer, 0, length);
            }
            return bos.toString(StandardCharsets.UTF_8.name());
        }
    }

    private String getValueOfJson(String json, String key) {
        String patternStr = "\"" + key + "\"\\s*:\\s*";
        Pattern pattern = Pattern.compile(patternStr + "(?:\"([^\"]*)\"|(true|false|null|\\d+))");
        Matcher matcher = pattern.matcher(json);
        if (matcher.find()) {
            if (matcher.group(1) != null) {
                return matcher.group(1); // Quoted string
            }
            return matcher.group(2); // Boolean/number/null
        }
        return null;
    }

    private String getQueryParam(String query, String paramName) {
        if (query == null) return null;
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            int idx = pair.indexOf("=");
            if (idx > 0) {
                String key = pair.substring(0, idx);
                String value = pair.substring(idx + 1);
                if (key.equals(paramName)) {
                    return value;
                }
            }
        }
        return null;
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t");
    }

    private void setCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type, Authorization");
    }

    private void sendResponse(HttpExchange exchange, int statusCode, String message) throws IOException {
        byte[] response = message.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(statusCode, response.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response);
        }
    }

    private void sendJsonResponse(HttpExchange exchange, int statusCode, String json) throws IOException {
        byte[] response = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(statusCode, response.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response);
        }
    }
}
