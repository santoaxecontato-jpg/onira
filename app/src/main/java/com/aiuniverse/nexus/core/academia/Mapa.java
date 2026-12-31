package com.aiuniverse.nexus.core.academia;

import com.aiuniverse.nexus.core.Json;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Mapa de competências para o relatório da manhã: área, casos, acertos e situação. Nada é "dominado" sem passar na prova. */
public final class Mapa {
    public static final String DOMINADO = "dominado", TREINO = "em treino", FORA = "não instalado";
    /** Dominado só no que a prova cobre: pelo menos 10 casos, 3 adversariais, todos os adversariais certos e 90% no total. */
    static final int MINIMO = 10, MINIMO_ADVERSARIAL = 3, TAXA = 90;

    public static final class Linha {
        public String area, nome, situacao; public int casos, acertos, adversariais, adversariaisCertos;
    }
    public final List<Linha> linhas = new ArrayList<>();
    public final List<String> falhas = new ArrayList<>();
    /** Comandos da seção 19 e quantos a área certa responde sozinha, sem cadastro de empresa. */
    public int comandos, comandosNativos;

    public static Mapa de(Academia a, Exame e) {
        Mapa m = new Mapa();
        List<String> ordem = new ArrayList<>(Academia.chaves()), provas = new ArrayList<>(); for (String k : ordem) provas.add(Academia.arquivo(k));
        for (String f : e.casos.keySet()) if (!provas.contains(f)) ordem.add(f);
        for (String k : ordem) {
            Linha l = new Linha(); l.area = k; boolean area = Academia.chaves().contains(k);
            l.nome = area ? Academia.nome(k) : k.equals("exame") ? "Roteamento e limites" : k;
            for (Exame.Caso c : e.casos.getOrDefault(Academia.arquivo(k), new ArrayList<>())) {
                l.casos++; if (c.ok) l.acertos++; if (c.adversarial()) { l.adversariais++; if (c.ok) l.adversariaisCertos++; }
                if (!c.ok && (!area || a.instalada(k))) m.falhas.add(k + " " + c.id + ": " + c.pergunta + " (" + c.motivo + ")");
            }
            l.situacao = area && (!a.instalada(k) || a.falhas.containsKey(k) && a.falhas.get(k).startsWith("não abriu")) ? FORA
                : l.casos >= MINIMO && l.adversariais >= MINIMO_ADVERSARIAL && l.adversariaisCertos == l.adversariais && l.acertos * 100 >= l.casos * TAXA ? DOMINADO : TREINO;
            m.linhas.add(l);
        }
        for (Academia.Comando c : a.comandos()) {
            m.comandos++; Resposta r = a.responder(c.frase, a.contexto.apply(java.time.LocalDate.now()));
            if (r != null && r.area.equals(c.area)) m.comandosNativos++; else m.falhas.add("comando sem resposta própria: " + c.frase);
        }
        for (String x : e.erros) m.falhas.add(x);
        for (Map.Entry<String, String> x : a.falhas.entrySet()) m.falhas.add("área " + x.getKey() + ": " + x.getValue());
        return m;
    }

    public String texto() {
        StringBuilder b = new StringBuilder("MAPA DE COMPETÊNCIAS DA ONIRA\n"); int casos = 0, certos = 0, adv = 0, advCertos = 0;
        for (Linha l : linhas) {
            b.append("- ").append(l.nome).append(": ").append(l.situacao).append("; casos ").append(l.casos);
            if (l.situacao.equals(FORA)) b.append("; não avaliado");
            else { b.append("; acertos ").append(l.acertos).append("; adversariais ").append(l.adversariaisCertos).append('/').append(l.adversariais); casos += l.casos; certos += l.acertos; adv += l.adversariais; advCertos += l.adversariaisCertos; }
            b.append('\n');
        }
        b.append("Avaliado: ").append(certos).append(" de ").append(casos).append(" certos; adversariais ").append(advCertos).append(" de ").append(adv).append(".\n");
        b.append("\"Dominado\" vale só para o que a prova cobre: ").append(MINIMO).append(" casos ou mais, ").append(MINIMO_ADVERSARIAL).append(" adversariais, todos os adversariais certos e ").append(TAXA).append("% no total.\n");
        b.append("Comandos empresariais com resposta da própria área, sem IA: ").append(comandosNativos).append(" de ").append(comandos).append(".\n");
        for (String f : falhas) b.append("Falha: ").append(f).append('\n');
        return b.toString();
    }
    public String json() {
        List<Object> areas = new ArrayList<>();
        for (Linha l : linhas) {
            Map<String, Object> o = new LinkedHashMap<>(); o.put("area", l.area); o.put("nome", l.nome); o.put("situacao", l.situacao); o.put("casos", l.casos);
            boolean fora = l.situacao.equals(FORA); o.put("acertos", fora ? null : l.acertos); o.put("adversariais", l.adversariais); o.put("adversariais_certos", fora ? null : l.adversariaisCertos); areas.add(o);
        }
        Map<String, Object> o = new LinkedHashMap<>(); o.put("areas", areas); o.put("comandos", comandos); o.put("comandos_nativos", comandosNativos); o.put("falhas", new ArrayList<Object>(falhas)); return Json.write(o);
    }
}
