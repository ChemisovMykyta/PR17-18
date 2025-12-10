import java.io.*;
import java.net.*;
import java.util.concurrent.*;

public class Main {
    private static final int PORT = 9999;
    public static void main(String[] args) {
        Thread serverThread = new Thread(Main::startServer);
        serverThread.setDaemon(true);
        serverThread.start();
        try { Thread.sleep(500); } catch (InterruptedException e) {}
        startClient();
    }
    private static void startServer() {
        ExecutorService pool = Executors.newCachedThreadPool();
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("[SERVER] Started on port " + PORT);
            while (true) {
                Socket clientSocket = serverSocket.accept();
                pool.execute(new ClientHandler(clientSocket));
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    private static void startClient() {
        System.out.println("[CLIENT] Connecting to server...");
        try (Socket socket = new Socket("localhost", PORT);
             BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
             PrintWriter out = new PrintWriter(socket.getOutputStream(), true)) {
            System.out.println("Server: " + in.readLine());
            sendAndLog(out, in, "MSG Hello World");
            sendAndLog(out, in, "AUTH admin 12345");
            sendAndLog(out, in, "AUTH admin admin");
            sendAndLog(out, in, "MSG Secret Data");
            sendAndLog(out, in, "QUIT");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
    private static void sendAndLog(PrintWriter out, BufferedReader in, String cmd) throws IOException {
        System.out.println("[CLIENT] Sending: " + cmd);
        out.println(cmd);
        String response = in.readLine();
        System.out.println("[CLIENT] Response: " + response);
    }
    static class ClientHandler implements Runnable {
        private final Socket socket;
        private boolean isAuthenticated = false;

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }
        @Override
        public void run() {
            try (BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                 PrintWriter out = new PrintWriter(socket.getOutputStream(), true)) {
                out.println("200 READY");
                String line;
                while ((line = in.readLine()) != null) {
                    String[] parts = line.split(" ", 3);
                    String command = parts[0];
                    if ("QUIT".equalsIgnoreCase(command)) {
                        out.println("200 BYE");
                        break;
                    }
                    if ("AUTH".equalsIgnoreCase(command)) {
                        if (parts.length == 3 && "admin".equals(parts[1]) && "admin".equals(parts[2])) {
                            isAuthenticated = true;
                            out.println("200 AUTH OK");
                        } else {
                            out.println("401 WRONG CREDENTIALS");
                        }
                        continue;
                    }
                    if ("MSG".equalsIgnoreCase(command)) {
                        if (!isAuthenticated) {
                            out.println("403 FORBIDDEN (Please AUTH first)");
                        } else {
                            out.println("200 ECHO: " + (parts.length > 1 ? line.substring(4) : ""));
                        }
                        continue;
                    }
                    out.println("400 UNKNOWN COMMAND");
                }
            } catch (IOException e) {
                System.out.println("[SERVER] Client disconnected");
            }
        }
    }
}