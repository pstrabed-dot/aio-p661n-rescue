# Jalankan ulang sebagai Administrator jika belum
if (-not ([Security.Principal.WindowsPrincipal] [Security.Principal.WindowsIdentity]::GetCurrent()).IsInRole(
    [Security.Principal.WindowsBuiltInRole] "Administrator")) {
    Start-Process -FilePath "powershell" -ArgumentList "-NoProfile -ExecutionPolicy Bypass -File `"$PSCommandPath`"" -Verb RunAs
    exit
}

# Cek dan arahkan ke PowerShell 7 jika belum
if ($PSVersionTable.PSVersion.Major -lt 7) {
    Write-Host "[!] PowerShell 7 belum terpasang. Membuka Microsoft Store..."
    Start-Process "ms-windows-store://pdp/?productid=9MZ1SNWT0N5D"
    exit
}

# Atur policy dan TLS
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
Set-ExecutionPolicy Bypass -Scope Process -Force

# Install Chocolatey
Write-Host "[*] Menginstal Chocolatey..."
try {
    iex ((New-Object Net.WebClient).DownloadString('https://community.chocolatey.org/install.ps1'))
} catch {
    Write-Host "[!] Gagal mengunduh Chocolatey. Periksa koneksi internet."
    exit
}

# Coba install dependencies pip (kalau Python sudah terinstal)
try {
    Write-Host "[*] Menginstal modul Python..."
    python -m pip install pyusb psutil requests pycryptodome pyyaml colorama
} catch {
    Write-Host "[!] Gagal install modul Python sekarang. Akan dicoba ulang setelah reboot."
}

# Buat skrip pasca-reboot
$PostScript = "$env:USERPROFILE\post_setup.ps1"
@"
choco install -y adb wget unzip

# Coba ulang install pip dependencies
try {
    python -m pip install pyusb psutil requests pycryptodome pyyaml colorama
} catch {
    echo 'Gagal install modul Python setelah reboot.' >> `$env:USERPROFILE\Desktop\setup_error.log
}

# Tambahkan log sukses ke Desktop
Set-Content -Path "`$env:USERPROFILE\Desktop\setup_done.txt" -Value "Instalasi selesai."
Remove-Item "$PostScript" -Force
"@ | Set-Content $PostScript

# Tambahkan ke RunOnce
reg add "HKCU\Software\Microsoft\Windows\CurrentVersion\RunOnce" /v FinishSetup /t REG_SZ /d "pwsh -NoProfile -ExecutionPolicy Bypass -File `"$PostScript`"" /f

# Restart sistem
Write-Host "[*] Restarting sistem untuk menyelesaikan setup..."
Restart-Computer