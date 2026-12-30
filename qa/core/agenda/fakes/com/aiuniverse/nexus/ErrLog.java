package com.aiuniverse.nexus;
class ErrLog { static void add(String w, Throwable e) { throw new IllegalStateException(w, e); } }
