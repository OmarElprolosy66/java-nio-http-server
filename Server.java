import java.io.IOException;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.nio.ByteBuffer;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Server {
    private static final int PORT                = 6000;
    private static final Path ROOT               = Paths.get("www");
    private static final ExecutorService wrokers = Executors.newFixedThreadPool(4);

    private static final Map<String, String> MIME_TYPES = Map.of(
        "html", "text/html",
        "css", "text/css",
        "js", "application/javascript",
        "json", "application/json",
        "png", "image/png",
        "jpg", "image/jpeg",
        "jpeg", "image/jpeg",
        "gif", "image/gif",
        "svg", "image/svg+xml"
    );

    private static ServerSocketChannel ss;
    private static Selector selector;

    public static void main(String[] args) throws IOException {
        selector = Selector.open();
        ss = ServerSocketChannel.open();
        ss.bind(new java.net.InetSocketAddress(PORT));
        System.out.println("[INFO]: Server started and waiting for connections...");
        ss.configureBlocking(false);
        ss.register(selector, SelectionKey.OP_ACCEPT);

        while (true) {
            try {   
                selector.select();
                for (final var it = selector.selectedKeys().iterator(); it.hasNext();) {
                    final var key = it.next();
                    it.remove();

                    if (key.isAcceptable()) {
                        final var client = ss.accept();
                        client.configureBlocking(false);
                        client.register(
                            selector,
                            SelectionKey.OP_READ,
                            ByteBuffer.allocate(4096)
                        );

                        System.out.println("[INFO]: Client " + client.getRemoteAddress() + " is connected");
                    }

                    if (key.isReadable()) {
                        var client = (SocketChannel) key.channel();
                        var attachment = key.attachment();

                        // CASE 1: awaiting ACK
                        if ("awaitAck".equals(attachment)) {
                            ByteBuffer ackBuff = ByteBuffer.allocate(1024);
                            int n = client.read(ackBuff);

                            if (n > 0) {
                                ackBuff.flip();
                                String ack = StandardCharsets.UTF_8.decode(ackBuff).toString();
                                System.out.println("[ACK FROM CLIENT]: " + ack);
                            } else if (n == -1) {
                                System.out.println("[WARN]: client closed before sending ACK");
                            }

                            client.close();
                            continue;
                        }

                        // CASE 2: normal HTTP GET
                        ByteBuffer buff = (ByteBuffer) attachment;
                        int n = client.read(buff);

                        if (n < 0) {
                            client.close();
                            continue;
                        }

                        buff.flip();
                        final var req = StandardCharsets.UTF_8.decode(buff).toString();
                        buff.clear();

                        if (req.startsWith("GET")) {
                            final var path     = req.split(" ")[1];
                            final var fullPath = path.equals("/") ? "/index.html" : path;

                            System.out.println("[INFO]: Client " + client.getRemoteAddress() + " made request with path: " + path);

                            CompletableFuture
                                .supplyAsync(() -> loadFile(fullPath), wrokers)
                                .thenAccept(res -> writeResponse(client, res));
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private static HttpResponse loadFile(final String urlPath) {
        try {
            final var file = ROOT.resolve("." + urlPath).normalize();

            if (!file.startsWith(ROOT)) {
                return HttpResponse.error403();
            }

            if (!Files.exists(file)) {
                return HttpResponse.error404();
            }

            var data = Files.readAllBytes(file);
            var mime = guessMimeType(file.toString());

            return HttpResponse.ok(data, mime);
        } catch (Exception e) {
            return HttpResponse.error500();
        }
    }

    private static String guessMimeType(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex > 0) {
            String ext = fileName.substring(dotIndex + 1).toLowerCase();
            return MIME_TYPES.getOrDefault(ext, "application/octet-stream");
        }

        return "application/octet-stream";
    }

    private static void writeResponse(SocketChannel client, HttpResponse res) {
        try {
            var headerBuff = ByteBuffer.wrap(res.header.getBytes());
            while (headerBuff.hasRemaining())
                client.write(headerBuff);

            var bodyBuff = ByteBuffer.wrap(res.body);
            while (bodyBuff.hasRemaining())
                client.write(bodyBuff);

            System.out.println(
                "[INFO]: Sent Res to Client " +
                client.getRemoteAddress()
            );

            var key = client.keyFor(selector);
            key.interestOps(SelectionKey.OP_READ);
            key.attach("awaitAck");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static class HttpResponse {
        public String header;
        public byte[] body;

        public HttpResponse(String header, byte[] body) {
            this.body   = body;
            this.header = header;
        }

        public static HttpResponse ok(byte[] body, String type) {
            final var header = 
                "HTTP/1.1 200 OK\r\n"   +
                "Content-Type: "        + type        + "\r\n" +
                "Content-Length: "      + body.length + "\r\n\r\n";

            return new HttpResponse(header, body);
        }

        public static HttpResponse error404() {
            final var msg    ="<h1>404 Not Found</h1>";
            final var header =
                "HTTP/1.1 404 Not Found\r\n"      +
                "Content-Type: text/html\r\n"     +
                "Content-Length: " + msg.length() + "\r\n\r\n";

            return new HttpResponse(header, msg.getBytes());
        }

        public static HttpResponse error403() {
            final var msg    ="<h1>403 Forbidden</h1>";
            final var header =
                "HTTP/1.1 403 Forbidden\r\n"      +
                "Content-Type: text/html\r\n"     +
                "Content-Length: " + msg.length() + "\r\n\r\n";

            return new HttpResponse(header, msg.getBytes());
        }

        public static HttpResponse error500() {
            final var msg    ="<h1>500 Internal Server Error</h1>";
            final var header =
                "HTTP/1.1 500 Internal Server Error\r\n"      +
                "Content-Type: text/html\r\n"     +
                "Content-Length: " + msg.length() + "\r\n\r\n";

            return new HttpResponse(header, msg.getBytes());
        }
    }
}
