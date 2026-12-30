package com.aiuniverse.nexus.core.business;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Arithmetic over named data: + - * / and parentheses. Written by us or suggested by a teacher, it can only calculate; it is never code. */
public final class Formula {
    private final String s; private int i; private final Node root; private final Set<String> names = new LinkedHashSet<>(); private int nodes;
    private static final class Node { char op; double v; String name; Node a, b; }
    public Formula(String text) { s = text == null ? "" : text; if (s.length() > 400) throw new IllegalArgumentException("fórmula longa demais"); root = sum(0); skip(); if (i < s.length()) throw new IllegalArgumentException("sinal inesperado: " + s.charAt(i)); }
    private void skip() { while (i < s.length() && s.charAt(i) == ' ') i++; }
    private Node node(char op, Node a, Node b) { if (++nodes > 80) throw new IllegalArgumentException("fórmula grande demais"); Node n = new Node(); n.op = op; n.a = a; n.b = b; return n; }
    private Node sum(int d) { Node a = product(d); for (;;) { skip(); if (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) { char o = s.charAt(i++); a = node(o, a, product(d)); } else return a; } }
    private Node product(int d) { Node a = atom(d); for (;;) { skip(); if (i < s.length() && (s.charAt(i) == '*' || s.charAt(i) == '/')) { char o = s.charAt(i++); a = node(o, a, atom(d)); } else return a; } }
    private Node atom(int d) {
        skip(); if (i >= s.length() || d > 20) throw new IllegalArgumentException("fórmula incompleta"); char c = s.charAt(i);
        if (c == '(') { i++; Node n = sum(d + 1); skip(); if (i >= s.length() || s.charAt(i++) != ')') throw new IllegalArgumentException("falta fechar parêntese"); return n; }
        int a = i; if (Character.isDigit(c)) { while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++; Node n = node('n', null, null); n.v = Double.parseDouble(s.substring(a, i)); return n; }
        while (i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_')) i++; if (a == i) throw new IllegalArgumentException("sinal inesperado: " + c); Node n = node('v', null, null); n.name = s.substring(a, i); names.add(n.name); return n;
    }
    public Set<String> names() { return names; }
    /** NaN when a denominator is zero: the caller says "não dá para calcular" instead of showing an absurd number. */
    public double value(Map<String,Double> in) { return eval(root, in); }
    private static double eval(Node n, Map<String,Double> in) { switch (n.op) { case 'n': return n.v; case 'v': { Double d = in.get(n.name); return d == null ? Double.NaN : d; } default: double a = eval(n.a, in), b = eval(n.b, in); return n.op == '+' ? a + b : n.op == '-' ? a - b : n.op == '*' ? a * b : Math.abs(b) < 1e-9 ? Double.NaN : a / b; } }
    /** Power of money in the result. Adding money to a count is an error, and catches most wrong formulas. */
    public int money(Function<String,Boolean> isMoney) { return dim(root, isMoney); }
    private static int dim(Node n, Function<String,Boolean> m) { switch (n.op) { case 'n': return 0; case 'v': return m.apply(n.name) ? 1 : 0; case '*': return dim(n.a, m) + dim(n.b, m); case '/': return dim(n.a, m) - dim(n.b, m); default: int a = dim(n.a, m), b = dim(n.b, m); if (a != b && n.a.op != 'n' && n.b.op != 'n') throw new IllegalArgumentException("soma dinheiro com outra unidade"); return Math.max(a, b); } }
    @Override public String toString() { return s; }
}
