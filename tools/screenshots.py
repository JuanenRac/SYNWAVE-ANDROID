# =============================================================================
# SYNWAVE - tools/screenshots.py
# Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
# GPL-3.0-or-later - see LICENSE
# =============================================================================
"""Takes the screenshots of the README in docs/screenshots from the application running in an emulator: see .github/workflows/screenshots.yml."""
import hashlib
import subprocess
import tempfile
import time
import xml.etree.ElementTree as ElementTree
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "docs" / "screenshots"
APP = "es.electrohobby3d.synwave"
PROXY = """import { readFileSync } from "node:fs";
import { request } from "node:http";
import { createServer } from "node:https";
createServer({ key: readFileSync(process.argv[2]), cert: readFileSync(process.argv[3]) }, (incoming, answer) => {
  const onward = request({ host: "127.0.0.1", port: 8470, path: incoming.url, method: incoming.method, headers: incoming.headers }, (reply) => {
    answer.writeHead(reply.statusCode, reply.headers);
    reply.pipe(answer);
  });
  onward.on("error", () => { answer.writeHead(502); answer.end(); });
  incoming.pipe(onward);
}).listen(8443, "0.0.0.0");
"""


def adb(*arguments: str) -> bytes:
    return subprocess.run(["adb", *arguments], check=True, capture_output=True, timeout=180).stdout


def shell(*arguments: str) -> None:
    adb("shell", *arguments)


def nodes() -> list[ElementTree.Element]:
    """What is on the screen now, as Android describes it."""
    shell("uiautomator", "dump", "/sdcard/screen.xml")
    return list(ElementTree.fromstring(adb("exec-out", "cat", "/sdcard/screen.xml")).iter("node"))


def wait_for(text: str) -> ElementTree.Element:
    for _ in range(60):
        for node in nodes():
            if node.get("text", "").startswith(text):
                return node
        time.sleep(1)
    raise SystemExit(f"the screen never showed {text!r}: {[n.get('text') for n in nodes() if n.get('text')]}")


def capture(name: str, width: int) -> None:
    time.sleep(2)
    OUT.mkdir(parents=True, exist_ok=True)
    path = OUT / f"{name}.png"
    path.write_bytes(adb("exec-out", "screencap", "-p"))
    image = Image.open(path).convert("RGB")
    image.resize((width, round(image.height * width / image.width))).quantize(128).save(path, optimize=True)
    print(f"{path.name}: {path.stat().st_size} bytes")


def tap(node: ElementTree.Element) -> None:
    left, top, right, bottom = (int(n) for n in node.get("bounds", "").replace("][", ",").strip("[]").split(","))
    shell("input", "tap", str((left + right) // 2), str((top + bottom) // 2))
    time.sleep(1)


def write(field: int, text: str) -> None:
    """Types into the field of that number, from the top; the keyboard is closed afterwards."""
    tap([n for n in nodes() if n.get("class") == "android.widget.EditText"][field])
    shell("input", "text", text)
    shell("input", "keyevent", "111")
    time.sleep(1)


def main() -> None:
    server = ROOT / "synwave-server"
    folder = Path(tempfile.mkdtemp(prefix="synwave-shots-"))
    subprocess.run(["openssl", "req", "-x509", "-newkey", "rsa:2048", "-nodes", "-days", "1", "-subj", "/CN=synwave-demo",
                    "-keyout", str(folder / "tls.key"), "-out", str(folder / "tls.crt")], check=True, capture_output=True)
    der = subprocess.run(["openssl", "x509", "-in", str(folder / "tls.crt"), "-outform", "DER"], check=True, capture_output=True).stdout
    # The server speaks plain HTTP on this computer; the application only accepts TLS, so a proxy of this run stands in front.
    proxy_code = folder / "proxy.mjs"
    proxy_code.write_text(PROXY, encoding="utf-8")
    api = subprocess.Popen(["node", "dist/server.mjs"], cwd=server)
    proxy = subprocess.Popen(["node", str(proxy_code), str(folder / "tls.key"), str(folder / "tls.crt")])
    try:
        adb("install", "-r", str(ROOT / "app" / "build" / "outputs" / "apk" / "debug" / "app-debug.apk"))
        shell("settings", "put", "secure", "show_ime_with_hard_keyboard", "0")
        shell("am", "start", "-W", "-n", f"{APP}/.MainActivity")
        wait_for("No server configured")
        capture("not-configured", 405)
        write(0, "10.0.2.2:8443")
        write(2, hashlib.sha256(der).hexdigest())
        tap(wait_for("Save"))
        wait_for("Connected")
        capture("connected", 405)
        proxy.kill()
        api.kill()
        wait_for("The server does not answer")
        capture("no-answer", 405)
    finally:
        proxy.kill()
        api.kill()


if __name__ == "__main__":
    main()
