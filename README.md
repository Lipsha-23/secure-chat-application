# 🔐 SecureChat — AES-256 + RSA-2048 Encrypted Chat

A Java client-server chat application where every message is encrypted
end-to-end.  No plain text ever travels over the socket.

---

## Architecture & Crypto Flow

```
CLIENT                                           SERVER
  │                                                │
  │   ← ─ ─ ─ ─  RSA-2048 Public Key  ─ ─ ─ ─ ─  │  (1)
  │                                                │
  │  Generate AES-256 key + IV                     │
  │  Encrypt bundle with Server's RSA public key   │
  │   ─ ─ ─ ─  RSA-Encrypted AES Bundle  ─ ─ ─ ► │  (2)
  │                                                │
  │             (Server RSA-decrypts → AES key)    │
  │                                                │
  │  ◄═══════ AES-256/CBC Encrypted Chat ═════════►│  (3)
  │           (fresh random IV per message)        │
```

### Why this combo?

| Algorithm | Role | Key Size | Why |
|-----------|------|----------|-----|
| **RSA-2048** | Key transport | 2048-bit | Asymmetric — no shared secret needed to start |
| **AES-256/CBC** | Message encryption | 256-bit | Fast symmetric cipher for bulk data |
| **OAEP/SHA-256** | RSA padding | — | Prevents padding-oracle attacks |
| **Random IV** | Per-message | 128-bit | Prevents identical ciphertexts for identical messages |

---

## Project Structure

```
SecureChat/
├── src/
│   ├── CryptoUtils.java   ← all crypto: RSA keygen, AES encrypt/decrypt, helpers
│   ├── ChatServer.java    ← server: accepts connection, key exchange, chat loop
│   └── ChatClient.java    ← client: connects, key exchange, chat loop
├── build.sh               ← compile + run helper
└── README.md
```

---

## Requirements

- Java 11 or newer  (`java -version` to check)
- No external libraries — uses only `java.security`, `javax.crypto`, `java.net`

---

## Build & Run

### 1. Compile
```bash
chmod +x build.sh
./build.sh
```

### 2. Start the Server (Terminal 1)
```bash
./build.sh server
```
Output:
```
────────────────────────────────────────────────────────────
  [CRYPTO] Generating RSA-2048 key-pair …
  [CRYPTO] RSA key-pair ready.
  [SERVER] Listening on port 5000 — waiting for client …
```

### 3. Start the Client (Terminal 2)
```bash
./build.sh client
# or connect to a remote host:
./build.sh client 192.168.1.42
```
Output:
```
  [CLIENT] Connecting to localhost:5000 …
  [CLIENT] Connected to server.
  [CRYPTO] Received server RSA-2048 public key.
  [CRYPTO] AES-256 session key generated.
  [CRYPTO] Session key encrypted with server's RSA key and sent.
  [CRYPTO] Secure channel established ✓
  Type messages and press ENTER to send. Type 'EXIT' to quit.
  >
```

### 4. Chat!
Both sides can now type messages. Each one is encrypted with AES-256 before
it leaves the process and decrypted only on arrival.

Type `EXIT` to close the connection gracefully.

---

## Manual Compile & Run (no build.sh)

```bash
mkdir -p bin
javac -d bin src/CryptoUtils.java src/ChatServer.java src/ChatClient.java

# Terminal 1
java -cp bin ChatServer

# Terminal 2
java -cp bin ChatClient
# or
java -cp bin ChatClient 192.168.1.42
```

---

## Wire Format

### Key exchange (plaintext, one-time)
```
SERVER → CLIENT :  <Base64-encoded RSA public key>\n
CLIENT → SERVER :  <Base64(RSA-OAEP encrypt( Base64(AES-key):Base64(IV) ))>\n
```

### Chat messages (encrypted)
```
SENDER → RECEIVER :  <Base64(IV)>:<Base64(AES-CBC ciphertext)>\n
```

The IV is regenerated randomly for every single message, so even if you send
the same text twice the ciphertexts look completely different.

---

## Security Notes

- **Forward secrecy**: Not provided (statically held AES key per session).
  Add Diffie-Hellman for full PFS.
- **Authentication**: The current design does not authenticate the server —
  add X.509 certificates or a fingerprint-pinning step to prevent MITM.
- **Multi-client**: The server handles one client per run.  Wrap the accept
  loop in a thread pool (`ExecutorService`) for concurrent users.
- **TLS alternative**: For production, consider wrapping the socket in
  `SSLSocket` (Java's built-in TLS) which handles all of the above.
