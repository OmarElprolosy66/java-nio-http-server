import java.io.BufferedReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class Client {
    private static final int PORT = 6000;
    public static void main(String[] args) {
        try {
            var address  = InetAddress.getLocalHost();
            var serverIP = address.getHostAddress();
            System.out.println("[INFO]: Server Ip address: " + serverIP);

            var socket = new Socket(serverIP, PORT);
            System.out.println("[INFO]: Connected to the server");

            var out = new PrintWriter(socket.getOutputStream(), true);
            var ins = socket.getInputStream();

            var fileName = "323230166.html";

            out.print("GET /" + fileName + " HTTP/1.1\r\n");
            out.print("Host: " + serverIP + "\r\n\r\n");
            out.flush();

            var reader = new BufferedReader(new InputStreamReader(ins));

            String line;
            int contentLength = 0;

            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                if (line.startsWith("Content-Length:")) {
                    contentLength = Integer.parseInt(line.split(":")[1].trim());
                }
            }

            var body = new char[contentLength];

            reader.read(body);

            var fw = new FileWriter("./received/received.html");
            fw.write(body);
            fw.close();

            System.out.println("[INFO]: Html file is received.");

            var ack = "I RECEIVED THE INFORMATION OF STUDENT's PROJECT GROUP";

            socket
                .getOutputStream()
                .write(ack.getBytes(StandardCharsets.UTF_8));

            socket
                .getOutputStream()
                .flush();

            System.out.println("[INFO]: Ack sent to server.");

            socket.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
        
    }
}
