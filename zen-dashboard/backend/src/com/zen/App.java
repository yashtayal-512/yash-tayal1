package com.zen;

import com.sun.net.httpserver.HttpServer;
import com.zen.handlers.NotesHandler;
import com.zen.handlers.StaticFileHandler;
import com.zen.handlers.TaskHandler;

import java.io.IOException;
import java.net.InetSocketAddress;

public class App {
    public static void main(String[] args) {
        int port = 8085;
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
            
            // Create and register contexts
            server.createContext("/", new StaticFileHandler());
            server.createContext("/api/tasks", new TaskHandler());
            server.createContext("/api/notes", new NotesHandler());
            
            // Set executor to default (null)
            server.setExecutor(null);
            
            System.out.println("=========================================");
            System.out.println(" Zen Dashboard Server is running!");
            System.out.println(" URL: http://localhost:" + port);
            System.out.println(" Press Ctrl+C to stop the server.");
            System.out.println("=========================================");
            
            server.start();
        } catch (IOException e) {
            System.err.println("Failed to start server: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
