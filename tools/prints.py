"""Percorre o app no emulador, confere o que aparece na tela e salva os prints."""
import re, subprocess, sys, time
from pathlib import Path
import xml.etree.ElementTree as ET

APP = "br.com.lumivox.app"
OUT = Path("prints"); OUT.mkdir(exist_ok=True)

def adb(*args, check=True):
    return subprocess.run(["adb", *args], check=check, capture_output=True, timeout=60).stdout

def nodes():
    for _ in range(5):
        raw = adb("exec-out", "uiautomator", "dump", "/dev/tty", check=False).decode("utf-8", "replace")
        if "</hierarchy>" in raw:
            xml = raw[raw.index("<?xml"):raw.index("</hierarchy>") + 12]
            return list(ET.fromstring(xml).iter("node"))
        time.sleep(1)
    raise RuntimeError("tela não lida")

def labels(n): return (n.get("text", ""), n.get("content-desc", ""))

def find(label, part=False):
    for n in nodes():
        if any(label == v or (part and label in v) for v in labels(n)):
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
            if x2 > x1 and y2 > y1: return (x1 + x2) // 2, (y1 + y2) // 2
    return None

def wait(label, part=False, seconds=12):
    end = time.time() + seconds
    while time.time() < end:
        p = find(label, part)
        if p: return p
        time.sleep(0.5)
    shot("falha")
    raise RuntimeError(f"não apareceu: {label}\n" + "\n".join(str(labels(n)) for n in nodes() if any(labels(n))))

def tap(label, part=False):
    x, y = wait(label, part); adb("shell", "input", "tap", str(x), str(y)); time.sleep(1)

def shot(name):
    time.sleep(0.7); (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p"))

def start():
    adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity"); time.sleep(3)

def card(title):
    for _ in range(5):
        if find(f"Abrir {title}"): break
        adb("shell", "input", "swipe", "540", "1700", "540", "1000", "300"); time.sleep(0.7)
    tap(f"Abrir {title}")

def write(text):
    n = next(n for n in nodes() if n.get("class") == "android.widget.EditText")
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2)); time.sleep(1)
    adb("shell", "input", "text", text.replace(" ", "%s")); time.sleep(1)

def ok(message): print("OK:", message, flush=True)

def textos():
    start(); shot("01-tela-inicial"); ok("tela inicial")
    card("Ouvir texto"); write("Lista de compras: leite e cafe"); tap("SALVAR")
    wait("Texto salvo na biblioteca.", True); shot("02-ouvir-texto-salvo"); ok("texto salvo")
    tap("Voltar ao menu principal")
    card("Braille"); write("Sofia"); wait("Resultado em Braille com 6 celas", True)
    shot("03-braille-sofia"); ok("Braille de Sofia tem 6 celas"); tap("SALVAR")
    adb("shell", "am", "force-stop", APP); start()
    card("Biblioteca"); wait("1. Sofia", True); wait("2. Lista de compras", True)
    shot("04-biblioteca-apos-reabrir"); ok("textos continuam após encerrar o app")
    tap("Apagar texto 1"); wait("DESFAZER APAGAR"); shot("05-biblioteca-apagar")
    tap("DESFAZER APAGAR"); wait("1. Sofia", True); ok("apagar e desfazer")

def pdf_file():
    def page(text): return f"BT /F1 18 Tf 60 750 Td ({text}) Tj ET".encode()
    pages = [page("Pagina um do teste. O Lumivox leu este PDF."), page("Pagina dois do teste.")]
    objs = [b"<</Type/Catalog/Pages 2 0 R>>", b"<</Type/Pages/Kids[4 0 R 6 0 R]/Count 2>>",
            b"<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>"]
    for i, c in enumerate(pages):
        objs.append(b"<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]/Resources<</Font<</F1 3 0 R>>>>/Contents %d 0 R>>" % (5 + 2 * i))
        objs.append(b"<</Length %d>>stream\n" % len(c) + c + b"\nendstream")
    out, pos = b"%PDF-1.4\n", []
    for i, o in enumerate(objs, 1):
        pos.append(len(out)); out += b"%d 0 obj" % i + o + b"endobj\n"
    x = len(out); out += b"xref\n0 %d\n0000000000 65535 f \n" % (len(objs) + 1)
    out += b"".join(b"%010d 00000 n \n" % p for p in pos)
    out += b"trailer<</Size %d/Root 1 0 R>>\nstartxref\n%d\n%%%%EOF" % (len(objs) + 1, x)
    Path("teste.pdf").write_bytes(out)

def pdf():
    pdf_file(); adb("push", "teste.pdf", "/sdcard/Download/teste-lumivox.pdf")
    adb("shell", "content", "call", "--uri", "content://media", "--method", "scan_volume", "--arg", "external_primary", check=False)
    start(); card("Ler PDF"); tap("ESCOLHER PDF"); time.sleep(3)
    if not find("teste-lumivox.pdf"):
        tap("Show roots"); tap("Downloads")
    tap("teste-lumivox.pdf")
    wait("Página 1 de 2", True, 20); wait("O Lumivox leu este PDF", True); shot("06-ler-pdf"); ok("texto do PDF lido, página 1 de 2")
    tap("PRÓXIMA"); wait("Pagina dois do teste", True); shot("07-ler-pdf-pagina-2"); ok("segunda página")

def outros():
    start(); card("Calculadora falada")
    for key in ("1", "2"): tap(key)
    tap("mais"); tap("8"); tap("igual"); wait("20", True)
    shot("08-calculadora"); ok("12 mais 8 deu 20"); tap("Voltar ao menu principal")
    card("Ajuda"); wait("Primeiros passos"); shot("09-ajuda"); ok("Ajuda abre"); tap("Voltar ao menu principal")
    card("Descrever imagem"); wait("ainda não está disponível", True); shot("10-aviso-em-breve"); ok("aviso do cartão")

def visual():
    start(); card("Braille"); write("Lumivox PDF 12,5 e um texto comprido para quebrar a linha em Braille")
    shot("11-braille-comprido"); adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
    adb("shell", "settings", "put", "system", "user_rotation", "1"); time.sleep(3); shot("12-braille-deitado")
    adb("shell", "settings", "put", "system", "user_rotation", "0"); time.sleep(3)
    tap("Voltar ao menu principal"); tap("Abrir configurações de acessibilidade")
    shot("13-ajustes")
    for i in (0, 1):
        n = [n for n in nodes() if n.get("checkable") == "true"][i]
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
        adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2)); time.sleep(1)
    adb("shell", "input", "keyevent", "BACK"); time.sleep(1); shot("14-inicio-contraste-fonte")
    card("Braille"); shot("15-braille-contraste-fonte"); ok("roteiro visual")

adb("install", "-r", "lumivox-release-teste.apk")
adb("shell", "settings", "put", "secure", "show_ime_with_hard_keyboard", "0")
try:
    {"textos": textos, "pdf": pdf, "outros": outros, "visual": visual}[sys.argv[1]]()
finally:
    log = adb("logcat", "-d", "-b", "crash", check=False).decode("utf-8", "replace")
    print("FALHAS DO APP:", log if APP in log else "nenhuma")
