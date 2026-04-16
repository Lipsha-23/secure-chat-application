import javax.crypto.SecretKey;
import java.io.*;
import java.net.*;
import java.security.PublicKey;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * ChatClient
 * ──────────
 * Connects to ChatServer on localhost:5000.
 *   1. Receives the server's RSA-2048 public key.
 *   2. Generates AES-256 session key + IV, encrypts the bundle with RSA, sends it.
 *   3. Bi-directional, AES-encrypted chat begins.
 *
 * Usage:  java ChatClient [host]
 *   Default host: localhost
 */
public class ChatClient {

    private static final int    PORT     = 5000;
    private static final String DIVIDER  = "─".repeat(60);
    private static final DateTimeFormatter TIME_FMT =
            DateTimeFormatter.ofPattern("HH:mm:ss");

    public static void main(String[] args) throws Exception {

        String host = (args.length > 0) ? args[0] : "localhost";

        // ── Banner ──────────────────────────────────────────────────────────
        printBanner();
        System.out.printf("  [CLIENT] Connecting to %s:%d …%n", host, PORT);

        try (Socket socket = new Socket(host, PORT)) {

            System.out.println("  [CLIENT] Connected to server.");

            BufferedReader in  = new BufferedReader(
                    new InputStreamReader(socket.getInputStream()));
            PrintWriter    out = new PrintWriter(
                    new OutputStreamWriter(socket.getOutputStream()), true);

            // ── Step 1: Receive server's RSA public key ───────────────────
            String pubKeyB64  = in.readLine();
            PublicKey serverPub = CryptoUtils.decodePublicKey(pubKeyB64);
            System.out.println("  [CRYPTO] Received server RSA-2048 public key.");

            // ── Step 2: Generate AES session key and send RSA-encrypted ──
            SecretKey aesKey = CryptoUtils.generateAESKey();
            byte[]    iv     = CryptoUtils.generateIV();        // kept for initial derivation only
            //  Bundle: base64(aesKey):base64(iv)  — IV embedded per message later
            String bundle    = CryptoUtils.encodeAESKey(aesKey)
                             + ":" + java.util.Base64.getEncoder().encodeToString(iv);
            String encBundle = CryptoUtils.rsaEncrypt(bundle.getBytes("UTF-8"), serverPub);
            out.println(encBundle);
            System.out.println("  [CRYPTO] AES-256 session key generated.");
            System.out.println("  [CRYPTO] Session key encrypted with server's RSA key and sent.");
            System.out.println("  [CRYPTO] Secure channel established ✓");
            System.out.println(DIVIDER);
            System.out.println("  Type messages and press ENTER to send. Type 'EXIT' to quit.");
            System.out.println(DIVIDER);

            // ── Step 3: Bi-directional encrypted chat ─────────────────────
            // Receiver thread: reads from server, decrypts, prints
            Thread receiver = new Thread(() -> {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        if (line.equalsIgnoreCase("EXIT")) {
                            System.out.println("\n  [CLIENT] Server closed the connection.");
                            System.exit(0);
                        }
                        String plain = CryptoUtils.aesDecrypt(line, aesKey);
                        String ts    = LocalTime.now().format(TIME_FMT);
                        System.out.printf("%n  [%s] SERVER » %s%n  > ", ts, plain);
                        System.out.flush();
                    }
                } catch (Exception e) {
                    System.out.println("\n  [CLIENT] Connection lost.");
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
                byte[] msgIV  = CryptoUtils.generateIV();           // fresh IV per message
                String cipher = CryptoUtils.aesEncrypt(input, aesKey, msgIV);
                out.println(cipher);
                String ts = LocalTime.now().format(TIME_FMT);
                System.out.printf("  [%s] CLIENT (sent encrypted) ✓%n  > ", ts);
            }
        }
        System.out.println("  [CLIENT] Disconnected.");
    }

    private static void printBanner() {
        System.out.println(DIVIDER);
        System.out.println("    ██████╗██╗  ██╗ █████╗ ████████╗");
        System.out.println("   ██╔════╝██║  ██║██╔══██╗╚══██╔══╝");
        System.out.println("   ██║     ███████║███████║   ██║   ");
        System.out.println("   ██║     ██╔══██║██╔══██║   ██║   ");
        System.out.println("   ╚██████╗██║  ██║██║  ██║   ██║   ");
        System.out.println("    ╚═════╝╚═╝  ╚═╝╚═╝  ╚═╝   ╚═╝  ");
        System.out.println("              C H A T   C L I E N T");
        System.out.println("         AES-256 / CBC  +  RSA-2048  Key Exchange");
        System.out.println(DIVIDER);
    }
}
