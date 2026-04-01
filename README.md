# Spring AI 2.0 MCP Server

A **Model Context Protocol (MCP) server** built with:

| Layer | Version |
|---|---|
| **Spring AI** | 2.0.0-M4 |
| **Spring Boot** | 4.0.0 |
| **Spring Framework** | 7.0 |
| **Java** | 17 (minimum runtime) |

## Features

- ✅ **Streamable HTTP transport** – JSON-RPC 2.0 POST + optional SSE GET on `/mcp`
- ✅ **`@McpTool` / `@McpToolParam`** – Spring AI 2.0 native annotation style
- ✅ **Mock Bearer Token auth** – configurable token list in `application.properties`
- ✅ **HTTP + HTTPS** – plain HTTP on `8080` and TLS on `8443`
- ✅ **Mock API back-end** – in-memory users & products exposed as MCP tools
- ✅ **Maven build** – `spring-boot:run`, fat-JAR, test suite

---

## Requirements

| Tool | Version |
|---|---|
| Java JDK | **17+** (21 recommended) |
| Maven | 3.9+ |
| `keytool` | bundled with JDK |

---

## Quick Start

```bash
# 1. Enter the project
cd mcp-server

# 2. Run with the local launcher
bash run.sh

# 3. Health checks
curl -s http://localhost:8080/actuator/health
curl -sk https://localhost:8443/actuator/health
```

Server starts on **`http://localhost:8080`** and **`https://localhost:8443`**.

`run.sh` compiles the project and starts it from the jars already cached in the local Maven repository. This avoids broken mirror configuration and blocked writes to `~/.m2` during startup.

## Verify The Executable Jar

Build the executable jar:

```bash
mvn clean package
```

Start the jar:

```bash
java -jar target/mcp-server-1.0.0-SNAPSHOT.jar
```

Verify the server is up on both connectors:

```bash
curl -s http://localhost:8080/actuator/health
curl -sk https://localhost:8443/actuator/health
```

Initialize an MCP Streamable HTTP session over plain HTTP and capture the session id:

```bash
curl -sD - -o /tmp/mcp_init_http.json \
  -X POST http://localhost:8080/mcp \
  -H "Authorization: Bearer mock-token-12345" \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -d '{
    "jsonrpc":"2.0",
    "id":1,
    "method":"initialize",
    "params":{
      "protocolVersion":"2025-03-26",
      "capabilities":{},
      "clientInfo":{"name":"curl","version":"1.0"}
    }
  }'
```

Initialize an MCP Streamable HTTP session over HTTPS:

```bash
curl -skD - -o /tmp/mcp_init.json \
  -X POST https://localhost:8443/mcp \
  -H "Authorization: Bearer mock-token-12345" \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -d '{
    "jsonrpc":"2.0",
    "id":1,
    "method":"initialize",
    "params":{
      "protocolVersion":"2025-03-26",
      "capabilities":{},
      "clientInfo":{"name":"curl","version":"1.0"}
    }
  }'
```

Use the `Mcp-Session-Id` response header from either initialize call in a follow-up MCP request:

```bash
curl -sk \
  -X POST https://localhost:8443/mcp \
  -H "Authorization: Bearer mock-token-12345" \
  -H "Content-Type: application/json" \
  -H "Accept: application/json, text/event-stream" \
  -H "Mcp-Session-Id: <session-id-from-initialize>" \
  -d '{
    "jsonrpc":"2.0",
    "id":2,
    "method":"tools/list",
    "params":{}
  }'
```

The `tools/list` response is expected to come back as an SSE-framed Streamable HTTP message and include the registered MCP tools.

---

## Docker

Build the executable jar first:

```bash
mvn clean package
```

Build the image:

```bash
docker build -t mcp-server:local .
```

Run the container with both ports published:

```bash
docker run --rm -p 8080:8080 -p 8443:8443 mcp-server:local
```

The container includes the executable jar, and that jar already bundles `keystore.p12`, so local HTTPS works without mounting extra files.

Verify from the host:

```bash
curl -s http://localhost:8080/actuator/health
curl -sk https://localhost:8443/actuator/health
```

---

## MCP Endpoints

| Method | Path | Description |
|---|---|---|
| `POST` | `/mcp` | JSON-RPC 2.0 messages (initialize, tools/list, tools/call …) |
| `GET` | `/mcp` | SSE stream (Streamable HTTP) |
| `GET` | `/mcp/info` | Custom server metadata (requires auth) |
| `GET` | `/actuator/health` | Health check – **no auth required** |

---

## Authentication

Every endpoint except `/actuator/health` requires:

```http
Authorization: Bearer mock-token-12345
```

### Pre-configured test tokens

| Token | Notes |
|---|---|
| `mock-token-12345` | Primary test token |
| `test-token-abcde` | Secondary test token |
| `dev-token-98765` | Dev token |

Configure in `src/main/resources/application.properties`:

```properties
mcp.security.tokens=mock-token-12345,test-token-abcde,dev-token-98765
```

---

## Available MCP Tools

### Utility tools

| Tool | Description |
|---|---|
| `echo` | Echo a message back (connectivity test) |
| `calculate` | Arithmetic: `a operator b` (`+` `-` `*` `/`) |
| `currentTime` | Current UTC server time |
| `serverInfo` | Server version, transport and capabilities metadata |

### Mock API – Users

| Tool | Description |
|---|---|
| `listUsers` | List all users |
| `getUser` | Get user by numeric ID |
| `createUser` | Create a user (name, email, role) |

### Mock API – Products

| Tool | Description |
|---|---|
| `listProducts` | List all products |
| `getProduct` | Get product by numeric ID |

---

## curl Examples

```bash
# MCP initialize handshake over HTTPS
curl -sk -X POST https://localhost:8443/mcp \
  -H "Authorization: Bearer mock-token-12345" \
  -H "Content-Type: application/json" \
  -d '{
    "jsonrpc":"2.0","id":1,"method":"initialize",
    "params":{
      "protocolVersion":"2025-03-26",
      "capabilities":{},
      "clientInfo":{"name":"curl","version":"1.0"}
    }
  }'

# MCP initialize handshake over plain HTTP
curl -s -X POST http://localhost:8080/mcp \
  -H "Authorization: Bearer mock-token-12345" \
  -H "Content-Type: application/json" \
  -d '{
    "jsonrpc":"2.0","id":1,"method":"initialize",
    "params":{
      "protocolVersion":"2025-03-26",
      "capabilities":{},
      "clientInfo":{"name":"curl","version":"1.0"}
    }
  }'

# List tools over HTTPS
curl -sk -X POST https://localhost:8443/mcp \
  -H "Authorization: Bearer mock-token-12345" \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'

# List tools over plain HTTP
curl -s -X POST http://localhost:8080/mcp \
  -H "Authorization: Bearer mock-token-12345" \
  -H "Content-Type: application/json" \
  -d '{"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}'

# Call echo tool
curl -sk -X POST https://localhost:8443/mcp \
  -H "Authorization: Bearer mock-token-12345" \
  -H "Content-Type: application/json" \
  -d '{
    "jsonrpc":"2.0","id":3,"method":"tools/call",
    "params":{"name":"echo","arguments":{"message":"Hello Spring AI 2.0!"}}
  }'

# Call calculate
curl -sk -X POST https://localhost:8443/mcp \
  -H "Authorization: Bearer mock-token-12345" \
  -H "Content-Type: application/json" \
  -d '{
    "jsonrpc":"2.0","id":4,"method":"tools/call",
    "params":{"name":"calculate","arguments":{"a":42,"operator":"*","b":7}}
  }'

# Open SSE stream
curl -skN \
  -H "Authorization: Bearer mock-token-12345" \
  -H "Accept: text/event-stream" \
  https://localhost:8443/mcp

# Server info
curl -sk \
  -H "Authorization: Bearer mock-token-12345" \
  https://localhost:8443/mcp/info | python3 -m json.tool

# Expect 401
curl -sk https://localhost:8443/mcp/info
```

---

## Running Tests

`mvn test` still depends on a working Maven repository configuration.

---

## Spring AI 2.0 Key Changes

| Area | Change |
|---|---|
| Tool annotations | `@McpTool` / `@McpToolParam` replace `@Tool` / `@ToolParam` |
| Package | `org.springframework.ai.mcp.annotation` (moved from community incubator in M3) |
| Transport config | `spring.ai.mcp.server.protocol=STREAMABLE` |
| Jackson | Jackson 3 (`tools.jackson`) replaces Jackson 2 |
| Spring Boot | 4.0 (Spring Framework 7, Jakarta EE 11) |
| Java baseline | 17 (runtime), 21 (to build from source) |

---

## Project Structure

```
mcp-server/
├── pom.xml
├── run.sh
├── README.md
├── scripts/
│   └── gen-keystore.sh
└── src/
    ├── main/
    │   ├── java/com/example/mcpserver/
    │   │   ├── McpServerApplication.java
    │   │   ├── controller/
    │   │   │   └── McpInfoController.java
    │   │   ├── security/
    │   │   │   └── SecurityConfig.java          ← Bearer token filter
    │   │   ├── service/
    │   │   │   └── MockApiService.java          ← In-memory data store
    │   │   └── tool/
    │   │       ├── UtilityTools.java            ← @McpTool: echo, calculate …
    │   │       └── MockApiTools.java            ← @McpTool: users, products
    │   └── resources/
    │       ├── application.properties
    │       └── keystore.p12                     ← Self-signed TLS cert
    └── test/
        └── java/com/example/mcpserver/
            └── McpServerApplicationTest.java
```

---

## Notes

- The TLS certificate is **self-signed** (dev only). Use `-k` / `--insecure` in curl, or import the cert into your client's trust store.
- For production: replace `keystore.p12` with a CA-signed cert; replace the token list with a JWT/OAuth2 validator.
- Spring AI 2.0.0-M4 is a **milestone** release. Check the [Spring AI blog](https://spring.io/blog) for GA announcements.
