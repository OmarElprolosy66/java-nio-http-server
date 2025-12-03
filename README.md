# Java Socket HTTP Server

A simple asynchronous HTTP server built with Java NIO that serves static files from the `www/` directory.

## Features

- Non-blocking I/O using Java NIO
- Asynchronous file loading with worker threads
- Supports basic GET requests
- MIME type detection for common file extensions
- Error handling for 403, 404, and 500 responses

## Prerequisites

- Java 11 or higher

## Usage

### Compiling the Project

```bash
javac Server.java Client.java
```

### Running the Server

```bash
java Server
```

The server starts on port 6000 and serves files from the `www/` directory.

### Running the Client

```bash
java Client
```

The client connects to the server, requests a file (hardcoded as `323230166.html`), and saves the response to `received/received.html`.

### Example

1. Place your HTML files in the `www/` directory (e.g., `index.html`).
2. Start the server: `java Server`
3. Run the client: `java Client`
4. Check the received file in `received/received.html`

## Project Structure

- `Server.java` - Main server implementation
- `Client.java` - Simple client for testing
- `www/` - Directory for static files
- `.gitignore` - Git ignore rules
