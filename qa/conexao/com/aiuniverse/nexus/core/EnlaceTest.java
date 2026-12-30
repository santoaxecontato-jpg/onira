package com.aiuniverse.nexus.core;
import com.aiuniverse.nexus.core.Enlace.Estado;
import com.aiuniverse.nexus.core.Enlace.Falha;
import java.util.*;
/** Rules of the link with the PC, with a simulated clock. */
public final class EnlaceTest {
    static int n; static void ok(boolean c, String m) { n++; if (!c) throw new AssertionError(m); }
    static Enlace novo() { Enlace e = new Enlace(new Random(7)); e.pareado(true, 0); return e; }
    public static void main(String[] a) {
        Enlace e = new Enlace(new Random(1)); ok(e.estado() == Estado.SEM_PAR && e.espera(0) == 0, "sem par não faz nada"); ok(!e.falhou(Falha.RECUSOU, 1) && !e.ok(1), "sem par ignora respostas atrasadas");
        // each cause has its own name, and tells what to do
        Object[][] casos = {{Falha.RECUSOU, Estado.INTERROMPIDO}, {Falha.SEM_RESPOSTA, Estado.INDISPONIVEL}, {Falha.SEM_ROTA, Estado.INDISPONIVEL}, {Falha.OUTRA_CHAVE, Estado.AUTENTICACAO}, {Falha.NAO_PAREADO, Estado.AUTENTICACAO}, {Falha.EXPIRADO, Estado.AUTENTICACAO}, {Falha.DATA, Estado.AUTENTICACAO}, {Falha.SEM_REDE, Estado.SEM_REDE}, {Falha.CAIU, Estado.INTERROMPIDO}, {Falha.OUTRO_ENDERECO, Estado.RECONECTANDO}};
        Set<String> textos = new HashSet<>(); for (Object[] c : casos) { e = novo(); e.falhou((Falha) c[0], 1); ok(e.estado() == c[1], c[0] + " → " + e.estado()); textos.add(e.frase()); if (e.estado() != Estado.RECONECTANDO) ok(!e.fazer().isEmpty(), c[0] + " sem orientação"); } ok(textos.size() == casos.length, "duas causas com a mesma mensagem: " + textos);
        ok(!e.fazer().contains("Pare") && novo().estado() == Estado.RECONECTANDO, "não manda parear à toa");
        // a hiccup is not a disaster; the second failure gets its name; an answer cleans everything
        e = novo(); ok(e.ok(10) && e.estado() == Estado.CONECTADO && !e.ok(20), "conectado avisa uma vez"); e.falhou(Falha.SEM_RESPOSTA, 30); ok(e.estado() == Estado.RECONECTANDO, "primeira queda"); e.falhou(Falha.SEM_RESPOSTA, 40); ok(e.estado() == Estado.INDISPONIVEL && e.visto() == 20, "segunda queda"); e.ok(50); ok(e.falhas() == 0, "zera");
        e.falhou(Falha.NAO_PAREADO, 60); ok(e.estado() == Estado.AUTENTICACAO && e.espera(0) == 15 * Enlace.MINUTO, "pareamento recusado não fica insistindo"); e.falhou(Falha.ESPERE, 70); ok(e.estado() == Estado.AUTENTICACAO, "a espera não esconde o motivo");
        // the wait grows, has a ceiling and is not the same for everyone
        e = novo(); long antes = 0; Set<Long> v = new HashSet<>(); for (int i = 1; i <= 20; i++) { e.falhou(Falha.SEM_RESPOSTA, i); long w = e.espera(0), teto = Math.min(5 * Enlace.MINUTO, 2000L << Math.min(12, i - 1)); ok(w >= teto / 2 && w <= teto, i + " → " + w); if (i > 8) v.add(w); if (i < 8) { ok(w > antes / 2, "cresce"); antes = w; } } ok(v.size() > 8, "sem acaso na espera");
        // searching: never on the first failure, never in a row, less and less often in a day with the PC off
        e = novo(); e.falhou(Falha.SEM_RESPOSTA, 0); ok(!e.procurar(0), "não procura na primeira"); int buscas = 0; long t = 0; List<Long> quando = new ArrayList<>(); while (t < 24 * 60 * Enlace.MINUTO) { e.falhou(Falha.SEM_RESPOSTA, t); if (e.procurar(t)) { buscas++; quando.add(t); ok(!e.procurar(t), "duas seguidas"); } t += e.espera(0); } ok(buscas >= 20 && buscas <= 28, "buscas em um dia: " + buscas); ok(quando.get(0) == 0 && quando.get(1) >= 5 * Enlace.MINUTO, "" + quando);
        e = novo(); e.falhou(Falha.NAO_PAREADO, 0); e.falhou(Falha.NAO_PAREADO, 1); ok(!e.procurar(1), "PC certo que recusa não é motivo para procurar");
        // network
        e = novo(); e.ok(1); ok(e.rede(false, 2) && e.estado() == Estado.SEM_REDE && e.espera(0) == 0, "sem rede espera o aviso do Android"); ok(!e.falhou(Falha.SEM_RESPOSTA, 3) && e.estado() == Estado.SEM_REDE, "falha atrasada não troca a causa"); ok(!e.ok(1, 3) && e.estado() == Estado.SEM_REDE, "resposta que já vinha no caminho não ressuscita a rede"); ok(e.rede(true, 4) && e.espera(0) <= 200, "a volta da rede tenta já"); ok(!e.rede(true, 5), "segundo aviso igual não faz nada");
        e = novo(); e.rede(false, 5); ok(e.ok(6, 7) && e.estado() == Estado.CONECTADO, "resposta de um pedido novo prova que há caminho");
        // battery
        e = novo(); e.ok(1); ok(e.espera(0) == 30_000 && e.espera(5 * Enlace.MINUTO) == Enlace.MINUTO && e.espera(Enlace.MINUTO * 60) == 5 * Enlace.MINUTO, "batimento fica raro sem ninguém tocando");
        // where to look
        List<String> l = Enlace.vizinhos("192.168.0.20", "192.168.0.31", false); ok(l.size() == 252 && l.get(0).equals("192.168.0.19") && l.get(1).equals("192.168.0.21") && !l.contains("192.168.0.31") && !l.contains("192.168.0.20") && !l.contains("192.168.0.0") && !l.contains("192.168.0.255"), l.size() + " " + l.subList(0, 3)); ok(new HashSet<>(l).size() == l.size(), "endereço repetido");
        ok(Enlace.vizinhos("192.168.0.20", "10.0.0.5", false).isEmpty(), "rede de outra pessoa não é procurada"); ok(Enlace.vizinhos("192.168.0.20", "192.168.15.5", true).contains("192.168.15.20"), "a pessoa pediu: procura na rede atual"); ok(Enlace.vizinhos("192.168.0.20", "fe80::1", false).isEmpty(), "IPv6");
        for (String s : new String[]{"192.168.0.1", "10.1.2.3", "172.31.0.9"}) ok(Enlace.privado(s), s); for (String s : new String[]{"8.8.8.8", "172.32.0.1", "192.168.0.256", "192.168.0.01", "127.0.0.1", "192.168.0", "a.b.c.d", "169.254.1.1", ""}) ok(!Enlace.privado(s), s);
        // twice
        ok(Enlace.repete("/claude", "summary", false, 1) && Enlace.repete("/claude", "start", true, 2) && Enlace.repete("/action", "", true, 2), "pode"); ok(!Enlace.repete("/claude", "start", true, 1) && !Enlace.repete("/claude", "start", false, 2) && !Enlace.repete("/ask", "", true, 2) && !Enlace.repete("/agent", "", true, 2) && !Enlace.repete("/token", "revogar", true, 2) && !Enlace.repete("/claude", "nova", true, 2), "não pode");
        // Android's own wording, wrapped as it comes
        ok(EnlaceRede.falha(new java.net.ConnectException("Failed to connect to /192.168.0.9:8765").initCause(new java.net.ConnectException("failed to connect: isConnected failed: ECONNREFUSED (Connection refused)"))) == Falha.RECUSOU, "refused"); ok(EnlaceRede.falha(new java.net.ConnectException("x").initCause(new java.net.NoRouteToHostException("isConnected failed: EHOSTUNREACH"))) == Falha.SEM_ROTA, "no route"); ok(EnlaceRede.falha(new java.net.SocketTimeoutException("failed to connect to /192.168.0.9 (port 8765) after 5000ms")) == Falha.SEM_RESPOSTA, "timeout"); ok(EnlaceRede.falha(new java.net.ConnectException("connect failed: ENETUNREACH (Network is unreachable)")) == Falha.SEM_REDE, "enet"); ok(EnlaceRede.falha(new java.net.SocketException("Connection reset")) == Falha.CAIU, "reset");
        System.out.println("PASS regras da conexão: " + n + " verificações");
    }
}
