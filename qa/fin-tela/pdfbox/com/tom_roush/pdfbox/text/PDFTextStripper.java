package com.tom_roush.pdfbox.text;
public class PDFTextStripper {
    private final org.apache.pdfbox.util.PDFTextStripper real;
    public PDFTextStripper() throws java.io.IOException { real = new org.apache.pdfbox.util.PDFTextStripper(); }
    public void setSortByPosition(boolean b) { real.setSortByPosition(b); }
    public void setStartPage(int p) { real.setStartPage(p); }
    public void setEndPage(int p) { real.setEndPage(p); }
    public String getText(com.tom_roush.pdfbox.pdmodel.PDDocument d) throws java.io.IOException { return real.getText(d.real); }
}
