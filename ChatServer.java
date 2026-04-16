import javax.crypto.SecretKey;
import java.io.*;
import java.net.*;
import java.security.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * ChatServer
 * ──────────
 * Listens on port 5000.  For every client that connects:
 *   1. Sends its RSA-2048 public key (Base64).
 *   2. Receives the AES-256 session key encrypted with RSA → decrypts it.
 *   3. Bi-directional, AES-encrypted chat begins.
 *
 * Usage:  java ChatServer
 */
public class ChatServer {

    private static final int    PORT      = 5000;
    private static final String DIVIDER   = "─".repeat(60);
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss");

    public static void main(String[] args) throws Exception {

        // ── Banner ──────────────────────────────────────────────────────────
        printBanner();

        // ── RSA key-pair (generated once per server run) ─────────────────────
        System.out.println("  [CRYPTO] Generating RSA-2048 key-pair …");
        KeyPair rsaKeyPair = CryptoUtils.generateRSAKeyPair();
        System.out.println("  [CRYPTO] RSA key-pair ready.");
        System.out.println(DIVIDER);

        // ── Socket server ────────────────────────────────────────────────────
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.printf("  [SERVER] Listening on port %d — waiting for client …%n", PORT);
            System.out.println(DIVIDER);

            // Accept one client (extend to thread-pool for multi-client)
            try (Socket clientSocket = serverSocket.accept()) {

                String clientAddr = clientSocket.getInetAddress().getHostAddress();
                System.out.printf("  [SERVER] Client connected from %s%n", clientAddr);

                BufferedReader  in  = new BufferedReader(
                        new InputStreamReader(clientSocket.getInputStream()));
                PrintWriter     out = new PrintWriter(
                        new OutputStreamWriter(clientSocket.getOutputStream()), true);

                // ── Step 1: Send RSA public key ───────────────────────────
                String pubKeyB64 = CryptoUtils.encodePublicKey(rsaKeyPair.getPublic());
                out.println(pubKeyB64);
                System.out.println("  [CRYPTO] RSA public key sent to client.");

                // ── Step 2: Receive encrypted AES key ────────────────────
                String encryptedBundle = in.readLine();
                byte[] bundleBytes     = CryptoUtils.rsaDecrypt(
                        encryptedBundle, rsaKeyPair.getPrivate());
                // Bundle format:  <base64-aes-key>:<base64-iv>
                String bundleStr = new String(bundleBytes, "UTF-8");
                String[] parts   = bundleStr.split(":", 2);
                SecretKey aesKey = CryptoUtils.decodeAESKey(parts[0]);
                System.out.println("  [CRYPTO] AES-256 session key received and decrypted via RSA.");
                System.out.println("  [CRYPTO] Secure channel established ✓");
                System.out.println(DIVIDER);
                System.out.println("  Type messages and press ENTER to send. Type 'EXIT' to quit.");
                System.out.println(DIVIDER);

                // ── Step 3: Bi-directional encrypted chat ─────────────────
                // Receiver thread: reads from client, decrypts, prints
                Thread receiver = new Thread(() -> {
                    try {
                        String line;
                        while ((line = in.readLine()) != null) {
                            if (line.equalsIgnoreCase("EXIT")) {
                                System.out.println("\n  [SERVER] Client disconnected.");
                                System.exit(0);
                            }
                            String plain = CryptoUtils.aesDecrypt(line, aesKey);
                            String ts    = LocalTime.now().format(TIME_FMT);
                            System.out.printf("%n  [%s] CLIENT » %s%n  > ", ts, plain);
                            System.out.flush();
                        }
                    } catch (Exception e) {
                        System.out.println("\n  [SERVER] Connection closed.");
                    }
                });
                receiver.setDaemon(true);
                receiver.start();

                // Main thread: reads from stdin, encrypts, sends
                BufferedReader console = new BufferedReader(
                        new InputStreamReader(System.in));
                String input;
                System.out.print("  > ");
                while ((input = console.readLine()) != null) {
                    if (input.equalsIgnoreCase("EXIT")) {
                        out.println("EXIT");
                        break;
                    }
                    if (input.isBlank()) { System.out.print("  > "); continue; }
                    byte[] iv       = CryptoUtils.generateIV();
                    String cipher   = CryptoUtils.aesEncrypt(input, aesKey, iv);
                    out.println(cipher);
                    String ts = LocalTime.now().format(TIME_FMT);
                    System.out.printf("  [%s] SERVER (sent encrypted) ✓%n  > ", ts);
                }
            }
        }
        System.out.println("  [SERVER] Shut down.");
    }

    private static void printBanner() {
        System.out.println(DIVIDER);
        System.out.println("   ███████╗███████╗ ██████╗██╗  ██╗ █████╗ ████████╗");
        System.out.println("   ██╔════╝██╔════╝██╔════╝██║  ██║██╔══██╗╚══██╔══╝");
        System.out.println("   ███████╗█████╗  ██║     ███████║███████║   ██║   ");
        System.out.println("   ╚════██║██╔══╝  ██║     ██╔══██║██╔══██║   ██║   ");
        System.out.println("   ███████║███████╗╚██████╗██║  ██║██║  ██║   ██║   ");
        System.out.println("   ╚══════╝╚══════╝ ╚═════╝╚═╝  ╚═╝╚═╝  ╚═╝   ╚═╝  ");
        System.out.println("              C H A T   S E R V E R");
        System.out.println("         AES-256 / CBC  +  RSA-2048  Key Exchange");
        System.out.println(DIVIDER);
    }
}
