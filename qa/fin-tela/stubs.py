# Makes up, only for compiling on a computer, what the Android build generates or brings: R and the Vosk classes. Usage: python3 -I stubs.py <app sources> <out>
import sys, re, pathlib
src, out = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2])
names = {}
for f in src.rglob('*.java'):
    for kind, name in re.findall(r'(?<![\w.])R\.([a-z]+)\.(\w+)', f.read_text(encoding='utf-8', errors='replace')):
        if name.startswith('stat_') or name.startswith('ic_menu'): continue
        names.setdefault(kind, set()).add(name)
(out / 'com/aiuniverse/nexus').mkdir(parents=True)
body = ''.join(' static final class %s { %s }' % (k, ' '.join('static final int %s = 0;' % n for n in sorted(v))) for k, v in names.items())
(out / 'com/aiuniverse/nexus/R.java').write_text('package com.aiuniverse.nexus; final class R {%s }\n' % body)
(out / 'org/vosk').mkdir(parents=True)
(out / 'org/vosk/Model.java').write_text('package org.vosk; public class Model implements AutoCloseable { public Model(String p) throws java.io.IOException {} public void close() {} }\n')
(out / 'org/vosk/Recognizer.java').write_text('package org.vosk; public class Recognizer implements AutoCloseable { public Recognizer(Model m, float r) throws java.io.IOException {} public Recognizer(Model m, float r, String g) throws java.io.IOException {} public void setWords(boolean w) {} public boolean acceptWaveForm(byte[] b, int n) { return false; } public boolean acceptWaveForm(short[] b, int n) { return false; } public String getResult() { return ""; } public String getPartialResult() { return ""; } public String getFinalResult() { return ""; } public void reset() {} public void close() {} }\n')
