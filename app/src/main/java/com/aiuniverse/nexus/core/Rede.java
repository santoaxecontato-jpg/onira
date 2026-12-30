package com.aiuniverse.nexus.core;

/** Which addresses are really on the internet. A page or a feed must not make the tablet call the router, the PC or another device of the house. */
public final class Rede {
    private Rede() {}
    /** @param a the 4 or 16 bytes of the address, as java.net gives them */
    public static boolean open(byte[] a) {
        if (a == null) return false; if (a.length == 4) return v4(a, 0); if (a.length != 16) return false;
        int x = a[0] & 255, y = a[1] & 255; boolean zeros = true; for (int i = 0; i < 10; i++) zeros &= a[i] == 0;
        if (zeros) return (a[10] & 255) == 255 && (a[11] & 255) == 255 && v4(a, 12); // ::, ::1 and the old ::a.b.c.d never; ::ffff:a.b.c.d by its own number
        if (x == 0x20 && y == 0x02) return v4(a, 2); // 6to4 carries an IPv4 inside
        if (x == 0 && y == 0x64 && (a[2] & 255) == 0xff && (a[3] & 255) == 0x9b) { for (int i = 4; i < 12; i++) if (a[i] != 0) return false; return v4(a, 12); } // NAT64 of the operator
        if (x == 0x20 && y == 0x01 && (a[2] == 0 && a[3] == 0 || (a[2] & 255) == 0x0d && (a[3] & 255) == 0xb8)) return false; // Teredo and documentation
        return (x & 0xe0) == 0x20; // 2000::/3 is the only range in use on the internet
    }
    private static boolean v4(byte[] a, int i) {
        int x = a[i] & 255, y = a[i + 1] & 255, z = a[i + 2] & 255;
        return !(x == 0 || x == 10 || x == 127 || x >= 224 || x == 100 && (y & 0xc0) == 64 || x == 169 && y == 254 || x == 172 && (y & 0xf0) == 16 || x == 192 && y == 168
            || x == 192 && y == 0 && (z == 0 || z == 2) || x == 198 && (y & 0xfe) == 18 || x == 198 && y == 51 && z == 100 || x == 203 && y == 0 && z == 113);
    }
}
