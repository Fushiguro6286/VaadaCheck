"""Make the printable sample PDFs from sample-life.txt and sample-bank.txt.

The unit tests read the same .txt files, so the paper and the tests always say the same thing.
Uses Microsoft Edge (already on Windows) in headless mode. Run from anywhere:
    python samples/make_samples.py
Writes samples/*.pdf and copies them to app/src/main/assets/samples/ for "Try a sample".
"""
import html
import pathlib
import shutil
import subprocess
import tempfile

HERE = pathlib.Path(__file__).resolve().parent
ASSETS = HERE.parent / "app" / "src" / "main" / "assets" / "samples"
EDGE = pathlib.Path(r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe")

CSS = """
@page { size: A4; margin: 0; }
* { box-sizing: border-box; }
body { margin: 0; font-family: 'Segoe UI', 'Nirmala UI', sans-serif; color: #1d2430; }
.page { width: 210mm; height: 297mm; padding: 18mm 20mm; position: relative; page-break-after: always; overflow: hidden; }
.page:last-child { page-break-after: auto; }
.watermark { position: absolute; top: 120mm; left: 0; width: 210mm; text-align: center; transform: rotate(-30deg);
             font-size: 110pt; font-weight: 800; color: rgba(0,0,0,0.05); letter-spacing: 8pt; }
.banner { border: 2px solid #1d2430; padding: 3mm 5mm; font-weight: 700; font-size: 13pt; letter-spacing: 1pt; display: inline-block; }
.brand { margin-top: 10mm; font-size: 26pt; font-weight: 700; }
.title { font-size: 18pt; font-weight: 600; margin-top: 2mm; padding-bottom: 4mm; border-bottom: 1.5px solid #1d2430; }
p { font-size: 15pt; line-height: 1.55; margin: 7mm 0 0; }
.hi { font-family: 'Nirmala UI', sans-serif; }
.footer { position: absolute; bottom: 14mm; left: 20mm; right: 20mm; border-top: 1px solid #9aa3b0; padding-top: 3mm;
          font-size: 11pt; color: #4a5260; }
"""


def pages(text):
    out = []
    for raw in text.splitlines():
        line = raw.strip()
        if line.startswith("--- page "):
            out.append([])
        elif line:
            out[-1].append(line)
    return out


def page_html(lines, number, total, brand):
    body = []
    for i, line in enumerate(lines):
        e = html.escape(line)
        hindi = any("\u0900" <= c <= "\u097f" for c in line)
        if i == 0:
            body.append(f'<div class="banner">{e}</div>')
        elif number == 1 and line == brand:
            body.append(f'<div class="brand">{e}</div>')
        elif number == 1 and i == 2:
            body.append(f'<div class="title">{e}</div>')
        else:
            body.append(f'<p class="{"hi" if hindi else ""}">{e}</p>')
    footer = f"{html.escape(brand)} &nbsp;&nbsp; Page {number} of {total}"
    return f'<section class="page"><div class="watermark">SAMPLE</div>{"".join(body)}<div class="footer">{footer}</div></section>'


def make(name, brand):
    text = (HERE / f"{name}.txt").read_text(encoding="utf-8")
    ps = pages(text)
    doc = "".join(page_html(p, i + 1, len(ps), brand) for i, p in enumerate(ps))
    html_text = f'<!DOCTYPE html><html><head><meta charset="utf-8"><style>{CSS}</style></head><body>{doc}</body></html>'
    out_pdf = HERE / f"{name}.pdf"
    with tempfile.TemporaryDirectory() as tmp:
        src = pathlib.Path(tmp) / f"{name}.html"
        src.write_text(html_text, encoding="utf-8")
        subprocess.run(
            [str(EDGE), "--headless=new", "--disable-gpu", "--no-pdf-header-footer",
             f"--user-data-dir={pathlib.Path(tmp) / 'profile'}", f"--print-to-pdf={out_pdf}", src.as_uri()],
            check=True, capture_output=True, timeout=120,
        )
    ASSETS.mkdir(parents=True, exist_ok=True)
    shutil.copy2(out_pdf, ASSETS / out_pdf.name)
    print(f"{out_pdf.name}: {len(ps)} pages, {out_pdf.stat().st_size} bytes")


if __name__ == "__main__":
    make("sample-life", "Sample Life Ltd.")
    make("sample-bank", "Sample Bank")
