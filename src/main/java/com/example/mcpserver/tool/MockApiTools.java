package com.example.mcpserver.tool;

import com.example.mcpserver.service.MockApiService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Mock REST-API tools exposed via MCP.
 *
 * <p>Simulates a simple CRUD backend (in-memory) for Users and Products,
 * demonstrating how a real business service can be wrapped as MCP tools.
 *
 * <h3>Users</h3>
 * {@code listUsers}, {@code getUser}, {@code createUser}
 *
 * <h3>Products</h3>
 * {@code listProducts}, {@code getProduct}
 */
@Component
public class MockApiTools {

    private static final Logger log = LoggerFactory.getLogger(MockApiTools.class);

    private final MockApiService api;

    public MockApiTools(MockApiService api) {
        this.api = api;
    }

    // ------------------------------------------------------------------
    // Users
    // ------------------------------------------------------------------

    @McpTool(
        name = "listUsers",
        description = "List all users in the mock API. Returns id, name, email, role, createdAt and status."
    )
    public List<Map<String, Object>> listUsers() {
        log.info("listUsers called");
        return api.getAllUsers();
    }

    @McpTool(
        name = "getUser",
        description = "Retrieve a single user by their numeric ID from the mock API."
    )
    public Map<String, Object> getUser(
            @McpToolParam(description = "Numeric user ID (e.g. 1, 2, 3)", required = true) int userId) {
        log.info("getUser – id={}", userId);
        return api.getUserById(userId)
                  .orElseThrow(() -> new IllegalArgumentException("User not found: id=" + userId));
    }

    @McpTool(
        name = "createUser",
        description = "Create a new user in the mock API store. Returns the new user with a generated ID."
    )
    public Map<String, Object> createUser(
            @McpToolParam(description = "Full name",  required = true) String name,
            @McpToolParam(description = "Email address", required = true) String email,
            @McpToolParam(description = "Role: admin | editor | viewer", required = true) String role) {
        log.info("createUser – name={}, email={}, role={}", name, email, role);
        return api.createUser(name, email, role);
    }

    // ------------------------------------------------------------------
    // Products
    // ------------------------------------------------------------------

    @McpTool(
        name = "listProducts",
        description = "List all products in the mock API. Returns id, name, category, price, stock and available."
    )
    public List<Map<String, Object>> listProducts() {
        log.info("listProducts called");
        return api.getAllProducts();
    }

    @McpTool(
        name = "getProduct",
        description = "Retrieve a single product by its numeric ID from the mock API."
    )
    public Map<String, Object> getProduct(
            @McpToolParam(description = "Numeric product ID (e.g. 1, 2, 3)", required = true) int productId) {
        log.info("getProduct – id={}", productId);
        return api.getProductById(productId)
                  .orElseThrow(() -> new IllegalArgumentException("Product not found: id=" + productId));
    }
}
