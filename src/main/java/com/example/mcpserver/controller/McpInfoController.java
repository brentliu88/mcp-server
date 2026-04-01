package com.example.mcpserver.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Custom informational endpoint that describes the running MCP server.
 *
 * <p>Requires a valid Bearer token (enforced by {@link com.example.mcpserver.security.SecurityConfig}).
 *
 * <pre>
 *   GET https://localhost:8443/mcp/info
 *   Authorization: Bearer mock-token-12345
 * </pre>
 */
@RestController
@RequestMapping("/mcp")
public class McpInfoController {

    @Value("${spring.application.name:mcp-server}")
    private String appName;

    @Value("${server.port:8443}")
    private int serverPort;

    @GetMapping("/info")
    public ResponseEntity<Map<String, Object>> info() {
        // Use LinkedHashMap to avoid Map.of()'s 10-entry limit
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("server",    appName);
        body.put("timestamp", Instant.now().toString());
        body.put("port",      serverPort);
        body.put("protocol",  "MCP 2025-03-26");
        body.put("transport", "Streamable HTTP (POST + GET/SSE on /mcp)");
        body.put("endpoints", Map.of(
            "mcp_post", "POST /mcp  - JSON-RPC 2.0",
            "mcp_sse",  "GET  /mcp  - SSE stream",
            "info",     "GET  /mcp/info  - this endpoint"
        ));
        body.put("auth", Map.of(
            "type",   "Bearer Token",
            "header", "Authorization: Bearer <token>",
            "config", "application.properties -> mcp.security.tokens"
        ));
        body.put("tls", Map.of(
            "keystore", "classpath:keystore.p12",
            "note",     "Self-signed certificate - for development only"
        ));
        body.put("springAi",   "2.0.0-M4");
        body.put("springBoot", "4.0.0");
        body.put("java",       System.getProperty("java.version"));
        return ResponseEntity.ok(body);
    }
}
