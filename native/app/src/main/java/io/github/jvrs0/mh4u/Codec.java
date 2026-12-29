package io.github.jvrs0.mh4u;

import java.math.BigInteger;
import java.util.Arrays;

/** Port dari js/core/save-codec.js (Blowfish + XOR + checksum). */
public final class Codec {
    public static final int SIZE = 81408;
    private static final byte[] KEY = "blowfish key iorajegqmrna4itjeangmb agmwgtobjteowhv9mope".getBytes();
    private static final int[] PI = piWords(18 + 1024);

    public static final class Save {
        public final byte[] data, tail; public final int mode, key;
        Save(byte[] d, byte[] t, int m, int k) { data = d; tail = t; mode = m; key = k; }
    }

    /** null jika bukan save MH4U. */
    public static Save decrypt(byte[] raw) {
        if (raw.length < SIZE) return null;
        Codec bf = new Codec();
        for (int mode = 0; mode < 4; mode++) {
            byte[] d = Arrays.copyOf(raw, SIZE);
            sw32(d); bf.run(d, mode, true); sw32(d);
            int key = u16(d, 2);
            xor(d, key);
            if (u16(d, 0) == 16 && u32(d, 4) == checksum(d))
                return new Save(d, Arrays.copyOfRange(raw, SIZE, raw.length), mode, key);
        }
        return null;
    }

    public static byte[] encrypt(Save s) {
        byte[] o = s.data.clone();
        put(o, 0, 16, 2); put(o, 2, s.key, 2); put(o, 4, checksum(o), 4);
        xor(o, s.key); sw32(o); new Codec().run(o, s.mode, false); sw32(o);
        byte[] full = Arrays.copyOf(o, o.length + s.tail.length);
        System.arraycopy(s.tail, 0, full, o.length, s.tail.length);
        return full;
    }

    /** Untuk tes: bungkus data mentah. */
    static Save of(byte[] data, int mode, int key) { return new Save(data, new byte[0], mode, key); }

    public static int u16(byte[] d, int p) { return (d[p] & 255) | (d[p + 1] & 255) << 8; }
    public static int u32(byte[] d, int p) { return u16(d, p) | u16(d, p + 2) << 16; }
    private static void put(byte[] d, int p, int v, int n) { for (int i = 0; i < n; i++) d[p + i] = (byte) (v >>> 8 * i); }
    private static int checksum(byte[] d) { int s = 0; for (int i = 8; i < d.length; i++) s += d[i] & 255; return s; }

    private final int[] p = Arrays.copyOf(PI, 18);
    private final int[][] s = new int[4][];
    private int left, right;

    private Codec() {
        for (int i = 0; i < 4; i++) s[i] = Arrays.copyOfRange(PI, 18 + 256 * i, 274 + 256 * i);
        for (int i = 0, j = 0; i < 18; i++) {
            int w = 0;
            for (int k = 0; k < 4; k++) { w = w << 8 | (KEY[j] & 255); j = (j + 1) % KEY.length; }
            p[i] ^= w;
        }
        left = 0; right = 0;
        for (int i = 0; i < 18; i += 2) { enc(left, right); p[i] = left; p[i + 1] = right; }
        for (int[] box : s) for (int i = 0; i < 256; i += 2) { enc(left, right); box[i] = left; box[i + 1] = right; }
    }

    private int f(int x) { return ((s[0][x >>> 24] + s[1][x >>> 16 & 255]) ^ s[2][x >>> 8 & 255]) + s[3][x & 255]; }
    private void enc(int l, int r) {
        l ^= p[0];
        for (int i = 1; i <= 16; i += 2) { r ^= f(l) ^ p[i]; l ^= f(r) ^ p[i + 1]; }
        left = r ^ p[17]; right = l;
    }
    private void dec(int l, int r) {
        l ^= p[17];
        for (int i = 16; i >= 2; i -= 2) { r ^= f(l) ^ p[i]; l ^= f(r) ^ p[i - 1]; }
        left = r ^ p[0]; right = l;
    }

    // mode: bit0 = word little-endian, bit1 = tukar kiri/kanan
    private void run(byte[] d, int mode, boolean decrypt) {
        boolean le = (mode & 1) != 0, swap = (mode & 2) != 0;
        for (int i = 0; i + 8 <= d.length; i += 8) {
            int a = word(d, i, le), b = word(d, i + 4, le);
            int x = swap ? b : a, y = swap ? a : b;
            if (decrypt) dec(x, y); else enc(x, y);
            setWord(d, i, swap ? right : left, le); setWord(d, i + 4, swap ? left : right, le);
        }
    }
    private static int word(byte[] d, int p, boolean le) { int v = u32(d, p); return le ? v : Integer.reverseBytes(v); }
    private static void setWord(byte[] d, int p, int v, boolean le) { put(d, p, le ? v : Integer.reverseBytes(v), 4); }

    private static void sw32(byte[] d) { for (int i = 0; i + 4 <= d.length; i += 4) put(d, i, Integer.reverseBytes(u32(d, i)), 4); }
    private static void xor(byte[] d, int key) {
        for (int i = 4; i + 2 <= d.length; i += 2) {
            if (key == 0) key = 1;
            key = key * 0xb0 % 0xff53;
            put(d, i, u16(d, i) ^ key, 2);
        }
    }

    // S-box Blowfish = digit heksadesimal pi (rumus Machin)
    private static int[] piWords(int n) {
        int bits = n * 32 + 64;
        BigInteger pi = atanInv(5, bits).shiftLeft(4).subtract(atanInv(239, bits).shiftLeft(2));
        BigInteger frac = pi.subtract(BigInteger.valueOf(3).shiftLeft(bits));
        int[] w = new int[n];
        for (int i = 0; i < n; i++) w[i] = frac.shiftRight(bits - 32 * (i + 1)).intValue();
        return w;
    }
    private static BigInteger atanInv(int x, int bits) {
        BigInteger x2 = BigInteger.valueOf((long) x * x), t = BigInteger.ONE.shiftLeft(bits).divide(BigInteger.valueOf(x)), sum = t;
        for (long k = 3, g = -1; t.signum() > 0; k += 2, g = -g) {
            t = t.divide(x2);
            sum = sum.add(t.divide(BigInteger.valueOf(k)).multiply(BigInteger.valueOf(g)));
        }
        return sum;
    }
}
