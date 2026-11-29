
echo "[*] Menginstall dependensi untuk Termux Android..."
pkg update && pkg upgrade
termux-setup-storage
# Install ADB & Fastboot dari GitHub repo
curl -s https://raw.githubusercontent.com/nohajc/termux-adb/master/install.sh | bash

# Install package yang dibutuhkan
pkg update -y
pkg install -y python termux-api libusb clang wget unzip dialog android-tools

# Install pip modules
pip install --upgrade pip
pip install pyusb psutil requests pycryptodome pyyaml colorama

echo "[✓] Instalasi selesai di Android Termux."