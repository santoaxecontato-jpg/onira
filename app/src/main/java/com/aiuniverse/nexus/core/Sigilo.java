package com.aiuniverse.nexus.core;

import java.util.regex.Pattern;

/** What must not be written, repeated or handed to a model: keys, one-time codes, documents. Only rules, so it is tested without Android. */
public final class Sigilo {
    private Sigilo() {}
    private static final Pattern KEY = Pattern.compile("(?i)\\b(?:sk|gsk|nvapi|tvly|csk|github_pat|gh[pousr]|xox[abprs]|ya29|GOCSPX)[-_.][-_.A-Za-z0-9]{8,}|\\bAIza[-_A-Za-z0-9]{12,}|\\bey[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]+|ONIRA[12]\\|\\S+|pluggy_sk_\\S+");
    private static final Pattern BEARER = Pattern.compile("(?i)\\b(bearer|basic|x-goog-api-key|authorization|api[_-]?key|token|secret|senha|password|chave)(\"?\\s*[:=]\\s*\"?|\\s+)(?=[^\\s\"]*\\d)[-_.~+/=A-Za-z0-9]{12,}");
    private static final Pattern QUERY = Pattern.compile("(https?://[^\\s?#\"]+)[?#][^\\s\"]*");
    private static final Pattern VALUE = Pattern.compile("(?s)\\bValue .* (of type \\S+ cannot be converted)");
    private static final Pattern PATH = Pattern.compile("/(?:storage/emulated/\\d+|sdcard)/[^\\n|←:]*");
    private static final Pattern MAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+");
    private static final Pattern LONG = Pattern.compile("(?<!\\d)\\+?(?:\\d[ ().\\-/]{0,2}){8,}\\d(?!\\d)");

    /** A line for the error log: what failed stays, keys and content do not. */
    public static String log(String s) {
        if (s == null) return ""; if (s.length() > 20_000) s = s.substring(0, 20_000);
        s = VALUE.matcher(s).replaceAll("Value [conteúdo] $1"); s = PATH.matcher(s).replaceAll("[arquivo] "); s = QUERY.matcher(s).replaceAll("$1?[…]");
        s = s.replaceAll("(/accounts/)[0-9a-fA-F]{32}", "$1[conta]"); s = KEY.matcher(s).replaceAll("[chave]"); s = BEARER.matcher(s).replaceAll("$1 [chave]"); s = MAIL.matcher(s).replaceAll("[e-mail]");
        s = s.replaceAll("\\s+", " ").trim(); return s.length() > 1500 ? s.substring(0, 1500) + "…" : s;
    }
    /** A customer's message before it leaves the tablet: documents, phones, cards and e-mails are not needed to answer it. */
    public static String personal(String s) { return s == null ? "" : LONG.matcher(MAIL.matcher(KEY.matcher(s).replaceAll("[chave]")).replaceAll("[e-mail]")).replaceAll("[número]"); }
    private static final Pattern CODE = Pattern.compile("\\b(?:codigo|code|otp|senha|password|token|pin|verificacao|verification|autenticacao)\\b"), DIGITS = Pattern.compile("(?<!\\d)\\d{3}[ -]?\\d{1,5}(?!\\d)");
    /** A one-time code or password in the text. */
    public static boolean code(String s) { return s != null && CODE.matcher(Text.key(s)).find() && DIGITS.matcher(s).find(); }

    private static final Pattern FILE = Pattern.compile("(?i)(?:.*pareamento.*\\.json|pair-private.*\\.json|\\.env.*|id_(?:rsa|dsa|ecdsa|ed25519)|.*\\.(?:pem|key|p12|pfx|jks|keystore|kdbx|ovpn)|.*(?:assinatura|credenciais?|credentials|senhas?|passwords?)\\b.*\\.(?:txt|json|csv|md))(?: ?\\(\\d+\\))?");
    /** A file whose whole reason is to hold a key. It is not read to a model, not even when asked. */
    public static boolean secretFile(String name) { return name != null && FILE.matcher(name.trim()).matches(); }
    /** The same, by what is inside: a private key or the pairing of the computer. */
    public static boolean secretContent(String text) { return text != null && (text.contains("PRIVATE KEY-----") || text.contains("\"token\"") && text.contains("\"fingerprint\"")); }
}
