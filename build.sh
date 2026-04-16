#!/usr/bin/env bash
# ──────────────────────────────────────────────────────────────
#  build.sh  —  Compile and run SecureChat
#  Usage:
#    ./build.sh          → compile only
#    ./build.sh server   → compile + start server
#    ./build.sh client   → compile + start client [host=localhost]
#    ./build.sh client 192.168.1.10   → connect to specific host
# ──────────────────────────────────────────────────────────────
set -e

SRC=src
BIN=bin

echo "──────────────────────────────────────────────────────────────"
echo "  SecureChat Build Script"
echo "──────────────────────────────────────────────────────────────"

# Compile
mkdir -p "$BIN"
echo "  [BUILD] Compiling sources …"
javac -d "$BIN" "$SRC"/CryptoUtils.java "$SRC"/ChatServer.java "$SRC"/ChatClient.java
echo "  [BUILD] Compilation successful ✓"
echo "──────────────────────────────────────────────────────────────"

MODE="${1:-}"
HOST="${2:-localhost}"

case "$MODE" in
  server)
    echo "  [RUN] Starting ChatServer on port 5000 …"
    echo "──────────────────────────────────────────────────────────────"
    java -cp "$BIN" ChatServer
    ;;
  client)
    echo "  [RUN] Starting ChatClient → connecting to $HOST:5000 …"
    echo "──────────────────────────────────────────────────────────────"
    java -cp "$BIN" ChatClient "$HOST"
    ;;
  *)
    echo "  Sources compiled to ./$BIN/"
    echo ""
    echo "  To run:"
    echo "    Terminal 1 →  ./build.sh server"
    echo "    Terminal 2 →  ./build.sh client"
    echo "──────────────────────────────────────────────────────────────"
    ;;
esac
