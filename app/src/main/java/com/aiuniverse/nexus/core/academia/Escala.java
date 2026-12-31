package com.aiuniverse.nexus.core.academia;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Simulador de escalas. Conta pura, sem IA: monta um ciclo que se repete e confere os limites da data de referência.
 * Só simula: não grava nem aplica escala.
 * Limites: CF art. 7º XIII e XV (EC 141/2026, arts. 1º, 6º e 10), CLT arts. 59-A, 66, 67 e 71, Portaria MTE 2.041/2026 arts. 4º e 5º.
 */
public final class Escala {
    private Escala() {}

    static final LocalDate FASE_42 = LocalDate.of(2026, 12, 16), FASE_40 = LocalDate.of(2027, 12, 16);
    private static final String[] DIA = {"seg", "ter", "qua", "qui", "sex", "sáb", "dom"};
    private static final int MAX_PESSOAS = 60;

    /** Limites gerais da data. Categoria, contrato e norma coletiva podem mudar. */
    public static final class Limites {
        public final int semanaMin, folgas;
        private Limites(int horas, int folgas) { this.semanaMin = horas * 60; this.folgas = folgas; }
        public static Limites em(LocalDate d) {
            if (d.isBefore(FASE_42)) return new Limites(44, 1);
            return d.isBefore(FASE_40) ? new Limites(42, 2) : new Limites(40, 2);
        }
    }

    /** Pedido de simulação. Minutos contados desde a meia-noite. */
    public static final class Pedido {
        /** Ciclo: true é dia trabalhado. 5x2 = 5 true e 2 false. */
        public boolean[] ciclo;
        public String nome = "";
        /** Permanência no local (com intervalo) e intervalo, em minutos. */
        public int permanencia, intervalo = 60, entrada = 9 * 60;
        public int pessoas = 1, minimoPorDia = 0;
        /** Dias em que a empresa abre, segunda=0. */
        public boolean[] abre = {true, true, true, true, true, true, true};
        public boolean comercio;
        public LocalDate data;

        public int liquido() { return permanencia - intervalo; }
    }

    public static final class Resultado {
        /** trabalha[pessoa][dia]; o dia 0 é uma segunda-feira e o conjunto se repete. */
        public boolean[][] trabalha;
        public int maiorSemana, mediaSemana, folgasMin, domingosLivres, semanas, seguidosMax, descanso;
        public int[] cobertura = new int[7];
        /** Ilegal pela regra geral. */
        public final List<String> violacoes = new ArrayList<>();
        /** Depende de acordo, convenção ou exceção. */
        public final List<String> atencoes = new ArrayList<>();
    }

    /** Ciclo NxM: N dias de trabalho, M de folga. */
    public static boolean[] ciclo(int trabalho, int folga) {
        if (trabalho < 1 || folga < 0 || trabalho > 31 || folga > 31) return null;
        boolean[] c = new boolean[trabalho + folga];
        for (int i = 0; i < trabalho; i++) c[i] = true;
        return c;
    }

    /** Jornada líquida padrão: divide o limite semanal pelos dias; nunca passa de 8h24 sozinha. */
    public static int liquidoPadrao(boolean[] ciclo, LocalDate data) {
        int t = 0; for (boolean b : ciclo) if (b) t++;
        double porSemana = 7.0 * t / ciclo.length;
        return (int) Math.min(504, Math.floor(Limites.em(data).semanaMin / porSemana));
    }

    public static Resultado simular(Pedido p) {
        if (p.ciclo == null || p.permanencia <= 0 || p.permanencia > 24 * 60 || p.intervalo < 0 || p.liquido() <= 0 || p.data == null)
            throw new IllegalArgumentException("Escala incompleta");
        Resultado r = new Resultado();
        int n = p.ciclo.length, pessoas = Math.max(1, Math.min(MAX_PESSOAS, p.pessoas));
        boolean semanal = n == 7;
        int dias = semanal ? 12 * 7 : mmc(n, 7) * (mmc(n, 7) < 28 ? 2 : 1);
        r.semanas = dias / 7;
        r.trabalha = new boolean[pessoas][dias];
        if (semanal) semanal(p, r.trabalha);
        else for (int e = 0; e < pessoas; e++) for (int d = 0; d < dias; d++) r.trabalha[e][d] = p.ciclo[Math.floorMod(d + e, n)] && p.abre[d % 7];
        conferir(p, r);
        return r;
    }

    /**
     * Semana de 7 dias: para cada pessoa escolhe as folgas de cada semana, sem passar de 6 dias seguidos, com o domingo em
     * rodízio e tirando primeiro dos dias com mais gente. Na semana do domingo pode dar uma folga a mais, nunca a menos.
     */
    private static void semanal(Pedido p, boolean[][] t) {
        int trab = 0; for (boolean b : p.ciclo) if (b) trab++;
        int semanas = t[0].length / 7, pessoas = t.length, fechados = 0;
        for (int d = 0; d < 7; d++) if (!p.abre[d]) fechados |= 1 << d;
        // dias fechados já são folga; se a escala dá menos folgas que os dias fechados, valem os dias fechados
        int folgas = Math.max(7 - trab, Integer.bitCount(fechados));
        int rodizio = p.comercio ? 3 : 4;
        int[][] presentes = new int[semanas][7];
        for (int[] s : presentes) for (int d = 0; d < 7; d++) s[d] = p.abre[d] ? pessoas : 0;
        for (int e = 0; e < pessoas; e++) {
            int melhorCusto = Integer.MAX_VALUE;
            int[] melhor = null;
            // o conjunto se repete: a sequência que entra na 1ª semana tem de ser a que sai da última
            for (int inicio = 0; inicio <= 6; inicio++) {
                int[] custo = new int[15];
                int[][] veio = new int[semanas][15], mascara = new int[semanas][15];
                java.util.Arrays.fill(custo, Integer.MAX_VALUE);
                custo[inicio] = 0;
                for (int w = 0; w < semanas; w++) {
                    int[] novo = new int[15];
                    java.util.Arrays.fill(novo, Integer.MAX_VALUE);
                    boolean domingo = p.abre[6] && folgas > 0 && (w + e) % rodizio == 0;
                    for (int m = 0; m < 128; m++) {
                        if ((m & fechados) != fechados) continue;
                        int k = Integer.bitCount(m);
                        boolean temDom = (m & 64) != 0;
                        if (k != folgas && !(domingo && temDom && k == folgas + 1)) continue;
                        int base = (k - folgas) * 20 + (domingo && !temDom ? 500 : 0);
                        for (int d = 0; d < 7; d++) if ((m & 1 << d) != 0 && p.abre[d]) {
                            base += (pessoas - presentes[w][d]) * 30 + (presentes[w][d] <= Math.max(1, p.minimoPorDia) ? 400 : 0);
                            if (d == 6 && !domingo) base += 1;
                        }
                        base = base * 8 + Math.floorMod(Integer.numberOfTrailingZeros(m | 128) - e - w, 7);
                        for (int s = 0; s < 15; s++) {
                            if (custo[s] == Integer.MAX_VALUE) continue;
                            int seguidos = s, pena = 0;
                            for (int d = 0; d < 7; d++) {
                                seguidos = (m & 1 << d) != 0 ? 0 : Math.min(14, seguidos + 1);
                                if (seguidos == 7) pena += 8000;
                            }
                            int c = custo[s] + base + pena;
                            if (c < novo[seguidos]) { novo[seguidos] = c; veio[w][seguidos] = s; mascara[w][seguidos] = m; }
                        }
                    }
                    custo = novo;
                }
                if (custo[inicio] < melhorCusto) {
                    melhorCusto = custo[inicio];
                    melhor = new int[semanas];
                    for (int w = semanas - 1, s = inicio; w >= 0; w--) { melhor[w] = mascara[w][s]; s = veio[w][s]; }
                }
            }
            for (int w = 0; w < semanas; w++) {
                // sem sequência que feche o ciclo (ex.: nenhuma folga), a pessoa trabalha todos os dias abertos
                int m = melhor == null ? fechados : melhor[w];
                for (int d = 0; d < 7; d++) {
                    t[e][w * 7 + d] = (m & 1 << d) == 0;
                    if ((m & 1 << d) != 0 && p.abre[d]) presentes[w][d]--;
                }
            }
        }
    }

    private static void conferir(Pedido p, Resultado r) {
        Limites lim = Limites.em(p.data);
        Set<String> viola = new LinkedHashSet<>(), atencao = new LinkedHashSet<>();
        int dias = r.trabalha[0].length, semanas = dias / 7, liquido = p.liquido();
        boolean dozePor36 = p.ciclo.length == 2 && p.ciclo[0] && !p.ciclo[1] && p.permanencia == 12 * 60;
        r.folgasMin = 7; r.domingosLivres = semanas; r.descanso = Integer.MAX_VALUE;
        long total = 0;
        for (boolean[] e : r.trabalha) {
            int domingos = 0, soma = 0;
            for (int w = 0; w < semanas; w++) {
                int t = 0; for (int d = 0; d < 7; d++) if (e[w * 7 + d]) t++;
                r.maiorSemana = Math.max(r.maiorSemana, t * liquido);
                r.folgasMin = Math.min(r.folgasMin, 7 - t);
                if (!e[w * 7 + 6]) domingos++;
                soma += t * liquido;
            }
            total += soma;
            r.domingosLivres = Math.min(r.domingosLivres, domingos);
            int seguidos = 0, maior = 0;
            for (int d = 0; d < dias * 2; d++) { seguidos = e[d % dias] ? seguidos + 1 : 0; maior = Math.max(maior, seguidos); }
            r.seguidosMax = Math.max(r.seguidosMax, Math.min(maior, dias));
            for (int d = 0; d < dias; d++) if (e[d] && e[(d + 1) % dias]) r.descanso = Math.min(r.descanso, 24 * 60 - p.permanencia);
        }
        r.mediaSemana = (int) (total / ((long) semanas * r.trabalha.length));
        if (r.descanso == Integer.MAX_VALUE) r.descanso = 48 * 60 - p.permanencia;
        for (int d = 0; d < 7; d++) {
            int menor = Integer.MAX_VALUE;
            for (int w = 0; w < semanas; w++) { int c = 0; for (boolean[] e : r.trabalha) if (e[w * 7 + d]) c++; menor = Math.min(menor, c); }
            r.cobertura[d] = menor;
            if (p.abre[d] && p.minimoPorDia > 0 && menor < p.minimoPorDia) atencao.add("Cobertura: " + DIA[d] + " fica com " + menor + ", abaixo do mínimo de " + p.minimoPorDia + ".");
            else if (p.abre[d] && menor == 0) atencao.add("Cobertura: há " + DIA[d] + " sem ninguém.");
        }

        if (r.seguidosMax >= 7) viola.add("Trabalha " + (r.seguidosMax >= dias ? "todos os dias" : r.seguidosMax + " dias seguidos") + " sem repouso semanal (CF art. 7º XV; CLT art. 67).");
        if (dozePor36) {
            atencao.add("12x36 exige acordo individual escrito ou norma coletiva (CLT art. 59-A).");
            if (r.mediaSemana > lim.semanaMin) atencao.add("Média de " + h(r.mediaSemana) + " por semana passa de " + h(lim.semanaMin) + ": compensar ou pagar hora extra (Decreto 13.173/2026, art. 3º).");
        } else {
            if (r.maiorSemana > lim.semanaMin) viola.add("Semana de " + h(r.maiorSemana) + " passa do limite de " + h(lim.semanaMin) + ".");
            if (liquido > 10 * 60) viola.add("Jornada de " + h(liquido) + " por dia passa de 10h (8h mais 2h extras, CLT art. 59).");
            else if (liquido > 504 || liquido > 480 && !p.data.isBefore(FASE_40)) atencao.add("Jornada de " + h(liquido) + " por dia passa de 8h: só com compensação em acordo ou convenção, ou como hora extra.");
            else if (liquido > 480) atencao.add("Acima de 8h por dia até 8h24: na fase de 42h vale para 5 dias iguais, sem norma coletiva em contrário.");
            if (r.folgasMin < lim.folgas) {
                String f = "Há semana com " + r.folgasMin + " folga(s); a regra pede " + lim.folgas + ".";
                // Portaria MTE 2.041, art. 4º §§3º e 4º: média só com norma coletiva
                if (lim.folgas == 2 && r.seguidosMax <= 6 && r.folgasMin == 1 && !semanaFixa(p)) atencao.add(f + " Só vale com média mensal em convenção ou acordo coletivo.");
                else viola.add(f);
            }
        }
        if (r.descanso < 11 * 60) viola.add("Descanso entre jornadas de " + h(r.descanso) + ", menor que 11h (CLT art. 66).");
        if (liquido > 360 && p.intervalo < 60) viola.add("Intervalo de " + p.intervalo + " min: jornada acima de 6h pede de 1h a 2h (CLT art. 71), salvo redução por norma coletiva.");
        else if (liquido > 240 && liquido <= 360 && p.intervalo < 15) viola.add("Jornada de 4h a 6h pede 15 min de intervalo (CLT art. 71).");
        if (p.intervalo > 120) atencao.add("Intervalo acima de 2h precisa de acordo escrito ou norma coletiva (CLT art. 71).");
        boolean abreDomingo = p.abre[6];
        if (abreDomingo) {
            int cada = p.comercio ? 3 : 4, precisa = semanas / cada;
            if (r.domingosLivres < precisa) {
                String d = "Domingo de folga: " + r.domingosLivres + " em " + semanas + " semanas; a regra é 1 a cada " + cada + (p.comercio ? " no comércio." : ", de preferência.");
                if (p.comercio) viola.add(d); else atencao.add(d);
            }
            atencao.add("Mulheres em escala de domingo têm revezamento quinzenal (CLT art. 386).");
        }
        int fim = p.entrada + p.permanencia;
        if (fim > 22 * 60 || p.entrada < 5 * 60) atencao.add("Há trabalho noturno (22h às 5h): adicional mínimo de 20% e hora de 52min30s (CLT art. 73).");
        r.violacoes.addAll(viola); r.atencoes.addAll(atencao);
    }

    private static boolean semanaFixa(Pedido p) { return p.ciclo.length == 7; }

    /** Pessoas mínimas para ter "minimo" presentes em cada dia aberto, por turno. */
    public static int pessoasNecessarias(int minimo, int diasAbertos, boolean[] ciclo) {
        if (minimo <= 0 || diasAbertos <= 0) return 0;
        int t = 0; for (boolean b : ciclo) if (b) t++;
        double porSemana = 7.0 * t / ciclo.length;
        return (int) Math.max(minimo, Math.ceil(minimo * diasAbertos / porSemana - 1e-9));
    }

    /** Texto curto da simulação: horas, folgas, a primeira semana e os alertas. */
    public static String resumo(Pedido p, Resultado r) {
        StringBuilder b = new StringBuilder("Escala " + p.nome + ": " + h(p.liquido()) + " por dia (" + relogio(p.entrada) + " às " + relogio(p.entrada + p.permanencia) + ", intervalo de " + p.intervalo + " min). ");
        b.append("Maior semana ").append(h(r.maiorSemana)).append(", média ").append(h(r.mediaSemana)).append(". Folgas: no mínimo ").append(r.folgasMin).append(" por semana.");
        if (p.abre[6]) b.append(" Domingos livres: ").append(r.domingosLivres).append(" em ").append(r.semanas).append(" semanas.");
        if (r.trabalha.length > 1) {
            b.append("\nFolgas na 1ª semana (as outras mudam com o rodízio):");
            for (int e = 0; e < Math.min(8, r.trabalha.length); e++) {
                List<String> f = new ArrayList<>();
                for (int d = 0; d < 7; d++) if (!r.trabalha[e][d] && p.abre[d]) f.add(DIA[d]);
                b.append("\nPessoa ").append(e + 1).append(": ").append(f.isEmpty() ? "nenhuma nos dias abertos" : String.join(" e ", f));
            }
            if (r.trabalha.length > 8) b.append("\n(mostrando 8 de ").append(r.trabalha.length).append(")");
            b.append("\nPresentes por dia, no pior caso:");
            for (int d = 0; d < 7; d++) if (p.abre[d]) b.append(' ').append(DIA[d]).append('=').append(r.cobertura[d]);
        }
        for (String v : r.violacoes) b.append("\nVIOLA: ").append(v);
        for (String a : r.atencoes) b.append("\nATENÇÃO: ").append(a);
        if (r.violacoes.isEmpty()) b.append("\nNão achei violação dos limites gerais conferidos; categoria e convenção podem exigir mais.");
        return b.toString();
    }

    static String h(int min) { return min % 60 == 0 ? (min / 60) + "h" : String.format(Locale.ROOT, "%dh%02d", min / 60, min % 60); }
    private static String relogio(int min) { return h(Math.floorMod(min, 24 * 60)); }
    private static int mmc(int a, int b) { int x = a, y = b; while (y != 0) { int t = x % y; x = y; y = t; } return a / x * b; }
    static int indice(DayOfWeek d) { return d.getValue() - 1; }
}
