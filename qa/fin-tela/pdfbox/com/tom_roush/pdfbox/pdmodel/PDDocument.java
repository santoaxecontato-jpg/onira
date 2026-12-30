package com.tom_roush.pdfbox.pdmodel;
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.exceptions.CryptographyException;
import org.apache.pdfbox.pdmodel.encryption.StandardDecryptionMaterial;
/** Test stand-in: the calls PdfText makes, answered by Apache PDFBox 1.8. */
public class PDDocument implements java.io.Closeable {
    public final org.apache.pdfbox.pdmodel.PDDocument real;
    private PDDocument(org.apache.pdfbox.pdmodel.PDDocument d) { real = d; }
    public static PDDocument load(byte[] input, String password) throws java.io.IOException {
        org.apache.pdfbox.pdmodel.PDDocument d = org.apache.pdfbox.pdmodel.PDDocument.load(new java.io.ByteArrayInputStream(input));
        if (d.isEncrypted()) try { d.openProtection(new StandardDecryptionMaterial(password)); } catch (CryptographyException | org.apache.pdfbox.pdmodel.encryption.BadSecurityHandlerException e) { d.close(); throw new InvalidPasswordException(); }
        return new PDDocument(d);
    }
    public int getNumberOfPages() { return real.getNumberOfPages(); }
    public void close() throws java.io.IOException { real.close(); }
}
