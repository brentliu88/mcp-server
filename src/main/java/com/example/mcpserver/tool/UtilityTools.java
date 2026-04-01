package com.example.mcpserver.tool;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * General-purpose utility tools exposed via MCP.
 *
 * <p>Spring AI 2.0 uses {@code @McpTool} / {@code @McpToolParam} (moved from
 * the community incubator into Spring AI core in 2.0.0-M3).
 *
 * <p>Available tools:
 * <ul>
 *   <li>{@code echo}        – round-trip connectivity test</li>
 *   <li>{@code calculate}   – basic arithmetic (+, -, *, /)</li>
 *   <li>{@code currentTime} – server UTC timestamp</li>
 *   <li>{@code serverInfo}  – metadata about this MCP server</li>
 * </ul>
 */
@Component
public class UtilityTools {

    private static final Logger log = LoggerFactory.getLogger(UtilityTools.class);

    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
                             .withZone(ZoneId.of("UTC"));

    // ------------------------------------------------------------------
    // echo
    // ------------------------------------------------------------------

    @McpTool(
        name = "echo",
        description = "Echo a message back to the caller. Use this to verify end-to-end MCP connectivity."
    )
    public String echo(
            @McpToolParam(description = "The message to echo", required = true) String message) {
        log.info("echo – message='{}'", message);
        return "Echo: " + message;
    }

    // ------------------------------------------------------------------
    // calculate
    // ------------------------------------------------------------------

    @McpTool(
        name = "calculate",
        description = "Perform basic arithmetic. Supported operators: +, -, *, /"
    )
    public String calculate(
            @McpToolParam(description = "First numeric operand", required = true)  double a,
            @McpToolParam(description = "Arithmetic operator: +  -  *  /", required = true) String operator,
            @McpToolParam(description = "Second numeric operand", required = true) double b) {

        log.info("calculate – {} {} {}", a, operator, b);
        double result = switch (operator.trim()) {
            case "+" -> a + b;
            case "-" -> a - b;
            case "*" -> a * b;
            case "/" -> {
                if (b == 0) throw new IllegalArgumentException("Division by zero is not allowed");
                yield a / b;
            }
            default -> throw new IllegalArgumentException(
                    "Unsupported operator '" + operator + "'. Use one of: +  -  *  /");
        };
        return String.format("%.6g %s %.6g = %.6g", a, operator, b, result);
    }

    // ------------------------------------------------------------------
    // currentTime
    // ------------------------------------------------------------------

    @McpTool(
        name = "currentTime",
        description = "Return the current UTC time on the MCP server."
    )
    public String currentTime() {
        String ts = FMT.format(Instant.now());
        log.info("currentTime – {}", ts);
        return "Current server UTC time: " + ts;
    }

    // ------------------------------------------------------------------
    // serverInfo
    // ------------------------------------------------------------------

    @McpTool(
        name = "serverInfo",
        description = "Return metadata and capability information about this MCP server."
    )
    public Map<String, Object> serverInfo() {
        log.info("serverInfo called");
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("name",       "Spring AI MCP Server");
        info.put("version",    "1.0.0");
        info.put("springAi",   "2.0.0-M4");
        info.put("springBoot", "4.0.0");
        info.put("java",       System.getProperty("java.version"));
        info.put("transport",  "Streamable HTTP (SSE + POST on /mcp)");
        info.put("security",   "Mock Bearer Token");
        info.put("tls",        "HTTPS – self-signed cert (dev)");
        info.put("tools", new String[]{
            "echo", "calculate", "currentTime", "serverInfo",
            "listUsers", "getUser", "createUser",
            "listProducts", "getProduct"
        });
        return info;
    }
}
