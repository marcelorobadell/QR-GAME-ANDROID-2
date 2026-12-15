import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET

os.makedirs("qa-review", exist_ok=True)

def adb(*args, check=True):
    return subprocess.run(["adb", *args], text=True, capture_output=True, check=check, timeout=45).stdout

def snapshot(label):
    adb("shell", "uiautomator", "dump", "/sdcard/review.xml", check=False)
    adb("pull", "/sdcard/review.xml", "qa-review/" + label + ".xml", check=False)
    adb("shell", "screencap", "-p", "/sdcard/review.png", check=False)
    adb("pull", "/sdcard/review.png", "qa-review/" + label + ".png", check=False)
    try:
        return ET.parse("qa-review/" + label + ".xml").getroot()
    except (FileNotFoundError, ET.ParseError):
        return None

def center(node):
    nums = list(map(int, re.findall(r"\d+", node.get("bounds", ""))))
    if len(nums) != 4:
        raise RuntimeError("Missing bounds for UI element")
    return str((nums[0] + nums[2]) // 2), str((nums[1] + nums[3]) // 2)

def text_of(node):
    return (node.get("text", "") + " " + node.get("content-desc", "")).strip()

def find(root, value, exact=False):
    if root is None:
        return None
    for node in root.iter():
        text = text_of(node)
        if (text == value if exact else value.casefold() in text.casefold()):
            return node
    return None

def click(node):
    x, y = center(node)
    adb("shell", "input", "tap", x, y)

def wait_for(value, label, timeout=150):
    deadline = time.monotonic() + timeout
    counter = 0
    while time.monotonic() < deadline:
        root = snapshot(label)
        launcher = find(root, "Pixel Launcher isn't responding")
        if launcher is not None:
            close = find(root, "Close app", exact=True)
            if close is not None:
                click(close)
                time.sleep(3)
                continue
        consent = find(root, "Do not consent", exact=True)
        if consent is not None:
            click(consent)
            time.sleep(5)
            continue
        target = find(root, value, exact=True)
        if target is not None:
            return root, target
        if counter % 3 == 2:
            adb("shell", "input", "swipe", "160", "510", "160", "190", "450")
        counter += 1
        time.sleep(4)
    raise RuntimeError("UI element not reached: " + value)

try:
    adb("install", "-r", "app/build/outputs/apk/debug/app-debug.apk")
    adb("shell", "am", "start", "-n", "com.aistudio.qrcashgame.xkqzpm/com.example.MainActivity")
    _, skip = wait_for("Pular", "onboarding")
    click(skip)
    _, tab = wait_for("Entrar", "auth-register")
    click(tab)
    root, _ = wait_for("Entrar na Conta Local", "auth-login")
    fields = [n for n in root.iter() if n.get("class") == "android.widget.EditText"]
    if len(fields) != 2:
        raise RuntimeError("Expected two login fields; found " + str(len(fields)))
    click(fields[0])
    adb("shell", "input", "text", "play.review")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    root = snapshot("auth-username")
    fields = [n for n in root.iter() if n.get("class") == "android.widget.EditText"] if root is not None else []
    if len(fields) != 2:
        raise RuntimeError("Login fields unavailable after username entry")
    click(fields[1])
    adb("shell", "input", "text", "ReviewDemo2026!")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    _, submit = wait_for("Entrar na Conta Local", "auth-filled")
    click(submit)
    wait_for("Google Play Review", "first-login", timeout=180)
    adb("shell", "am", "force-stop", "com.aistudio.qrcashgame.xkqzpm")
    adb("shell", "am", "start", "-n", "com.aistudio.qrcashgame.xkqzpm/com.example.MainActivity")
    wait_for("Google Play Review", "restart", timeout=120)
    with open("qa-review/result.txt", "w") as f:
        f.write("clean_install_login=passed\nrestart=passed\nbackend=staging\n")
finally:
    adb("logcat", "-d", "-t", "1500", check=False)
