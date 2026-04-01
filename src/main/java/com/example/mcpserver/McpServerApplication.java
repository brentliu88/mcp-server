package com.example.mcpserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * MCP Server – Spring AI 2.0 edition.
 *
 * <p>Features:
 * <ul>
 *   <li>Streamable HTTP transport  – POST + SSE on /mcp</li>
 *   <li>Mock Bearer-token security – configurable token list</li>
 *   <li>HTTPS / TLS               – self-signed PKCS12 keystore</li>
 *   <li>Mock API tools             – users &amp; products (in-memory)</li>
 *   <li>Utility tools              – echo, calculate, currentTime, serverInfo</li>
 * </ul>
 *
 * <h3>Quick start</h3>
 * <pre>
 *   bash run.sh
 * </pre>
 *
 * <p>Server listens on {@code https://localhost:8443}.
 */
@SpringBootApplication
public class McpServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(McpServerApplication.class, args);
    }
}
