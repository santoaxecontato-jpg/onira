package com.aiuniverse.nexus;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Free models write an order in many shapes: JSON, a function call, a tag, the notation of the guide. All of them mean the same thing here. */
final class ToolCall {
    final String tool; final JSONObject args;
    private ToolCall(String t, JSONObject a) { tool = t; args = a; }

    /** name, then the argument a lone value belongs to. */
    private static final String[][] KNOWN = {{"painel","nome"},{"abrir_app","nome"},{"fechar_app","nome"},{"listar_apps"},{"instalar_app","nome"},{"app_aprender","nome"},{"app_saber","nome"},{"tocar_centro"},{"desinstalar_app","nome"},{"abrir_link","url"},{"pesquisar_web","consulta"},{"ler_pagina","url"},{"clima","cidade"},{"ler_tela"},{"tocar","id"},{"digitar"},{"rolar","direcao"},{"tecla","nome"},{"esperar","segundos"},
        {"listar_arquivos","pasta"},{"buscar_arquivos","nome"},{"ler_arquivo","caminho"},{"escrever_arquivo"},{"mover_arquivo"},{"excluir_arquivo","caminho"},{"abrir_arquivo","caminho"},{"reproduzir_video","nome"},{"agenda_listar"},{"agenda_criar"},{"alarme","hora"},{"temporizador","minutos"},{"volume","nivel"},{"midia","acao"},{"hora"},{"ler_painel"},{"relatorio_dia"},{"diario_tablet"},{"dicas","sobre"},{"vitrine","tipo"},{"lembrar","texto"},{"tarefa_criar","titulo"},{"agendar"},
        {"claude_app","pergunta"},{"claude_missao","texto"},{"claude_status"},{"criar_imagem","descricao"},{"criar_video","descricao"},{"analisar_arquivo"},{"analisar_youtube"},{"conselho","pergunta"},{"corrigir_palavra"}};
    private static final Set<String> NAMES = new HashSet<>(); private static final String ANY; private static final Pattern CALL;
    static { StringBuilder b = new StringBuilder(), under = new StringBuilder(); for (String[] k : KNOWN) { NAMES.add(k[0]); b.append(b.length() == 0 ? "" : "|").append(k[0]); if (k[0].contains("_")) under.append(under.length() == 0 ? "" : "|").append(k[0]); } ANY = "(" + b + ")";
        // Everyday words such as "volume (alto)" are an order only when written as code, at the start of a line or inside print().
        CALL = Pattern.compile("(?:(?:^|[^a-z_\"])(?<u>" + under + ")\\s*|(?:^\\s*|print\\(\\s*|default_api\\.)(?<w>" + b + "))([({])", Pattern.MULTILINE); }
    static boolean known(String t) { return NAMES.contains(t); }
    private static String lone(String t) { for (String[] k : KNOWN) if (k[0].equals(t)) return k.length > 1 ? k[1] : ""; return ""; }
    private static final String[] NAME_KEYS = {"ferramenta","tool","tool_name","name","nome_ferramenta","function","funcao","acao","action","recipient_name"}, ARG_KEYS = {"args","arguments","argumentos","parameters","parametros","params","input","tool_input"};

    /** The order inside a model answer, or null when the answer is only words. */
    static ToolCall parse(String raw) {
        if (raw == null) return null; String s = raw.replaceAll("(?s)<think>.*?</think>", "");
        for (int from = 0; from >= 0 && from < s.length(); ) {
            String j = AgentLogic.extractJson(s.substring(from)); if (j == null) break;
            JSONObject o = object(j); if (o != null) { ToolCall c = from(o, 0); if (c != null) return c; if (o.has("resposta")) return null; }
            int at = s.indexOf(j, from); if (o == null) from = at + 1; else {
                // abrir_app{"nome":"x"}: the name stands right before the braces.
                Matcher m = Pattern.compile("(?:^|[^a-z_])" + ANY + "\\s*:?\\s*$").matcher(s.substring(Math.max(0, at - 60), at)); if (m.find()) return new ToolCall(m.group(1), o);
                from = at + j.length(); }
        }
        // abrir_app(nome="x") · print(default_api.abrir_app(nome='x')) · abrir_app{nome: x}
        Matcher m = CALL.matcher(s);
        while (m.find()) { String t = m.group("u") != null ? m.group("u") : m.group("w"), in = inside(s, m.end() - 1); if (in == null) continue; JSONObject a = pairs(t, in); if (a != null) return new ToolCall(t, a); }
        // <function=abrir_app><parameter=nome>x</parameter></function>
        m = Pattern.compile("<function=" + ANY + ">(.*?)(</function>|$)", Pattern.DOTALL).matcher(s);
        if (m.find()) { JSONObject a = new JSONObject(); Matcher p = Pattern.compile("<parameter=(\\w+)>\\s*(.*?)\\s*</parameter>", Pattern.DOTALL).matcher(m.group(2)); while (p.find()) put(a, p.group(1), p.group(2)); return new ToolCall(m.group(1), a); }
        return null;
    }
    private static ToolCall from(JSONObject o, int depth) {
        for (String k : NAME_KEYS) { Object v = o.opt(k);
            if (v instanceof JSONObject && depth < 3) { ToolCall c = from((JSONObject) v, depth + 1); if (c != null) return c; }
            if (!(v instanceof String)) continue; String t = ((String) v).trim().replaceFirst("^(functions?|default_api|tools?)\\.", "").toLowerCase(java.util.Locale.ROOT); if (!known(t)) { if (k.equals("ferramenta") && t.matches("[a-z_]{3,40}")) return new ToolCall(t, args(o, k)); continue; }
            return new ToolCall(t, args(o, k)); }
        for (String k : new String[]{"tool_calls","tool_uses","calls","function_call","tool_call"}) { Object v = o.opt(k); if (v instanceof JSONArray) v = ((JSONArray) v).opt(0); if (v instanceof JSONObject && depth < 3) { ToolCall c = from((JSONObject) v, depth + 1); if (c != null) return c; } }
        // {"desinstalar_app":{"nome":"x"}} or {"desinstalar_app":"x"}
        if (o.length() == 1) { String k = o.keys().next(); if (known(k)) { Object v = o.opt(k); if (v instanceof JSONObject) return new ToolCall(k, (JSONObject) v); JSONObject a = new JSONObject(); if (!lone(k).isEmpty() && v != null && v != JSONObject.NULL) put(a, lone(k), v); return new ToolCall(k, a); } }
        return null;
    }
    private static JSONObject args(JSONObject o, String nameKey) {
        for (String k : ARG_KEYS) { Object v = o.opt(k); if (v instanceof JSONObject) return (JSONObject) v; if (v instanceof String) { JSONObject x = object((String) v); if (x != null) return x; } }
        JSONObject a = new JSONObject(); for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); if (!k.equals(nameKey) && !Arrays.asList(ARG_KEYS).contains(k) && !k.matches("id|type|resposta")) put(a, k, o.opt(k)); } return a;
    }
    private static String inside(String s, int open) {
        char a = s.charAt(open), b = a == '(' ? ')' : '}'; int depth = 0; char q = 0;
        for (int i = open; i < s.length(); i++) { char c = s.charAt(i); if (q != 0) { if (c == '\\') i++; else if (c == q) q = 0; continue; } if (c == '"' || (c == '\'' && (i == 0 || !Character.isLetter(s.charAt(i - 1))))) q = c; else if (c == a) depth++; else if (c == b && --depth == 0) return s.substring(open + 1, i); }
        return null;
    }
    private static JSONObject pairs(String tool, String in) {
        in = in.trim(); JSONObject a = new JSONObject(); if (in.isEmpty()) return a; JSONObject whole = object(in.startsWith("{") ? in : "{" + in + "}"); if (whole != null && whole.length() > 0 && in.contains("\"") && in.contains(":")) return whole;
        Matcher m = Pattern.compile("\"?(\\w+)\"?\\s*[=:]\\s*(\"((?:\\\\.|[^\"\\\\])*)\"|'((?:\\\\.|[^'\\\\])*)'|[^,]+)").matcher(in); boolean any = false;
        while (m.find()) { String v = m.group(3) != null ? m.group(3) : m.group(4) != null ? m.group(4) : m.group(2).trim(); put(a, m.group(1), v.replace("\\\"", "\"").replace("\\'", "'").replace("\\n", "\n")); any = true; }
        if (any) return a; String k = lone(tool); if (k.isEmpty()) return null; if (in.equals(k) || in.matches("[a-z]+(,[a-z?]+)+")) return null; // the notation of the guide itself, not an order
        put(a, k, in.replaceAll("^[\"']|[\"']$", "")); return a;
    }
    private static JSONObject object(String j) { try { return new JSONObject(j); } catch (Exception e) { return null; } }
    private static void put(JSONObject o, String k, Object v) { try { o.put(k, v); } catch (Exception ignored) {} }

    /** The words for the person. Empty when the answer is code or an order that could not be understood: that is never shown nor read aloud. */
    static String words(String raw) {
        if (raw == null) return ""; String s = raw.replaceAll("(?s)<think>.*?</think>", "").trim(); JSONObject o = object(AgentLogic.extractJson(s) == null ? "" : AgentLogic.extractJson(s));
        if (o != null) for (String k : new String[]{"resposta","response","answer","texto","mensagem","message"}) if (o.opt(k) instanceof String && !o.optString(k).trim().isEmpty() && (k.equals("resposta") || s.startsWith("{") || s.startsWith("```"))) return o.optString(k).trim();
        if (looksLikeOrder(s)) return ""; return s;
    }
    static boolean looksLikeOrder(String s) {
        String t = s.trim(); return t.startsWith("{") || t.matches("(?s)^```(json|tool_code|python)?\\s*[\\[{p].*") || t.contains("tool_code") || t.contains("default_api") || t.contains("<tool_call") || t.contains("<function=") || CALL.matcher(t).find() || t.contains("\"ferramenta\"");
    }
}
