# Invented statements for PdfTeste: plain, locked with a password, scanned (only a picture). Usage: python3 -I pdfs.py <folder>
import sys, io, datetime, openpyxl
from reportlab.pdfgen import canvas
from reportlab.lib.pdfencrypt import StandardEncryption
from reportlab.lib.utils import ImageReader
from PIL import Image, ImageDraw
out = sys.argv[1]
ROWS = [("02/12/2026", "Pix recebido Fulano Teste", "1.250,90"), ("03/12/2026", "Compra de tecido Fornecedor Ficticio", "-300,50"), ("05/12/2026", "Conta de luz Companhia Exemplo", "-180,00"), ("08/12/2026", "Tarifa", "-12,90")]
def statement(name, encrypt=None, pages=1):
    c = canvas.Canvas(out + "/" + name, encrypt=encrypt)
    for p in range(pages):
        c.drawString(60, 800, "Banco Exemplo - Extrato de conta")
        c.drawString(60, 780, "Data"); c.drawString(160, 780, "Lancamento"); c.drawString(460, 780, "Valor (R$)")
        for i, (d, t, v) in enumerate(ROWS):
            y = 755 - 20 * i
            c.drawString(60, y, d); c.drawString(160, y, t); c.drawRightString(520, y, v)
        c.showPage()
    c.save()
statement("extrato.pdf")
statement("senha.pdf", encrypt=StandardEncryption("abc123", ownerPassword="dono123", strength=128))
statement("muitas.pdf", pages=81)
img = Image.new("RGB", (600, 800), "white"); ImageDraw.Draw(img).text((50, 50), "02/12/2026 Pix 10,00", fill="black")
c = canvas.Canvas(out + "/foto.pdf"); c.drawImage(ImageReader(img), 0, 0, 595, 842); c.showPage(); c.save()
wb = openpyxl.Workbook(); s = wb.active; s.append(["Data", "Descrição", "Valor"])
s.append([datetime.date(2026, 12, 2), "Venda; com ponto e vírgula", 1250.9]); s.append(["03/12/2026", "Compra Exemplo", -300.5]); wb.save(out + "/extrato.xlsx")
