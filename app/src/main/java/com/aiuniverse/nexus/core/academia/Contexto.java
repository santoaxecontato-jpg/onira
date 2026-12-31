package com.aiuniverse.nexus.core.academia;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** O que a área sabe da empresa no momento do pedido. Testes usam só empresas inventadas. */
public final class Contexto {
    public LocalDate hoje = LocalDate.now();
    /** Dados da empresa ativa: "regime", "faturamento_12m", "atividade", "uf", "funcionarios"... Valores em texto. */
    public final Map<String, String> empresa = new LinkedHashMap<>();
    public String nomeEmpresa = "";

    public static Contexto em(LocalDate hoje) { Contexto c = new Contexto(); c.hoje = hoje; return c; }
    public Contexto com(String chave, String valor) { empresa.put(chave, valor); return this; }
    public String dado(String chave) { String v = empresa.get(chave); return v == null || v.isBlank() ? null : v; }
}
