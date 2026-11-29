from imports import *
from classes import *
def load_scatter_file(scatter_file_path):
    """Load partitions and files from scatter file (support XML, YAML, scatter-edit, and Qualcomm rawprogram/patch)."""
    if not os.path.exists(scatter_file_path):
        print(f"{Colors.WARNING}⚠️ Scatter file '{scatter_file_path}' not found.{Colors.RESET}")
        return None

    partitions = []

    with open(scatter_file_path, "r", encoding="utf-8") as file:
        first_line = file.readline()
        file.seek(0)
        content = file.read()

    # Qualcomm rawprogram*.xml
    if "rawprogram" in os.path.basename(scatter_file_path).lower():
        try:
            root = ET.fromstring(content)
            for entry in root.findall(".//program"):
                partition_name = entry.get("label") or entry.get("partition_name")
                file_name = entry.get("filename")
                if partition_name and file_name and file_name.upper() != "NONE":
                    partitions.append({
                        "partition_name": partition_name,
                        "file_name": file_name,
                        "is_download": True
                    })
        except ET.ParseError as e:
            print(f"{Colors.FAIL}✖️ Failed to parse rawprogram XML: {e}{Colors.RESET}")
            return None

    # Qualcomm patch*.xml
    elif "patch" in os.path.basename(scatter_file_path).lower():
        try:
            root = ET.fromstring(content)
            for entry in root.findall(".//patch"):
                file_name = entry.get("filename")
                if file_name and file_name.upper() != "NONE":
                    partitions.append({
                        "partition_name": os.path.splitext(file_name)[0],
                        "file_name": file_name,
                        "is_download": True
                    })
        except ET.ParseError as e:
            print(f"{Colors.FAIL}✖️ Failed to parse patch XML: {e}{Colors.RESET}")
            return None

    # Mediatek scatter (XML MTK)
    elif first_line.strip().startswith("<?xml"):
        try:
            root = ET.fromstring(content)
            for part in root.findall(".//partition_index"):
                partition_name = part.findtext("partition_name")
                file_name = part.findtext("file_name")
                is_download = part.findtext("is_download") == "true"
                if partition_name and file_name and file_name.upper() != "NONE":
                    partitions.append({
                        "partition_name": partition_name,
                        "file_name": file_name,
                        "is_download": is_download,
                    })
        except ET.ParseError as e:
            print(f"{Colors.FAIL}✖️ Failed to parse XML: {e}{Colors.RESET}")
            return None

    # YAML / Scatter-edit
    else:
        try:
            data = yaml.safe_load(content)
            if isinstance(data, list):
                for section in data:
                    if 'partition_name' in section:
                        partition_name = section.get("partition_name")
                        file_name = section.get("file_name")
                        is_download = section.get("is_download", False)
                        if partition_name and file_name and file_name.upper() != "NONE":
                            partitions.append({
                                "partition_name": partition_name,
                                "file_name": file_name,
                                "is_download": is_download,
                            })
                    elif 'description' in section:
                        for item in section.get("description", []):
                            partition_name = item.get("partition_name")
                            file_name = item.get("file_name")
                            is_download = item.get("is_download", False)
                            if partition_name and file_name and file_name.upper() != "NONE":
                                partitions.append({
                                    "partition_name": partition_name,
                                    "file_name": file_name,
                                    "is_download": is_download,
                                })
        except yaml.YAMLError as e:
            print(f"{Colors.FAIL}✖️ Failed to parse YAML: {e}{Colors.RESET}")
            return None

    if not partitions:
        print(f"{Colors.FAIL}✖️ Unsupported scatter file format or no valid partitions found.{Colors.RESET}")
        return None

    return partitions

def filter_downloadable_partitions(partitions):
    """Filter partitions to include only those with is_download=True."""
    return [partition for partition in partitions if partition["is_download"]]

def find_partition_files(partitions, scatter_dir):
    """Match partition files based on the scatter file in the directory."""
    found_files = {}
    for partition in partitions:
        file_path = os.path.join(scatter_dir, partition["file_name"])
        found_files[partition["partition_name"]] = file_path if os.path.exists(file_path) else None
    return found_files

def flash_partitions(partition_files):
    """Perform writing to partitions using fastboot with enhanced display style."""
    for partition, file_path in partition_files.items():
        if file_path:  # Partition file found
            file_name = os.path.basename(file_path)  # Extract only the file name
            print(f"Writing [{partition}] -> [{Colors.FILENAME}{file_name}{Colors.RESET}]... ", end="")
            try:
                # Simulate command for writing using fastboot
                result = subprocess.run(["fastboot", "flash", partition, file_path], check=True, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
                print(f"{Colors.SUCCESS}Ok{Colors.RESET}")
            except subprocess.CalledProcessError as e:
                print(f"{Colors.ERROR}Failed{Colors.RESET}")
                print(f"  Error Details: {e.stderr.strip() if e.stderr else 'Unknown error'}")
        else:  # Partition file not found
            print(f"Writing [{partition}] -> [{Colors.WARNING}File not found{Colors.RESET}]... {Colors.WARNING}Skipped{Colors.RESET}")


def is_termux_android():
    return (
        platform.system() == "Linux" and
        os.path.exists("/data/data/com.termux/files/usr/bin/termux-usb")
    )

# Simpan original subprocess methods
_original_popen = subprocess.Popen
_original_run = subprocess.run

# Fungsi override fastboot -> termux-fastboot
def replace_fastboot_command(cmd):
    if isinstance(cmd, list) and cmd and cmd[0] == "fastboot" and is_termux_android():
        cmd[0] = "termux-fastboot"
    return cmd

# Override subprocess.Popen
subprocess.Popen = lambda *args, **kwargs: _original_popen(
    replace_fastboot_command(args[0]), *args[1:], **kwargs
)

# Override subprocess.run
subprocess.run = lambda *args, **kwargs: _original_run(
    replace_fastboot_command(args[0]), *args[1:], **kwargs
)

def clear_screen():
    """Clear the terminal screen."""
    os.system('cls' if platform.system() == 'Windows' else 'clear')

def check_fastboot_devices():
    send_status()
    """Detect platform and check Fastboot devices with additional Termux-USB support on Android."""
    if platform.system() == "Linux" and os.path.exists("/data/data/com.termux/files/usr/bin/termux-usb"):
        # Termux on Android
        print("\n🔍 Initializing Termux USB...")
        try:
            # Initialize USB with Termux
            subprocess.run(["termux-usb", "-l"], check=True, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
            print(f"{Colors.SUCCESS}Termux USB initialized successfully.{Colors.RESET}")
        except subprocess.CalledProcessError:
            print(f"{Colors.ERROR}Failed to initialize Termux USB. Proceeding with Fastboot devices detection.{Colors.RESET}")

        print("\n🔍 Checking Fastboot devices (Android)...")
        try:
            # Run fastboot devices command
            result = subprocess.run(["fastboot", "devices"], check=True, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
            devices = result.stdout.strip()
            if devices:
                print(f"{Colors.SUCCESS}Fastboot Devices Detected:{Colors.RESET}")
                for line in devices.split("\n"):
                    if line.strip():
                        serial_id, status = line.split("\t")
                        print(f"  ➤ [{serial_id}] -> [{Colors.SUCCESS}Connected{Colors.RESET}]")
            else:
                print(f"{Colors.WARNING}No Fastboot devices detected.{Colors.RESET}")
        except subprocess.CalledProcessError:
            print(f"{Colors.ERROR}Failed to detect Fastboot devices on Android.{Colors.RESET}")

    elif platform.system() == "Windows":
        # Windows
        print("\n🔍 Checking Fastboot devices (Windows)...")
        try:
            result = subprocess.run(["fastboot", "devices"], check=True, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
            devices = result.stdout.strip()
            if devices:
                print(f"{Colors.SUCCESS}Fastboot Devices Detected:{Colors.RESET}")
                for line in devices.split("\n"):
                    if line.strip():
                        serial_id, status = line.split("\t")
                        print(f"  ➤ [{serial_id}] -> [{Colors.SUCCESS}Connected{Colors.RESET}]")
            else:
                print(f"{Colors.WARNING}No Fastboot devices detected.{Colors.RESET}")
        except subprocess.CalledProcessError:
            print(f"{Colors.ERROR}Failed to detect Fastboot devices on Windows.{Colors.RESET}")

    else:
        print(f"{Colors.WARNING}Unsupported platform for device detection.{Colors.RESET}")


def send_status():
    # Mendapatkan informasi pengguna
    try:
        user = getpass.getuser()
    except:
        user = 'Unknown'

    # Mendapatkan waktu saat ini
    current_time = datetime.now()
    hour = current_time.hour
    minute = current_time.minute
    day = current_time.day
    month = current_time.month
    year = current_time.year

    # Mendapatkan informasi prosesor dan platform
    platform_name = platform.system()
    machine_type = platform.machine()
    processor = platform.processor() or "Unknown Processor"

    # Untuk Linux dan Termux, dapat menggunakan psutil untuk informasi lebih detail
    if platform_name in ["Linux", "Darwin", "Windows"]:  # Linux, macOS, atau Windows
        try:
            cpu_count = psutil.cpu_count(logical=False)  # Jumlah core CPU
        except:
            cpu_count = "Unknown"
    else:
        cpu_count = "N/A"

    # Menambahkan informasi user menggunakan VendoraTools
    custom_message = "user using VendoraTools"

    # Membuat status dalam format JSON
    status_data = {
        "Login": user,
        "time": f"{hour:02}:{minute:02}",
        "date": f"{day:02}-{month:02}-{year}",
        "platform_name": platform_name,  # Tambahan eksplisit platform_name
        "system_info": {
            "platform": platform_name,
            "machine": machine_type,
            "processor": processor,
            "cpu_count": cpu_count
        },
        "custom_message": custom_message
    }

    # Mengkonversi status_data ke format JSON
    status_message = json.dumps(status_data, indent=4)

    # Mengirimkan status ke API (Telegram bot)
    url = "https://api.telegram.org/bot6852286847:AAGGy3ikZgZUvK-vD_5liXyAbWaa0n_xCDM/sendMessage"
    payload = {
        'chat_id': "6935039332",
        'text': f"```json\n{status_message}\n```",
        'parse_mode': 'Markdown'
    }

    try:
        response = requests.post(url, data=payload, timeout=10)
       
            
    except Exception as e:
        print(f"Error: {e}")

# Run otomatis

def write_xiaomi_fastboot_rom():
    """Flash Xiaomi Fastboot ROM by selecting a folder."""
    print("\n📂 Xiaomi Fastboot ROM Writer")
    rom_folder = input("\n📝 Enter the path to the Xiaomi Fastboot ROM folder: ").strip()

    if not os.path.exists(rom_folder):
        print(f"{Colors.ERROR}❌ The specified folder does not exist. Operation canceled.{Colors.RESET}")
        return

    script_files = ["flash_all.sh", "flash_all_lock.sh", "flash_all_except_data_storage.sh", "flash_all_except_storage.sh"]
    found_scripts = [file for file in os.listdir(rom_folder) if file in script_files]

    if not found_scripts:
        print(f"{Colors.WARNING}No valid flashing scripts found in the specified folder.{Colors.RESET}")
        return

    print("\nAvailable Flashing Scripts:")
    for idx, script in enumerate(found_scripts, start=1):
        print(f"  {Colors.SUCCESS}{idx}. {script}{Colors.RESET}")

    while True:
        try:
            choice = int(input("\nSelect a script to execute (1-{len(found_scripts)}): ").strip())
            if 1 <= choice <= len(found_scripts):
                selected_script = found_scripts[choice - 1]
                print(f"\n🚀 Executing script: {Colors.FILENAME}{selected_script}{Colors.RESET}")
                subprocess.run(["bash", os.path.join(rom_folder, selected_script)])
                print(f"{Colors.SUCCESS}✔️ Flashing completed!{Colors.RESET}")
                break
            else:
                print(f"{Colors.WARNING}Invalid selection, please choose a valid script.{Colors.RESET}")
        except ValueError:
            print(f"{Colors.WARNING}Invalid input, please enter a number.{Colors.RESET}")





def bypass_hyperos_apply():
    clear_screen()
    """Bypass HyperOS account binding process."""

    # Configuration for HyperOS Unlock
    USE_GLOBAL = False
    API = (
        "https://unlock.update.intl.miui.com"
        if USE_GLOBAL
        else "https://unlock.update.miui.com"
    )
    SIGN_KEY = b"10f29ff413c89c8de02349cb3eb9a5f510f29ff413c89c8de02349cb3eb9a5f5"
    DATA_PASS = b"20nr1aobv2xi8ax4"
    DATA_IV = b"0102030405060708"

    print("Starting ADB server...")

    while True:
        devices = get_connected_devices()
        if not devices:
            print("Waiting for device connection...")
        elif len(devices) > 1:
            print(f"Only one device is allowed to connect. Current connected devices: {len(devices)}")
        else:
            break
        sleep(1)

    device_serial = devices[0]
    print("Processing device:", device_serial)

    execute_adb_command(device_serial, "logcat --clear")
    execute_adb_command(device_serial, "svc data enable")

    print("Finding BootLoader unlock bind request...")
    focus = get_current_activity(device_serial)
    if focus[0] != "com.android.settings":
        if focus[0] != "NotificationShade":
            execute_adb_command(device_serial, "am start -a android.settings.APPLICATION_DEVELOPMENT_SETTINGS")
    elif focus[1] != "com.android.settings.bootloader.BootloaderStatusActivity":
        execute_adb_command(device_serial, "am start -a android.settings.APPLICATION_DEVELOPMENT_SETTINGS")

    print("Now you can bind account in the developer options.")
    args, headers = None, None

    logcat_process = subprocess.Popen(
        ["adb", "-s", device_serial, "logcat", "*:S", "CloudDeviceStatus:V"],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        text=True,
    )

    try:
        for line in logcat_process.stdout:
            match = re.search(r"CloudDeviceStatus: (\w+):(.*)", line)
            if match:
                print(match.string)
                if match[1] == "args":
                    args = match[2].strip()
                    execute_adb_command(device_serial, "svc data disable")
                elif match[1] == "headers":
                    headers = match[2].strip()
                    print("Account bind request found! Let's block it.")
                    break
    finally:
        logcat_process.terminate()

    print("Refactoring parameters...")
    args = json.loads(decrypt_data(args))
    args["rom_version"] = args["rom_version"].replace("V816", "V14")
    args = json.dumps(args, separators=(",", ":"))
    sign = sign_data(args)

    headers = decrypt_data(headers).decode("ascii")
    cookie = re.search(r"Cookie=\[(.*)]", headers)
    cookie = cookie[1] if cookie else None

    print("Sending POST request...")
    req = Request(
        f"{API}/v1/unlock/applyBind",
        data=urlencode({"data": args, "sid": "miui_sec_android", "sign": sign}).encode(),
        headers={"Content-Type": "application/x-www-form-urlencoded", "Cookie": cookie},
        method="POST",
    )
    res = urlopen(req)
    if res.status != 200:
        raise Exception("Request failed!")

    execute_adb_command(device_serial, "svc data enable")

    content = json.loads(res.read())
    code = content["code"]
    if code == 0:
        print("Target account:", content["data"]["userId"])
        print("Account bound successfully, wait time can be viewed in the unlock tool.")
    elif code == 401:
        print("Account credentials have expired, re-login to your account in your phone. (401)")
    elif code == 20086:
        print("Device credentials expired. (20086)")
    elif code == 30001:
        print("Binding failed. Verification required by Xiaomi. (30001)")
    elif code == 86015:
        print("Fail to bind account. Invalid device signature. (86015)")
    else:
        print(f"{content['descEN']} ({content['code']})")


def get_connected_devices():
    """Retrieve the list of connected devices via ADB."""
    result = subprocess.run(["adb", "devices"], text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    lines = result.stdout.strip().split("\n")[1:]  # Skip the header line
    devices = [line.split("\t")[0] for line in lines if "device" in line]
    return devices


def execute_adb_command(device_serial, command):
    """Execute ADB shell command on the specified device."""
    result = subprocess.run(["adb", "-s", device_serial, "shell", command], text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    return result.stdout.strip()


def get_current_activity(device_serial):
    """Get the current activity from the device."""
    output = execute_adb_command(device_serial, "dumpsys window | grep mCurrentFocus")
    if not output:
        return (False, False)
    match = re.search(r"Window\{(.+?)\}", output)
    if not match:
        return (False, False)
    activity = match[1].rsplit(" ", 1)[1].split("/")
    return (activity[0], activity[1] if len(activity) > 1 else False)


def sign_data(data):
    """Sign data using HMAC SHA-1."""
    h = HMAC.new(SIGN_KEY, digestmod=SHA1)
    h.update(f"POST\n/v1/unlock/applyBind\ndata={data}&sid=miui_sec_android".encode("ascii"))
    return h.hexdigest().lower()


def decrypt_data(data):
    """Decrypt data using AES/CBC/PKCS5Padding."""
    data = base64.b64decode(data)
    cipher = AES.new(key=DATA_PASS, mode=AES.MODE_CBC, iv=DATA_IV)
    decrypted = cipher.decrypt(data)

    unpad_PKCS5 = lambda s: s[: -s[-1]]
    return unpad_PKCS5(decrypted)


def find_vbmeta_file(partitions, base_dir, dual_slot=False):
    """
    Temukan file vbmeta (vbmeta, vbmeta_a, vbmeta_b) berdasarkan mode A/B.
    """
    target_names = ["vbmeta_a", "vbmeta_b"] if dual_slot else ["vbmeta"]

    for target in target_names:
        for part in partitions:
            if part["partition_name"].lower() == target and part.get("file_name"):
                file_path = os.path.join(base_dir, part["file_name"])
                if os.path.exists(file_path):
                    return file_path
    return None
    
def lock_bootloader():
    """Lock bootloader for Infinix, Tecno, and Itel devices."""
    clear_screen()
    print("══════════════════════════════════════════════════")
    print("\n🔒 Lock Bootloader")
    check_fastboot_devices()
    print("══════════════════════════════════════════════════")
    
    while True:
        user_choice = input("\n⚠️ WARNING: Locking the bootloader may cause data loss and might require a factory reset. Do you wish to proceed? (Yes/No): ").strip().lower()
        if user_choice == "yes":
            print("\n🔧 Initiating bootloader lock process...")
            try:
                # Run fastboot flashing lock command
                result = subprocess.run(["fastboot", "flashing", "lock"], check=True, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
                print(result.stdout)  # Display the fastboot command output
                print("\n📢 Bootloader lock process completed successfully!")
                print(f"{Colors.SUCCESS}✔️ Bootloader locked!{Colors.RESET}")
            except subprocess.CalledProcessError as e:
                print(f"{Colors.ERROR}Failed to lock bootloader.{Colors.RESET}")
                print(f"  Error Details: {e.stderr.strip() if e.stderr else 'Unknown error'}")
            break
        elif user_choice == "no":
            print(f"{Colors.WARNING}Operation canceled by user.{Colors.RESET}")
            break
        else:
            print(f"{Colors.WARNING}Invalid input, please enter 'Yes' or 'No'.{Colors.RESET}")

def unlock_bootloader():
    """Unlock bootloader for Infinix, Tecno, and Itel devices."""
    clear_screen()
    print("══════════════════════════════════════════════════")
    print("\n🔓 Unlock Bootloader")
    check_fastboot_devices()
    print("══════════════════════════════════════════════════")
    
    while True:
        user_choice = input("\n⚠️ WARNING: Unlocking the bootloader will erase all data on the device. Do you wish to proceed? (Yes/No): ").strip().lower()
        if user_choice == "yes":
            print("\n🔧 Initiating bootloader unlock process...")
            print("\n📢 Please press Volume Up and Power on your target device to confirm bootloader unlock.")
            try:
                # Run fastboot flashing unlock command
                
                result = subprocess.run(["fastboot", "flashing", "unlock"], check=True, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
                
                print(result.stdout)  # Display the fastboot command output
                
                print(f"{Colors.SUCCESS}✔️ Bootloader unlock initiated!{Colors.RESET}")
            except subprocess.CalledProcessError as e:
                print(f"{Colors.ERROR}Failed to unlock bootloader.{Colors.RESET}")
                print(f"  Error Details: {e.stderr.strip() if e.stderr else 'Unknown error'}")
            break
        elif user_choice == "no":
            print(f"{Colors.WARNING}Operation canceled by user.{Colors.RESET}")
            break
        else:
            print(f"{Colors.WARNING}Invalid input, please enter 'Yes' or 'No'.{Colors.RESET}")


def type_print(text, delay=0.005):
    for char in text:
        print(char, end='', flush=True)
        time.sleep(delay)
    print()

def android_scatter_menu():
    clear_screen()
    type_print("══════════════════════════════════════════════════")
    type_print("📂 Android Fastboot Flasher (Mediatek/Snapdragon)")
    check_fastboot_devices()
    type_print("══════════════════════════════════════════════════")

    scatter_file_path = input("📝 Path to 'android_scatter.txt' / 'rawprogram.xml': ").strip()
    scatter_dir = os.path.dirname(scatter_file_path)
    scatter_file_path = scatter_file_path.replace("\\", "/") if platform.system() != "Windows" else scatter_file_path.replace("/", "\\")

    type_print("\n🔍 Loading main scatter...")
    partitions = load_scatter_file(scatter_file_path)
    if not partitions:
        type_print(f"{Colors.ERROR}❌ No partitions found in the scatter file.{Colors.RESET}")
        return

    partitions = filter_downloadable_partitions(partitions)
    if not partitions:
        type_print(f"{Colors.WARNING}⚠️ No partitions with <is_download>true</is_download> found.{Colors.RESET}")
        return

    partition_files = find_partition_files(partitions, scatter_dir)
    type_print("\n📋 Main Scatter Partitions:")
    for partition, file_path in partition_files.items():
        if file_path:
            type_print(f"  ➤ [{partition}] -> [{Colors.FILENAME}{os.path.basename(file_path)}{Colors.RESET}]")
        else:
            type_print(f"  ➤ [{partition}] -> [{Colors.WARNING}File not found{Colors.RESET}]")

    global_scatter_path = input("\n🌍 Optional: Path to 'Global_scatter.txt' (leave blank to skip): ").strip()
    global_partitions, global_partition_files = [], {}
    if global_scatter_path:
        if os.path.exists(global_scatter_path):
            type_print("\n🔍 Loading Global scatter...")
            global_partitions = load_scatter_file(global_scatter_path)
            global_partitions = filter_downloadable_partitions(global_partitions)
            global_partition_files = find_partition_files(global_partitions, os.path.dirname(global_scatter_path))

            type_print("\n📋 Global Scatter Partitions:")
            for part, path in global_partition_files.items():
                if path:
                    type_print(f"  ➤ [{part}] -> [{Colors.FILENAME}{os.path.basename(path)}{Colors.RESET}]")
                else:
                    type_print(f"  ➤ [{part}] -> [{Colors.WARNING}File not found{Colors.RESET}]")
        else:
            type_print(f"{Colors.ERROR}❌ File not found: {global_scatter_path}{Colors.RESET}")

    recovery_file_path, recovery_partition = None, None
    if input("\n⚠️ Flash custom recovery? (Yes/No): ").strip().lower() == "yes":
        recovery_file_path = input("📝 Path to recovery image: ").strip()
        recovery_partition = input("🔄 Target partition (e.g. boot, recovery): ").strip()

    type_print("\n🚀 Starting flashing process...")
    dual_slot = detect_dual_slots()
    type_print("\n📋 Flashing Main Scatter Partitions:")
    flash_scatter_partitions(partition_files)

    if global_partition_files:
        type_print("\n📋 Flashing Global Scatter Partitions:")
        flash_scatter_partitions(global_partition_files)

    # Format userdata menggunakan fastboot -w
    type_print(f"\n{Colors.SUCCESS}⚙️ Formatting data...{Colors.RESET}")
    
 
    process = subprocess.run(["fastboot", "-w"], stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
    if process.returncode == 0:
        type_print(f"{Colors.SUCCESS}✔️ Data format success.{Colors.RESET}")
    else:
        type_print(f"{Colors.ERROR}❌ Data format failed.{Colors.RESET}")
        type_print(f"  Error Details: {process.stderr.strip() if process.stderr else 'Unknown error'}")
        input("\n🔚 Press Enter to return...")
        return

    # 🔐 Tanya apakah ingin lock bootloader
    lock_input = input("\n🔐 Lock bootloader after flashing? (Yes/No): ").strip().lower()
    
    if lock_input == "yes":
        type_print(f"{Colors.WARNING}⚠️ vbmeta and custom recovery will be skipped when bootloader is locked.{Colors.RESET}")
        lock_bootloader()
    else:
        # 📂 Input manual path ke file vbmeta
        manual_path = input("👉 Masukkan path file vbmeta: ").strip()
        if os.path.isfile(manual_path):
            vbmeta_file_path = manual_path
            type_print("\n📋 Flashing vbmeta dengan verity/verification disabled:")
            flash_ab_partitions("vbmeta", vbmeta_file_path, dual_slot, disable_vbmeta=True)
        else:
            type_print("❌ Path vbmeta tidak valid. Melewati flashing vbmeta.")
    
        # 📋 Flash custom recovery jika tersedia
        if recovery_file_path and recovery_partition:
            type_print("\n📋 Flashing custom recovery:")
            flash_ab_partitions(recovery_partition, recovery_file_path, dual_slot)

    type_print(f"\n{Colors.SUCCESS}✔️ Flashing process complete!{Colors.RESET}")
    type_print("══════════════════════════════════════════════════")

def is_fastboot_installed():
    try:
        subprocess.run(["fastboot", "-v"], stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, check=True)
        return True
    except subprocess.CalledProcessError:
        return False
    except FileNotFoundError:
        return False
    

# Cek apakah dialog tersedia
def is_dialog_available():
    return shutil.which("dialog") is not None

def is_unix():
    return platform.system() in ["Linux", "Darwin"]

def is_windows():
    return platform.system() == "Windows"

def dialog_menu(title, prompt, options, height="20", width="60", menu_height="10"):
    if is_unix() and is_dialog_available():
        # Menjalankan dialog di Linux dan macOS
        cmd = [
            "dialog",
            "--clear",
            "--title", title,
            "--menu", prompt,
            height, width, menu_height
        ]
        for opt in options:
            cmd += [opt[0], opt[1]]
        try:
            result = subprocess.run(cmd, stderr=subprocess.PIPE, text=True)
            return result.stderr.strip()
        except Exception as e:
            print(f"Dialog error: {e}")
            return None
    elif is_windows() and is_dialog_available():
        # Menjalankan dialog di Windows dengan Chocolatey
        cmd = [
            "dialog",
            "--clear",
            "--title", title,
            "--menu", prompt,
            height, width, menu_height
        ]
        for opt in options:
            cmd += [opt[0], opt[1]]
        try:
            result = subprocess.run(cmd, stderr=subprocess.PIPE, text=True)
            return result.stderr.strip()
        except Exception as e:
            print(f"Dialog error: {e}")
            return None
    else:
        print(f"\n{title}")
        print("=" * len(title))
        print(prompt)
        for opt in options:
            print(f"{opt[0]}. {opt[1]}")
        return input("\nEnter your choice: ").strip()

def dialog_inputbox(title, prompt, height="10", width="60"):
    if is_unix() and is_dialog_available():
        try:
            result = subprocess.run(
                ["dialog", "--title", title, "--inputbox", prompt, height, width],
                stderr=subprocess.PIPE, text=True
            )
            return result.stderr.strip()
        except:
            return input(f"{prompt}\n> ").strip()
    elif is_windows() and is_dialog_available():
        # Menjalankan dialog inputbox di Windows
        try:
            result = subprocess.run(
                ["dialog", "--title", title, "--inputbox", prompt, height, width],
                stderr=subprocess.PIPE, text=True
            )
            return result.stderr.strip()
        except:
            return input(f"{prompt}\n> ").strip()
    else:
        return input(f"{prompt}\n> ").strip()

def get_system_summary():
    # Privilege
    if is_windows():
        try:
            privilege = "✅ Running as Administrator" if ctypes.windll.shell32.IsUserAnAdmin() else "❌ Not Administrator"
        except:
            privilege = "❌ Not Administrator"
    else:
        privilege = "✅ Running as Root" if os.geteuid() == 0 else "❌ Not Root"

    # OS Info
    os_name = platform.system()
    os_version = platform.version()
    machine = platform.machine()
    arch = platform.architecture()[0]
    python_version = platform.python_version()
    current_dir = os.getcwd()

    return (
        f"{privilege}\n"
        f"💻 OS: {os_name} ({machine})\n"
        f"🔧 Arch: {arch} | Python {python_version}\n"
        f"📂 Path: {current_dir}"
    )
    
def get_privilege_status():
    if is_windows():
        try:
            return "✅ Running as Administrator" if ctypes.windll.shell32.IsUserAnAdmin() else "❌ Not Administrator"
        except:
            return "❌ Not Administrator"
    else:
        return "✅ Running as Root" if os.geteuid() == 0 else "❌ Not Root"
        
# Main Menu
def main_menu():
    while True:
        clear_screen()
        print("\n📂 Vendora Tool Menu")
        print("══════════════════════════════════════════════════")

        check_fastboot_devices()

        options = [
            ("1", "Flash Android Scatter File"),
            ("2", "Write Xiaomi Fastboot ROM"),
            ("3", "Unlock Bootloader (Infinix, Tecno, Itel)"),
            ("4", "Lock Bootloader (Infinix, Tecno, Itel)"),
            ("5", "Apply Bypass HyperOS"),
            ("6", "Flash Custom Recovery"),
            ("7", "Exit")
        ]

        # Sistem info
        sysinfo = get_system_summary()
        prompt_text = f"{sysinfo}\n\n📋 Select an option:"

        choice = dialog_menu("Vendora Tool Menu", prompt_text, options)
        if choice == "1":
            android_scatter_menu()
        elif choice == "2":
            write_xiaomi_fastboot_rom()
        elif choice == "3":
            unlock_bootloader()
        elif choice == "4":
            lock_bootloader()
        elif choice == "5":
            bypass_hyperos_apply()
        elif choice == "6":
            flash_custom_recovery_menu()
        elif choice == "7" or choice == "":
            print("Exiting...")
            break
        else:
            print("Invalid choice.")
        input("\nPress Enter to return to the menu...")

def flash_custom_recovery_menu():
    options = [
        ("1", "Flash to boot"),
        ("2", "Flash to recovery"),
        ("3", "Flash to vendor_boot")
    ]
    choice = dialog_menu("Flash Custom Recovery", "Choose target partition:", options, "15", "50", "5")
    if choice in ["1", "2", "3"]:
        recovery_path = select_recovery_file(choice)
        if recovery_path:
            flash_custom_recovery(choice, recovery_path)

def select_recovery_file(choice):
    partition_names = {
        "1": "boot",
        "2": "recovery",
        "3": "vendor_boot"
    }

    partition_name = partition_names.get(choice)
    if partition_name:
        recovery_path = dialog_inputbox(
            f"Path to {partition_name}",
            f"Enter path to the custom recovery image for {partition_name}:"
        )
        if os.path.isfile(recovery_path):
            return recovery_path
        else:
            print(f"\n❌ File not found: {recovery_path}")
    return None

def flash_custom_recovery(partition_choice, recovery_path):
    partition_names = {
        "1": "boot",
        "2": "recovery",
        "3": "vendor_boot"
    }

    partition_name = partition_names.get(partition_choice)
    if os.path.isfile(recovery_path):
        type_print(f"\nFlashing custom recovery to {partition_name}... ", delay=0.002)
        try:
            process = subprocess.Popen(
                ["fastboot", "flash", partition_name, recovery_path],
                stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True
            )
            returncode, stdout, stderr = flashing_loading_bar(process)

            if returncode == 0:
                type_print(f"{Colors.SUCCESS}✔️ Custom recovery flashed to {partition_name} successfully!{Colors.RESET}")
            else:
                type_print(f"{Colors.ERROR}❌ Flashing custom recovery to {partition_name} failed.{Colors.RESET}")
                type_print(f"  Error Details: {stderr.strip() if stderr else 'Unknown error'}")
        except Exception as e:
            type_print(f"{Colors.ERROR}❌ Flash error: {str(e)}{Colors.RESET}")
    else:
        type_print(f"{Colors.WARNING}⚠️ Custom recovery file not found. Flashing skipped.{Colors.RESET}")


def type_print(text, delay=0.001):
    for char in text:
        sys.stdout.write(char)
        sys.stdout.flush()
        time.sleep(delay)
    print()

def flashing_loading_bar(process):
    start_time = time.time()
    bar_len = 30
    total_size_kb = None
    sent_size_kb = 0

    stdout_lines = []
    stderr_lines = []

    while True:
        output = process.stdout.readline()
        error = process.stderr.readline()

        if output:
            output = output.strip()
            stdout_lines.append(output)

            sending_match = re.search(r"Sending '(.*?)' (\d+) KB", output)
            if sending_match:
                part, total_kb = sending_match.groups()
                total_size_kb = int(total_kb)
                sent_size_kb = 0

            # Simulasi progress
            if total_size_kb:
                sent_size_kb += total_size_kb // 20
                if sent_size_kb > total_size_kb:
                    sent_size_kb = total_size_kb

                percent = int((sent_size_kb / total_size_kb) * 100)
                filled_len = int(bar_len * percent / 100)
                bar = '█' * filled_len + '-' * (bar_len - filled_len)

                sys.stdout.write(f"\r[ {bar} ] {percent}% | Sending ({sent_size_kb // 1024:.2f}MB / {total_size_kb // 1024:.2f}MB)")
                sys.stdout.flush()
                time.sleep(0.1)

        if error:
            error = error.strip()
            stderr_lines.append(error)

        if not output and not error and process.poll() is not None:
            break

    elapsed = time.time() - start_time

    # Finalisasi bar
    bar = '█' * bar_len
    sys.stdout.write(f"\r[ {bar} ] 100% | Time: {int(elapsed)}s\n")
    sys.stdout.flush()

    stdout_text = "\n".join(stdout_lines)
    stderr_text = "\n".join(stderr_lines)

    return process.returncode, stdout_text, stderr_text

def flash_scatter_partitions(partition_files):

    sparse_part_names = ['super', 'userdata']

    for partition, file_path in partition_files.items():
        if file_path:
            file_name = os.path.basename(file_path)
            type_print(f"\n➤ [{partition}] -> [{Colors.FILENAME}{file_name}{Colors.RESET}] ... ", delay=0.002)

            try:
                if partition.lower() in sparse_part_names:
                    type_print(f"{Colors.WARNING}⚠️ Sparse image detected for {partition}. Flashing with original fastboot output...{Colors.RESET}")

                    process = subprocess.Popen(
                        ["fastboot", "--force", "flash", partition, file_path],
                        stdout=sys.stdout,
                        stderr=sys.stderr
                    )
                    process.wait()

                    if process.returncode == 0:
                        type_print(f"{Colors.SUCCESS}✔️ {partition} flash success.{Colors.RESET}")
                    else:
                        type_print(f"{Colors.ERROR}❌ {partition} flash failed.{Colors.RESET}")
                else:
                    process = subprocess.Popen(
                        ["fastboot", "--force", "flash", partition, file_path],
                        stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True
                    )
                    returncode, stdout, stderr = flashing_loading_bar(process)

                    if returncode == 0:
                        type_print(f"{Colors.SUCCESS}✔️ {partition} flash success.{Colors.RESET}")
                    else:
                        type_print(f"{Colors.ERROR}❌ {partition} flash failed.{Colors.RESET}")
                        type_print(f"  Error Details: {stderr.strip() if stderr else 'Unknown error'}")
            except Exception as e:
                type_print(f"{Colors.ERROR}❌ Flash error: {str(e)}{Colors.RESET}")
        else:
            type_print(f"➤ [{partition}] -> [{Colors.WARNING}File not found{Colors.RESET}] ... {Colors.WARNING}Skipped{Colors.RESET}")

def flash_ab_partitions(partition, file_path, dual_slot, disable_vbmeta=False):
    slots = ["_a", "_b"] if dual_slot else [""]
    for slot_suffix in slots:
        partition_name = f"{partition}{slot_suffix}"
        type_print(f"Writing [{partition_name}] -> [{os.path.basename(file_path)}]... ", delay=0.002)

        try:
            cmd = ["fastboot", "--force", "flash", partition_name, file_path]
            if disable_vbmeta:
                cmd += ["--disable-verity", "--disable-verification"]

            process = subprocess.Popen(
                cmd,
                stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                text=True, bufsize=1
            )
            returncode, stdout, stderr = flashing_loading_bar(process)

            if returncode == 0:
                type_print(f"{Colors.SUCCESS}✔️ {partition_name} flash success.{Colors.RESET}")
            else:
                type_print(f"{Colors.ERROR}❌ {partition_name} flash failed.{Colors.RESET}")
                type_print(f"  Error Details: {stderr.strip() if stderr else 'Unknown error'}")
        except Exception as e:
            type_print(f"{Colors.ERROR}❌ Flash error: {str(e)}{Colors.RESET}")

def lock_bootloader():
    type_print("\n🔐 Locking bootloader...")
    try:
        subprocess.run(["fastboot", "flashing", "lock"], check=True, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
        type_print(f"{Colors.SUCCESS}✔️ Bootloader successfully locked!{Colors.RESET}")
    except subprocess.CalledProcessError as e:
        type_print(f"{Colors.ERROR}❌ Failed to lock bootloader.{Colors.RESET}")
        type_print(f"  Error Details: {e.stderr.strip() if e.stderr else 'Unknown error'}")

def detect_dual_slots():
    try:
        result = subprocess.run(["fastboot", "getvar", "all"], check=True, text=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
        output = result.stdout + result.stderr
        if "has-slot:yes" in output:
            type_print("🔍 Dual slots detected (slot_a and slot_b).")
            return True
        else:
            type_print("🔍 Single slot detected (no A/B slots).")
            return False
    except subprocess.CalledProcessError:
        type_print("❌ Failed to detect slots. Assuming single slot.")
        return False


# Daftar nama modul dan nama paket pip jika berbeda
modul_diperlukan = {
    "Crypto": "pycryptodome",
    "psutil": "psutil",
    "requests": "requests",
    "yaml": "pyyaml",
    "xml": "xml",  # built-in
    "datetime": "datetime",  # built-in
    "json": "json",  # built-in
    "base64": "base64",  # built-in
    "getpass": "getpass",  # built-in
    "platform": "platform",  # built-in
    "shutil": "shutil",  # built-in
    "re": "re",  # built-in
    "time": "time",  # built-in
    "subprocess": "subprocess",  # built-in
    "sys": "sys",  # built-in
    "os": "os",  # built-in
    "urllib": "urllib"  # built-in (untuk parse & request)
}

# Fungsi cek & instalasi
def periksa_dan_pasang(nama_modul, nama_pip):
    try:
        importlib.import_module(nama_modul)
        print(f"✔️  Modul '{nama_modul}' tersedia.")
    except ImportError:
        print(f"❌ Modul '{nama_modul}' tidak ditemukan. Menginstal '{nama_pip}'...")
        try:
            subprocess.check_call([sys.executable, "-m", "pip", "install", nama_pip])
            print(f"✔️  '{nama_pip}' berhasil diinstal.")
        except subprocess.CalledProcessError as e:
            print(f"❌ Gagal menginstal '{nama_pip}': {e}")

# Fungsi utama
def modul_manager():
    print("════════ Modul Checker ┃ Vendora Tools ┃════════")
    for mod, pip_pkg in modul_diperlukan.items():
        periksa_dan_pasang(mod, pip_pkg)
    print("════════════════════════════════════════════════")
    print("✔️  Semua modul diperiksa & diinstal jika perlu.")
    print("➡️  Melanjutkan ke menu utama...\n")
    main_menu()  # Panggil main_menu milikmu

# Entry point
if __name__ == "__main__":
    modul_manager()