#!/bin/sh
# Dapatkan direktori script ini berada
DIR="$(cd "$(dirname "$0")" && pwd)"

# pindah ke direktori tersebut
cd "$DIR"

# jalankan python main.py
python3 main.py