package com.zen.handlers;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NotesHandler implements HttpHandler {
    private static final String DATA_FILE = "data/notes.json";

    @Override
    public void handle(HttpExchange exchange) throws IOException {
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
            } else {
                sendResponse(exchange, 405, "Method Not Allowed");
            }
        } catch (Exception e) {
            e.printStackTrace();
            sendResponse(exchange, 500, "Internal Server Error: " + e.getMessage());
        }
    }

    private void handleGet(HttpExchange exchange) throws IOException {
        String content = loadNoteContent();
        String json = String.format("{\"content\":\"%s\"}", escapeJson(content));
        sendJsonResponse(exchange, 200, json);
    }

    private void handlePost(HttpExchange exchange) throws IOException {
        String body = readRequestBody(exchange);
        String content = getValueOfJson(body, "content");
        if (content == null) {
            sendResponse(exchange, 400, "Bad Request: content is required");
            return;
        }

        saveNoteContent(content);
        String json = String.format("{\"success\":true,\"content\":\"%s\"}", escapeJson(content));
        sendJsonResponse(exchange, 200, json);
    }

    private synchronized String loadNoteContent() {
        File file = new File(DATA_FILE);
        if (!file.exists()) {
            return "Welcome to your Zen Dashboard! Start writing your notes here. They are automatically saved to the Java backend.";
        }

        try {
            String json = new String(Files.readAllBytes(Paths.get(DATA_FILE)), StandardCharsets.UTF_8);
            // Match content inside json: {"content":"..."}
            // Group 1 matches anything between the quotes of the content key
            Pattern pattern = Pattern.compile("\\{\\s*\"content\"\\s*:\\s*\"(.*)\"\\s*\\}", Pattern.DOTALL);
            Matcher matcher = pattern.matcher(json);
            if (matcher.find()) {
                return unescapeJson(matcher.group(1));
            }
        } catch (IOException e) {
            System.err.println("Error reading notes file: " + e.getMessage());
        }
        return "";
    }

    private synchronized void saveNoteContent(String content) {
        File file = new File(DATA_FILE);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        String json = String.format("{\"content\":\"%s\"}", escapeJson(content));
        try (FileWriter writer = new FileWriter(file)) {
            writer.write(json);
        } catch (IOException e) {
            System.err.println("Error writing notes file: " + e.getMessage());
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
        // Matches the string literal value for a key in flat JSON
        // Regex looks for "key" : "value" and captures value
        // Note: handles escaped quotes inside the value
        String patternStr = "\"" + key + "\"\\s*:\\s*\"(.*)\"\\s*\\}$";
        Pattern pattern = Pattern.compile("\"" + key + "\"\\s*:\\s*\"(.*)\"\\s*\\}?", Pattern.DOTALL);
        Matcher matcher = pattern.matcher(json);
        if (matcher.find()) {
            String val = matcher.group(1);
            // If the JSON trailing character is a quote, strip it or check matching
            if (val.endsWith("\"")) {
                val = val.substring(0, val.length() - 1);
            }
            return val;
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

    private static String unescapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\\\", "\\")
                .replace("\\\"", "\"")
                .replace("\\r", "\r")
                .replace("\\n", "\n")
                .replace("\\t", "\t");
    }

    private void setCorsHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Content-Type");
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
