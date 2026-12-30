package com.aiuniverse.nexus;
import java.util.*;
final class Vault { private final Map<String,String> m = new HashMap<>(); boolean has(String k) { return m.containsKey(k); } String get(String k) { return m.getOrDefault(k, ""); } void put(String k, String v) { if (v.isEmpty()) m.remove(k); else m.put(k, v); } }
