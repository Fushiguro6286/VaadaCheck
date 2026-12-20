"""The spec-16 demo on the connected phone, in airplane mode, with the sentence typed.
Usage: python scripts/demo-check.py [runs]      (phone unlocked, app installed, English screens)
Puts airplane mode back the way it was."""
import os, re, subprocess, sys, time
import xml.etree.ElementTree as ET

ADB = os.environ.get("ADB") or os.path.join(os.environ["LOCALAPPDATA"], "Android/Sdk/platform-tools/adb.exe")
APP = "com.luffy.vaadacheck"


def sh(cmd):
    return subprocess.run([ADB, "shell", cmd], capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=60).stdout


def nodes():
    xml = sh("uiautomator dump /data/local/tmp/ui.xml >/dev/null 2>&1; cat /data/local/tmp/ui.xml; rm -f /data/local/tmp/ui.xml")
    try:
        root = ET.fromstring(xml[xml.index("<?xml"):])
    except (ValueError, ET.ParseError):
        return []  # the screen was still moving
    return [(n.get("text") or n.get("content-desc") or "", n.get("class"),
             list(map(int, re.findall(r"\d+", n.get("bounds"))))) for n in root.iter("node")]


def find(text, cls=None, on_screen=None, exact=False):
    for t, c, b in on_screen or nodes():
        if (text == t if exact else text in t) and (cls is None or cls in c) and b[2] > b[0] and b[3] > b[1]:
            return b
    return None


def wait(text, cls=None, secs=20, scroll=False, exact=False):
    """[scroll]: look further down the page, then back up, as a person does after going too far."""
    end = time.time() + (2 * secs if scroll else secs)
    swipes = 0
    while time.time() < end:
        on_screen = nodes()
        if not on_screen:
            continue  # the read failed: the text may well be there, so do not scroll past it
        b = find(text, cls, on_screen, exact)
        if b:
            return b
        if scroll:
            sh("input swipe 540 1050 540 550 900" if swipes % 12 < 6 else "input swipe 540 550 540 1050 900")
            swipes += 1
    raise AssertionError(f"not on screen: {text or cls}")


def tap(text, cls=None, **kw):
    b = wait(text, cls, **kw)
    while (again := wait(text, cls, **kw)) != b:  # still gliding: a tap would only stop the scroll
        b = again
    sh(f"input tap {(b[0] + b[2]) // 2} {(b[1] + b[3]) // 2}")


def last_vibration():
    """Time of the app's newest vibration. Not a count: the phone's log has a fixed length."""
    times = re.findall(r"(\d\d-\d\d \d\d:\d\d:\d\d\.\d+) \|.*" + re.escape(APP), sh("dumpsys vibrator_manager"))
    return max(times, default="")


def demo():
    sh("input keyevent KEYCODE_HOME")
    sh(f"am force-stop {APP}")
    sh(f"am start -W -n {APP}/.MainActivity")
    tap("Try a sample")
    tap("Sample Life insurance paper")
    wait("This is NOT an FD")
    tap("Listen to the promise")
    tap("Salesperson agrees")
    tap("Type what they said")
    before = last_vibration()
    tap("", "EditText")
    sh("input text 'Sir,%sthis%sis%sjust%slike%san%sFD,%s12%%sguaranteed'")
    tap("Check what they said")
    tap("Close typing")  # the keyboard covers the cards
    wait("Contradicted", scroll=True)
    wait("on page 5", scroll=True)
    assert last_vibration() > before, "no vibration in the vibrator log"
    tap("What you really earn", scroll=True)
    wait("4.5%")
    tap("Make the Vaada Receipt", scroll=True)
    tap("I don't confirm", exact=True, scroll=True)  # the button, not the same words in the instructions above it
    assert 'checked="true"' in sh("uiautomator dump /data/local/tmp/ui.xml >/dev/null 2>&1; cat /data/local/tmp/ui.xml"), "I don't confirm is not ticked"
    tap("Share PDF")
    wait("vaada-receipt.pdf")
    sh("input keyevent KEYCODE_BACK")


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    runs = int(sys.argv[1]) if len(sys.argv) > 1 else 1
    was_on = sh("settings get global airplane_mode_on").strip() == "1"
    passed = 0
    sh("svc power stayon usb")
    sh("cmd connectivity airplane-mode enable")
    try:
        for i in range(runs):
            t = time.time()
            try:
                demo()
                passed += 1
                print(f"run {i + 1}: passed in {time.time() - t:.0f} s", flush=True)
            except AssertionError as e:
                print(f"run {i + 1}: FAILED, {e}", flush=True)
                print("  on screen:", [t for t, _, _ in nodes() if t][:25], flush=True)
    finally:
        if not was_on:
            sh("cmd connectivity airplane-mode disable")
        sh("svc power stayon false")
    print(f"{passed} of {runs} passed")
    sys.exit(passed != runs)
