package com.aiuniverse.nexus;

import static com.aiuniverse.nexus.BusinessTest.*;
import com.aiuniverse.nexus.core.business.*;
import java.util.*;

/** Prints the panel of an invented company, to draw and test the screen. */
public class Sample {
    public static void main(String[] x) {
        fresh(); Company a = shop(); z.books.add("Oficina Rastro"); a.entity("calendario", "verao", m("nome", "Verão", "inicio", "2027-01-02", "fim", "2027-01-10", "desconto", 20.0, "produtos", Arrays.asList("p2"), "pecas", Arrays.asList(m("tipo", "banner", "nome", "topo da loja", "status", "ativo", "desconto", 15.0))));
        StringBuilder b = new StringBuilder("Pedido;Data;Status;Total;Canal;SKU;Nome do produto;Quantidade;Preço\n"); Random r = new Random(7); String[][] p = {{"p1", "Vela Azul", "100"}, {"p2", "Kit Banho", "200"}, {"p3", "Incenso", "20"}}; for (int i = 0; i < 160; i++) { String[] q = p[r.nextInt(3)]; int n = 1 + r.nextInt(3); b.append(i).append(';').append(D.minusDays(r.nextInt(64))).append(';').append(i % 17 == 0 ? "Cancelado" : "Pago").append(';').append(n * Integer.parseInt(q[2])).append(';').append(r.nextInt(3) == 0 ? "Instagram" : "Site").append(';').append(q[0]).append(';').append(q[1]).append(';').append(n).append(';').append(q[2]).append('\n'); }
        Intake.orders(a, b.toString(), "exemplo", D); String o = "OFXHEADER:100\n<OFX><CURDEF>BRL<BANKID>1<ACCTID>1<BANKTRANLIST><DTSTART>20261201<DTEND>20270104"; String[][] t = {{"20261210", "-2500", "ALUGUEL LOJA"}, {"20261211", "-640", "CORREIOS"}, {"20261212", "-6000", "PIX ENVIADO FORNECEDOR VELAS"}, {"20261214", "-380", "DAS SIMPLES NACIONAL"}, {"20261215", "-310", "ENEL ENERGIA"}, {"20261216", "-150", "TARIFA PACOTE"}, {"20261218", "-1200", "FACEBK ADS"}, {"20261220", "15900", "MERCADO PAGO LIQUIDACAO"}, {"20261222", "-890", "PIX ENVIADO GRAFICA CENTRO"}, {"20261226", "-95", "BLING"}}; int i = 0; for (String[] q : t) o += "<STMTTRN><DTPOSTED>" + q[0] + "<TRNAMT>" + q[1] + "<FITID>s" + (i++) + "<MEMO>" + q[2] + "</STMTTRN>"; Sheet.open("x.ofx", (o + "</BANKTRANLIST></OFX>").getBytes(java.nio.charset.StandardCharsets.UTF_8), D).save(a, D); Cash.classify(a, a.part("extrato").keySet().stream().filter(k -> String.valueOf(a.part("extrato").get(k)).contains("fornecedor")).findFirst().get(), "mercadoria", D); System.out.print(z.panel("lojaaurora", m("periodo", "30d")));
    }
}
