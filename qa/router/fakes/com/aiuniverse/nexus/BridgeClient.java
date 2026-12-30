package com.aiuniverse.nexus;
final class BridgeClient { static byte[] readLimited(java.io.InputStream in, int limit) throws java.io.IOException { byte[] b = in.readNBytes(limit + 1); if (b.length > limit) throw new java.io.IOException("Input too large"); return b; } }
