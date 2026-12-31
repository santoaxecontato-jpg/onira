package com.aiuniverse.nexus;

import com.aiuniverse.nexus.core.Anexo;
import com.aiuniverse.nexus.core.Anexo.*;
import java.time.LocalDate;
import java.util.*;

/** What an attached file is, and what the person wants with it. Everything here is invented. */
public final class AnexoTest {
    static int n; static void is(boolean ok, String what) { if (!ok) throw new AssertionError(what); n++; }
    static final LocalDate T = LocalDate.of(2026, 12, 30);
    static int dv(String s) { int sum = 0; boolean two = true; for (int i = s.length() - 1; i >= 0; i--, two = !two) { int x = (s.charAt(i) - '0') * (two ? 2 : 1); sum += x > 9 ? x - 9 : x; } return (10 - sum % 10) % 10; }
    static String bill(int factor, long cents) { String a = "341911234", b = "5678901234", c = "5678901234"; return a.substring(0, 5) + "." + a.substring(5) + dv(a) + " " + b.substring(0, 5) + "." + b.substring(5) + dv(b) + " " + c.substring(0, 5) + "." + c.substring(5) + dv(c) + " 7 " + String.format("%04d%010d", factor, cents); }
    static Facts pdf(String t, int moves) { return Anexo.sort("application/pdf", t, moves, "", T); }
    public static void main(String[] z) {
        // bills: value and date come from the digits, checked by their own verification digits
        int f = (int) (1000 + LocalDate.of(2027, 1, 10).toEpochDay() - LocalDate.of(2025, 2, 22).toEpochDay()); Facts b = pdf("Banco Exemplo\nBeneficiário: Fornecedor de Velas Ltda  CNPJ 00.000.000/0001-00\n" + bill(f, 18990) + "\nVencimento 10/01/2027 Valor do documento R$ 189,90", 0);
        is(b.kind == Kind.BOLETO && b.value == 18990 && LocalDate.of(2027, 1, 10).equals(b.day) && b.typed && b.sure(), b.kind + " " + b.value + " " + b.day); is(b.who.equals("Fornecedor de Velas Ltda"), b.who); is(Anexo.describe(b, 0).equals("Conta de R$ 189,90, vence 10/01"), Anexo.describe(b, 0));
        is(pdf(bill(f, 18990).replace("34191.1", "34291.1"), 0).kind != Kind.BOLETO, "dígito errado não é boleto"); is(pdf(bill(9000, 5000), 0).day.isBefore(LocalDate.of(2023, 1, 1)), "contagem antiga de dias");
        Facts light = pdf("Companhia de Energia\nFatura do mês\nVencimento: 15/01/2027\nTotal a pagar R$ 254,31\nConsumo 210 kWh R$ 198,10", 0); is(light.kind == Kind.BOLETO && light.value == 25431 && light.day.equals(LocalDate.of(2027, 1, 15)), light.kind + " " + light.value);
        String p = "81770000000"; String t48 = ""; String[] g = {"86600000001", "23450000000", "12345678901", "23456789012"}; for (String x : g) t48 += x + dv(x); Facts tax = pdf("Documento\n" + t48, 0); is(tax.kind == Kind.BOLETO && tax.value > 0 && tax.day == null && !tax.sure(), "conta de consumo sem vencimento não é certeza: " + tax.value); is(p.length() == 11, "");
        // receipts
        Facts r = pdf("Comprovante de transferência\nPix realizado\nValor R$ 1.250,00\nData 28/12/2026 14:03\nDestinatário\nNome: Ateliê das Guias\nCPF ***.123.456-**\nID da transação E000", 0); is(r.kind == Kind.COMPROVANTE && r.value == 125000 && r.day.equals(LocalDate.of(2026, 12, 28)) && r.type.equals("saida") && r.who.equals("Ateliê das Guias"), r.kind + " " + r.value + " " + r.who);
        Facts in = Anexo.sort("image/jpeg", "Você recebeu um Pix\nR$ 80,00\n29 de dez 2026\nID da transação E1", 0, "", T); is(in.kind == Kind.COMPROVANTE && in.type.equals("entrada") && in.value == 8000 && in.day.equals(LocalDate.of(2026, 12, 29)), in.kind + " " + in.day);
        Facts nf = Anexo.sort("image/jpeg", "MERCADO EXEMPLO\nCUPOM FISCAL ELETRONICO\nARROZ 25,90\nVELA 4,00\nVALOR TOTAL R$ 29,90\n27/12/2026", 0, "", T); is(nf.kind == Kind.NOTA && nf.value == 2990, nf.kind + " " + nf.value);
        is(pdf("Comprovante com 10,00 e 20,00", 0).kind == Kind.DOCUMENTO, "dois valores sem nome: não adivinha"); is(Anexo.sort("image/jpeg", "Comprovante\nPix agendado\nValor R$ 10,00\n05/01/2030", 0, "", T).day == null, "data no futuro não vale");
        // statements, sheets, others
        is(pdf("Extrato da conta\nSaldo anterior 10,00", 12).kind == Kind.EXTRATO && pdf("Contrato de prestação\nCláusula 1 01/02/2026 10,00", 7).kind == Kind.DOCUMENTO && pdf("Relatório do projeto\n" + "uma frase qualquer do texto\n".repeat(40), 7).kind == Kind.DOCUMENTO && pdf("texto com 01/01/2026 5,00", 1).kind == Kind.DOCUMENTO, "extrato"); is(Anexo.sort("text/csv", "a;b", 0, "vendas", T).kind == Kind.VENDAS && Anexo.sort("text/csv", "x", 3, "extrato", T).kind == Kind.EXTRATO, "planilhas");
        is(Anexo.sort("image/jpeg", "PARE", 0, "", T).kind == Kind.FOTO && Anexo.sort("image/png", "palavra ".repeat(40), 0, "", T).kind == Kind.DOCUMENTO && Anexo.sort("audio/ogg", "", 0, "", T).kind == Kind.AUDIO && Anexo.sort("application/zip", "", 0, "", T).kind == Kind.OUTRO && pdf("Relatório mensal da equipe com vários parágrafos", 0).kind == Kind.DOCUMENTO, "outros");
        // the wish
        String[][] w = {{"", "AUTO"}, {"FOM, olha isso", "AUTO"}, {"segue o extrato", "AUTO"}, {"resolve isso", "AUTO"}, {"lança isso", "AUTO"}, {"sobe isso nas finanças", "FINANCAS"}, {"coloca esse extrato em finanças", "FINANCAS"}, {"registre essa conta", "FINANCAS"}, {"puxa os dados pro financeiro", "FINANCAS"}, {"FOM, anota essa despesa", "FINANCAS"}, {"coloca nas vendas do Santo Axé", "EMPRESAS"}, {"importa os produtos", "EMPRESAS"}, {"guarda essa foto", "GUARDAR"}, {"salve esse arquivo no tablet", "GUARDAR"},
            {"o que é isso", "PERGUNTA"}, {"resuma esse pdf", "PERGUNTA"}, {"quanto eu gastei com salvados", "PERGUNTA"}, {"agende o que está nesse convite", "PERGUNTA"}, {"traduza a placa", "PERGUNTA"}, {"qual o valor da conta e quando vence", "PERGUNTA"}, {"escreva uma legenda para essa foto", "PERGUNTA"}, {"essa vela está boa para vender?", "PERGUNTA"}, {"compare esses dois contratos", "PERGUNTA"}};
        for (String[] x : w) is(Anexo.want(x[0]).name().equals(x[1]), x[0] + " → " + Anexo.want(x[0]));
        is(Anexo.refers("e qual o telefone que está nessa foto?") && Anexo.refers("traduza o documento") && Anexo.refers("quem assina esse contrato"), "continua no anexo"); is(!Anexo.refers("que horas são") && !Anexo.refers("tire uma foto") && !Anexo.refers("abra a planilha de vendas"), "assunto novo");
        is(Anexo.answer("quanto é e quando vence?", b).equals("O valor é R$ 189,90. Vence em 10/01/2027.") && Anexo.answer("pra quem é?", b).contains("Fornecedor de Velas") && Anexo.answer("por que o valor subiu?", b).isEmpty() && Anexo.answer("resuma", b).isEmpty(), "resposta local");
        is(Anexo.delicate(b, "") && Anexo.delicate(new Facts(), "CPF 123.456.789-00") && Anexo.delicate(new Facts(), "Laudo do exame") && !Anexo.delicate(new Facts(), "Convite de aniversário sábado às 15h"), "sensível");
        // a photo of a table
        List<Piece> l = Arrays.asList(new Piece(700, 101, 20, "-45,90"), new Piece(10, 100, 20, "28/12"), new Piece(100, 103, 19, "Mercado Exemplo"), new Piece(10, 140, 20, "29/12"), new Piece(700, 138, 22, "1.200,00"), new Piece(100, 141, 20, "Pix recebido")); is(Anexo.lines(l).equals("28/12   Mercado Exemplo   -45,90\n29/12   Pix recebido   1.200,00\n"), Anexo.lines(l));
        is(Anexo.name("../a:b*c.pdf").equals("arquivo.. a b c.pdf") && !Anexo.name("x".repeat(200) + ".pdf").contains("/") && Anexo.name("x".repeat(200) + ".pdf").endsWith(".pdf") && Anexo.name("").equals("arquivo"), Anexo.name("../a:b*c.pdf")); String big = "a".repeat(9000) + "FIM"; is(Anexo.fit(big, 1000).endsWith("FIM") && Anexo.fit(big, 1000).length() < 1100, "corte");
        System.out.println("PASS anexos: " + n + " verificações");
    }
}
