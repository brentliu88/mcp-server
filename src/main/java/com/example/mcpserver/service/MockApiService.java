package com.example.mcpserver.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory data store that backs the mock API tools.
 *
 * <p>Pre-seeded with 5 users and 7 products.
 * Supports:
 * <ul>
 *   <li>Users  – list all, get by id, create</li>
 *   <li>Products – list all, get by id</li>
 * </ul>
 */
@Service
public class MockApiService {

    private static final Logger log = LoggerFactory.getLogger(MockApiService.class);

    private final Map<Integer, Map<String, Object>> users    = new ConcurrentHashMap<>();
    private final Map<Integer, Map<String, Object>> products = new ConcurrentHashMap<>();
    private final AtomicInteger userIdSeq = new AtomicInteger(10);

    public MockApiService() {
        seedUsers();
        seedProducts();
        log.info("MockApiService ready – {} users, {} products", users.size(), products.size());
    }

    // ------------------------------------------------------------------
    // Users
    // ------------------------------------------------------------------

    public List<Map<String, Object>> getAllUsers() {
        return new ArrayList<>(users.values());
    }

    public Optional<Map<String, Object>> getUserById(int id) {
        return Optional.ofNullable(users.get(id));
    }

    public Map<String, Object> createUser(String name, String email, String role) {
        int id = userIdSeq.incrementAndGet();
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("id",        id);
        user.put("name",      name);
        user.put("email",     email);
        user.put("role",      role);
        user.put("createdAt", Instant.now().toString());
        user.put("status",    "active");
        users.put(id, user);
        log.info("Created user id={} name='{}'", id, name);
        return user;
    }

    // ------------------------------------------------------------------
    // Products
    // ------------------------------------------------------------------

    public List<Map<String, Object>> getAllProducts() {
        return new ArrayList<>(products.values());
    }

    public Optional<Map<String, Object>> getProductById(int id) {
        return Optional.ofNullable(products.get(id));
    }

    // ------------------------------------------------------------------
    // Seed data
    // ------------------------------------------------------------------

    private void seedUsers() {
        addUser(1, "Alice Johnson", "alice@example.com", "admin",  "2024-01-15T08:00:00Z");
        addUser(2, "Bob Smith",     "bob@example.com",   "editor", "2024-02-20T09:30:00Z");
        addUser(3, "Carol White",   "carol@example.com", "viewer", "2024-03-10T14:00:00Z");
        addUser(4, "David Brown",   "david@example.com", "editor", "2024-04-05T11:45:00Z");
        addUser(5, "Eve Davis",     "eve@example.com",   "viewer", "2024-05-01T16:20:00Z");
    }

    private void addUser(int id, String name, String email, String role, String createdAt) {
        Map<String, Object> u = new LinkedHashMap<>();
        u.put("id",        id);
        u.put("name",      name);
        u.put("email",     email);
        u.put("role",      role);
        u.put("createdAt", createdAt);
        u.put("status",    "active");
        users.put(id, u);
    }

    private void seedProducts() {
        addProduct(1, "Laptop Pro 15",              "Electronics", 1299.99, 42);
        addProduct(2, "Wireless Mouse",             "Electronics",   29.99, 150);
        addProduct(3, "Standing Desk",              "Furniture",    499.00,  18);
        addProduct(4, "Coffee Maker",               "Appliances",    89.99,  75);
        addProduct(5, "Noise-Cancelling Headphones","Electronics",  249.99,  30);
        addProduct(6, "Ergonomic Chair",            "Furniture",    349.00,  12);
        addProduct(7, "USB-C Hub 7-in-1",           "Electronics",   45.99, 200);
    }

    private void addProduct(int id, String name, String category, double price, int stock) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("id",        id);
        p.put("name",      name);
        p.put("category",  category);
        p.put("price",     price);
        p.put("stock",     stock);
        p.put("available", stock > 0);
        products.put(id, p);
    }
}
