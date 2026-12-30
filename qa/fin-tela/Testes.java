package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.Store;
import com.aiuniverse.nexus.core.Json;
import com.aiuniverse.nexus.core.fin.Fin;
import java.io.File;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.GeneralSecurityException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

/** The parts of Finanças that do not need a tablet: PDF text, the encrypted files and the reading of the other formats. Invented data. */
public final class Testes {
    private static int n;
    private static void ok(boolean c, String what) { if (!c) throw new AssertionError(what); n++; System.out.println("PASS " + what); }
    private static byte[] bytes(File f) throws Exception { return Files.readAllBytes(f.toPath()); }
    private static FinLink.Wrapper wrapper(final int secret) {
        return new FinLink.Wrapper() {
            public byte[] wrap(byte[] k) { byte[] o = new byte[k.length + 1]; o[0] = (byte) secret; for (int i = 0; i < k.length; i++) o[i + 1] = (byte) (k[i] ^ secret); return o; }
            public byte[] unwrap(byte[] w) throws GeneralSecurityException { if (w[0] != (byte) secret) throw new GeneralSecurityException("outra chave"); byte[] o = new byte[w.length - 1]; for (int i = 0; i < o.length; i++) o[i] = (byte) (w[i + 1] ^ secret); return o; }
        };
    }
    private static Fin fin(Store s) {
        return new Fin(s, new Fin.Port() {
            public LocalDateTime now() { return LocalDateTime.of(2026, 12, 30, 10, 0); }
            public String remind(String t, String d, LocalDate day, LocalTime at) { return "r"; }
            public void forget(String id) {}
            public List<Object> orders(LocalDate a, LocalDate b) { return new ArrayList<>(); }
        });
    }

    public static void main(String[] args) throws Exception {
        File data = new File(args[0]);
        // ---- PDF ----
        PdfText.Result r = PdfText.extract(bytes(new File(data, "extrato.pdf")), "");
        ok(r.ok() && r.text.contains("Pix recebido Fulano Teste") && r.text.contains("1.250,90"), "texto do PDF, linha por linha");
        Map<String,Object> pre = fin(new Store.Ram()).preview("extrato.pdf", r.text);
        ok(Json.list(pre.get("linhas")).size() == 4, "o livro lê as 4 linhas do PDF (" + Json.list(pre.get("linhas")).size() + ")");
        List<Long> values = new ArrayList<>(); for (Object o : Json.list(pre.get("linhas"))) values.add((Json.map(o).get("tipo").equals("saida") ? -1 : 1) * Json.num(Json.map(o).get("valor")));
        ok(values.equals(Arrays.asList(125090L, -30050L, -18000L, -1290L)), "valores e sinais em centavos " + values);
        byte[] locked = bytes(new File(data, "senha.pdf"));
        r = PdfText.extract(locked, ""); ok(!r.ok() && r.password && r.problem.equals("Este PDF tem senha."), "PDF com senha pede a senha");
        r = PdfText.extract(locked, "errada"); ok(r.password && r.problem.startsWith("Senha errada"), "senha errada");
        r = PdfText.extract(locked, "abc123"); ok(r.ok() && r.text.contains("Tarifa"), "senha certa abre");
        r = PdfText.extract(bytes(new File(data, "foto.pdf")), ""); ok(!r.ok() && !r.password && r.problem.equals(PdfText.SCANNED), "PDF escaneado: diz e sugere OFX ou CSV");
        r = PdfText.extract(bytes(new File(data, "muitas.pdf")), ""); ok(!r.ok() && r.problem.contains("80"), "limite de páginas: " + r.problem);
        r = PdfText.extract("%PDF-1.4 lixo".getBytes(StandardCharsets.US_ASCII), ""); ok(!r.ok() && !r.problem.isEmpty(), "arquivo estragado: " + r.problem);
        r = PdfText.extract(new byte[PdfText.MAX_BYTES + 1], ""); ok(!r.ok() && !r.problem.isEmpty(), "limite de tamanho");

        // ---- encrypted files ----
        File dir = new File(data, "financas"); FinLink.Box box = new FinLink.Box(dir, wrapper(7));
        ok(box.read("linhas") == null, "sem arquivo, sem dado");
        for (int i = 1; i <= 10; i++) box.write("linhas", "Fulano Teste versão " + i);
        ok(box.read("linhas").endsWith(" 10") && new FinLink.Box(dir, wrapper(7)).read("linhas").endsWith(" 10"), "grava e reabre");
        ok(!new String(bytes(new File(dir, "linhas")), StandardCharsets.ISO_8859_1).contains("Fulano"), "no disco está cifrado");
        int versions = 0; for (int i = 1; i <= 9; i++) if (new File(dir, "linhas." + i).exists()) versions++;
        ok(versions == 7, "guarda as 7 últimas versões");
        byte[] broken = bytes(new File(dir, "linhas")); broken[broken.length - 1] ^= 1; Files.write(new File(dir, "linhas").toPath(), broken);
        ok(new FinLink.Box(dir, wrapper(7)).read("linhas").endsWith(" 9") && new File(dir, "linhas.ruim").exists(), "arquivo estragado volta à versão anterior");
        boolean refused = false; try { new FinLink.Box(dir, wrapper(8)).read("linhas"); } catch (IllegalStateException e) { refused = true; }
        ok(refused && new File(dir, "linhas").exists(), "sem a chave não abre, e nada é apagado");
        refused = false; try { box.write("../fora", "x"); } catch (IllegalArgumentException e) { refused = true; }
        ok(refused, "nome de arquivo não sai da pasta");

        // ---- other formats ----
        String t = FinLink.text("Data;Descrição;Valor\n02/12/2026;Café;-5,00\n".getBytes(Charset.forName("windows-1252")));
        ok(t.contains("Café") && t.contains("Descrição"), "CSV do banco em windows-1252");
        t = FinLink.text(bytes(new File(data, "extrato.xlsx")));
        ok(t.contains("\"Venda; com ponto e vírgula\""), "XLSX vira texto sem quebrar colunas");
        ok(t.startsWith("Data;Descrição;Valor\n02/12/2026;"), "XLSX: data do Excel e acentos");
        List<Object> rows = Json.list(fin(new Store.Ram()).preview("extrato.xlsx", t).get("linhas"));
        ok(rows.size() == 2 && Json.num(Json.map(rows.get(0)).get("valor")) == 125090 && Json.map(rows.get(0)).get("data").equals("2026-12-02"), "XLSX: data e valor certos " + Json.write(rows));
        for (byte[] bad : new byte[][]{new byte[0], {(byte) 0xD0, (byte) 0xCF, 1, 2, 3, 4, 5, 6, 7}, {1, 0, 2, 0}}) { String said = ""; try { FinLink.text(bad); } catch (IllegalArgumentException e) { said = e.getMessage(); } ok(!said.isEmpty(), "recusa com explicação: " + said); }
        System.out.println("FIN_TELA_JAVA_OK " + n);
    }
}
