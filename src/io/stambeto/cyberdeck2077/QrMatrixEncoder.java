package io.stambeto.cyberdeck2077;

import java.nio.charset.StandardCharsets;

/**
 * Self-contained, zero-dependency ISO/IEC 18004 QR Code encoder (Byte mode, Error Correction Level M).
 * Supports Versions 1..10 (up to 213 UTF-8 bytes — plenty for any Wi-Fi / Hotspot payload).
 */
final class QrMatrixEncoder {
    // Error correction Level M parameters per Version 1..10:
    // {totalCodewords, ecPerBlock, numBlocksGroup1, dataCodewordsGroup1, numBlocksGroup2, dataCodewordsGroup2}
    private static final int[][] VER_M = {
        null,
        {  26, 10, 1, 16, 0,  0 }, // V1  (21x21, max 14 bytes)
        {  44, 16, 1, 28, 0,  0 }, // V2  (25x25, max 26 bytes)
        {  70, 26, 1, 44, 0,  0 }, // V3  (29x29, max 42 bytes)
        { 100, 18, 2, 32, 0,  0 }, // V4  (33x33, max 62 bytes)
        { 134, 24, 2, 43, 0,  0 }, // V5  (37x37, max 84 bytes)
        { 172, 16, 4, 27, 0,  0 }, // V6  (41x41, max 106 bytes)
        { 196, 18, 4, 31, 0,  0 }, // V7  (45x45, max 122 bytes)
        { 242, 22, 2, 38, 2, 39 }, // V8  (49x49, max 152 bytes)
        { 292, 22, 3, 36, 2, 37 }, // V9  (53x53, max 180 bytes)
        { 346, 26, 4, 43, 1, 44 }  // V10 (57x57, max 213 bytes)
    };

    private static final int[][] ALIGN_POS = {
        null,
        {},
        {6, 18},
        {6, 22},
        {6, 26},
        {6, 30},
        {6, 34},
        {6, 22, 38},
        {6, 24, 42},
        {6, 26, 46},
        {6, 28, 50}
    };

    // Version info 18-bit BCH codes for V7..V10
    private static final int[] VERSION_INFO = {
        0, 0, 0, 0, 0, 0, 0,
        0x07C94, // V7
        0x085BC, // V8
        0x09A99, // V9
        0x0A4D3  // V10
    };

    // Format info 15-bit BCH + mask (0x5412) for Error Correction Level M (00) and masks 0..7
    private static final int[] FORMAT_INFO_M = {
        0x5412, 0x5125, 0x5E7C, 0x5B4B,
        0x45F9, 0x40CE, 0x4F97, 0x4AA0
    };

    private static final int[] GF_EXP = new int[512];
    private static final int[] GF_LOG = new int[256];

    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            GF_EXP[i] = x;
            GF_LOG[x] = i;
            x <<= 1;
            if ((x & 0x100) != 0) x ^= 0x11D;
        }
        for (int i = 255; i < 512; i++) {
            GF_EXP[i] = GF_EXP[i - 255];
        }
    }

    private QrMatrixEncoder() { }

    /** Encodes UTF-8 payload into a boolean[size][size] QR matrix (true = dark module). Returns null if too long. */
    static boolean[][] encode(String text) {
        if (text == null || text.isEmpty()) return null;
        byte[] data = text.getBytes(StandardCharsets.UTF_8);

        int ver = -1;
        for (int v = 1; v < VER_M.length; v++) {
            int dataCap = VER_M[v][2] * VER_M[v][3] + VER_M[v][4] * VER_M[v][5];
            int charCountBits = (v <= 9) ? 8 : 16;
            int neededBits = 4 + charCountBits + data.length * 8;
            if (neededBits <= dataCap * 8) {
                ver = v;
                break;
            }
        }
        if (ver < 0) return null;

        int[] spec = VER_M[ver];
        int totalCw = spec[0];
        int ecPerBlock = spec[1];
        int g1Blocks = spec[2];
        int g1Data = spec[3];
        int g2Blocks = spec[4];
        int g2Data = spec[5];
        int totalDataCw = g1Blocks * g1Data + g2Blocks * g2Data;

        // 1. Build bit stream (Byte mode 0100 + length + payload + terminator + pad bytes)
        byte[] dataCw = new byte[totalDataCw];
        int bitPos = 0;
        bitPos = appendBits(dataCw, bitPos, 0x4, 4);
        bitPos = appendBits(dataCw, bitPos, data.length, ver <= 9 ? 8 : 16);
        for (byte b : data) {
            bitPos = appendBits(dataCw, bitPos, b & 0xFF, 8);
        }
        // Terminator (up to 4 zero bits)
        int term = Math.min(4, totalDataCw * 8 - bitPos);
        bitPos += term;
        // Pad to byte boundary
        if ((bitPos & 7) != 0) bitPos += 8 - (bitPos & 7);
        int byteIdx = bitPos / 8;
        int padToggle = 0;
        while (byteIdx < totalDataCw) {
            dataCw[byteIdx++] = (byte) (padToggle == 0 ? 0xEC : 0x11);
            padToggle ^= 1;
        }

        // 2. Split into RS blocks, compute EC codewords, and interleave
        int numBlocks = g1Blocks + g2Blocks;
        byte[][] dataBlocks = new byte[numBlocks][];
        byte[][] ecBlocks = new byte[numBlocks][];
        int offset = 0;
        int maxDataLen = 0;
        for (int b = 0; b < numBlocks; b++) {
            int len = (b < g1Blocks) ? g1Data : g2Data;
            maxDataLen = Math.max(maxDataLen, len);
            dataBlocks[b] = new byte[len];
            System.arraycopy(dataCw, offset, dataBlocks[b], 0, len);
            offset += len;
            ecBlocks[b] = rsRemainder(dataBlocks[b], ecPerBlock);
        }

        byte[] finalCw = new byte[totalCw];
        int outIdx = 0;
        for (int i = 0; i < maxDataLen; i++) {
            for (int b = 0; b < numBlocks; b++) {
                if (i < dataBlocks[b].length) finalCw[outIdx++] = dataBlocks[b][i];
            }
        }
        for (int i = 0; i < ecPerBlock; i++) {
            for (int b = 0; b < numBlocks; b++) {
                finalCw[outIdx++] = ecBlocks[b][i];
            }
        }

        // 3. Build function patterns + fixed module mask
        int size = ver * 4 + 17;
        boolean[][] base = new boolean[size][size];
        boolean[][] isFunc = new boolean[size][size];

        drawFinder(base, isFunc, 0, 0);
        drawFinder(base, isFunc, size - 7, 0);
        drawFinder(base, isFunc, 0, size - 7);

        // Timing patterns
        for (int i = 8; i < size - 8; i++) {
            boolean dark = (i & 1) == 0;
            base[6][i] = dark; isFunc[6][i] = true;
            base[i][6] = dark; isFunc[i][6] = true;
        }

        // Alignment patterns
        int[] ap = ALIGN_POS[ver];
        for (int r : ap) {
            for (int c : ap) {
                if (isFunc[r][c]) continue;
                drawAlignment(base, isFunc, r, c);
            }
        }

        // Reserve format info areas & dark module
        for (int i = 0; i <= 8; i++) {
            if (i < size) {
                isFunc[8][i] = true;
                isFunc[i][8] = true;
            }
        }
        for (int i = size - 8; i < size; i++) {
            isFunc[8][i] = true;
            isFunc[i][8] = true;
        }
        base[size - 8][8] = true;
        isFunc[size - 8][8] = true;

        // Version info (V7+)
        if (ver >= 7) {
            int vi = VERSION_INFO[ver];
            for (int i = 0; i < 18; i++) {
                boolean bit = ((vi >>> i) & 1) != 0;
                int a = size - 11 + (i % 3);
                int b = i / 3;
                base[b][a] = bit; isFunc[b][a] = true;
                base[a][b] = bit; isFunc[a][b] = true;
            }
        }

        // 4. Place codeword bits in standard upward/downward zigzag
        int cwBit = 0;
        int totalBits = finalCw.length * 8;
        boolean upward = true;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int vert = 0; vert < size; vert++) {
                int y = upward ? (size - 1 - vert) : vert;
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    if (isFunc[y][x]) continue;
                    boolean dark = false;
                    if (cwBit < totalBits) {
                        dark = (((finalCw[cwBit >>> 3] & 0xFF) >>> (7 - (cwBit & 7))) & 1) != 0;
                        cwBit++;
                    }
                    base[y][x] = dark;
                }
            }
            upward = !upward;
        }

        // 5. Evaluate all 8 mask patterns and pick lowest penalty
        int bestMask = 0;
        int bestScore = Integer.MAX_VALUE;
        boolean[][] bestMat = null;
        for (int mask = 0; mask < 8; mask++) {
            boolean[][] m = copy(base);
            applyMask(m, isFunc, mask);
            drawFormatBits(m, FORMAT_INFO_M[mask]);
            int score = penaltyScore(m);
            if (score < bestScore) {
                bestScore = score;
                bestMask = mask;
                bestMat = m;
            }
        }
        return bestMat;
    }

    private static int appendBits(byte[] out, int bitPos, int value, int count) {
        for (int i = count - 1; i >= 0; i--) {
            if (((value >>> i) & 1) != 0) {
                out[bitPos >>> 3] |= (byte) (1 << (7 - (bitPos & 7)));
            }
            bitPos++;
        }
        return bitPos;
    }

    private static byte[] rsRemainder(byte[] data, int degree) {
        int[] gen = new int[degree + 1];
        gen[0] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = i + 1; j >= 1; j--) {
                gen[j] = gfMul(gen[j], 1) ^ gfMul(gen[j - 1], root);
            }
            gen[0] = gfMul(gen[0], 1);
            // Multiply polynomial by (x - alpha^i) = (x + alpha^i) in GF(256)
            root = gfMul(root, 2);
        }
        // Standard generator polynomial construction: prod_{i=0..degree-1} (x + alpha^i)
        int[] poly = new int[degree + 1];
        poly[0] = 1;
        for (int i = 0; i < degree; i++) {
            int factor = GF_EXP[i];
            for (int j = i + 1; j >= 1; j--) {
                poly[j] = poly[j] ^ gfMul(poly[j - 1], factor);
            }
        }

        int[] rem = new int[degree];
        for (byte b : data) {
            int factor = (b & 0xFF) ^ rem[0];
            System.arraycopy(rem, 1, rem, 0, degree - 1);
            rem[degree - 1] = 0;
            for (int j = 0; j < degree; j++) {
                rem[j] ^= gfMul(poly[j + 1], factor);
            }
        }
        byte[] out = new byte[degree];
        for (int i = 0; i < degree; i++) out[i] = (byte) rem[i];
        return out;
    }

    private static int gfMul(int a, int b) {
        if (a == 0 || b == 0) return 0;
        return GF_EXP[GF_LOG[a] + GF_LOG[b]];
    }

    private static void drawFinder(boolean[][] m, boolean[][] f, int x0, int y0) {
        int size = m.length;
        for (int dy = -1; dy <= 7; dy++) {
            int y = y0 + dy;
            if (y < 0 || y >= size) continue;
            for (int dx = -1; dx <= 7; dx++) {
                int x = x0 + dx;
                if (x < 0 || x >= size) continue;
                boolean dark = (dx >= 0 && dx <= 6 && dy >= 0 && dy <= 6)
                        && (dx == 0 || dx == 6 || dy == 0 || dy == 6
                            || (dx >= 2 && dx <= 4 && dy >= 2 && dy <= 4));
                m[y][x] = dark;
                f[y][x] = true;
            }
        }
    }

    private static void drawAlignment(boolean[][] m, boolean[][] f, int cy, int cx) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                int d = Math.max(Math.abs(dx), Math.abs(dy));
                m[cy + dy][cx + dx] = (d != 1);
                f[cy + dy][cx + dx] = true;
            }
        }
    }

    private static void applyMask(boolean[][] m, boolean[][] f, int mask) {
        int size = m.length;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (f[y][x]) continue;
                boolean inv;
                switch (mask) {
                    case 0: inv = ((y + x) % 2) == 0; break;
                    case 1: inv = (y % 2) == 0; break;
                    case 2: inv = (x % 3) == 0; break;
                    case 3: inv = ((y + x) % 3) == 0; break;
                    case 4: inv = (((y / 2) + (x / 3)) % 2) == 0; break;
                    case 5: inv = ((y * x) % 2 + (y * x) % 3) == 0; break;
                    case 6: inv = (((y * x) % 2 + (y * x) % 3) % 2) == 0; break;
                    default: inv = (((y + x) % 2 + (y * x) % 3) % 2) == 0; break;
                }
                if (inv) m[y][x] = !m[y][x];
            }
        }
    }

    private static void drawFormatBits(boolean[][] m, int bits) {
        int size = m.length;
        // Around top-left finder
        for (int i = 0; i <= 5; i++) m[8][i] = ((bits >>> (14 - i)) & 1) != 0;
        m[8][7] = ((bits >>> 8) & 1) != 0;
        m[8][8] = ((bits >>> 7) & 1) != 0;
        m[7][8] = ((bits >>> 6) & 1) != 0;
        for (int i = 0; i <= 5; i++) m[5 - i][8] = ((bits >>> (5 - i)) & 1) != 0;

        // Bottom-left & top-right
        for (int i = 0; i <= 6; i++) m[size - 1 - i][8] = ((bits >>> (14 - i)) & 1) != 0;
        for (int i = 0; i <= 7; i++) m[8][size - 8 + i] = ((bits >>> (7 - i)) & 1) != 0;
    }

    private static boolean[][] copy(boolean[][] src) {
        int n = src.length;
        boolean[][] out = new boolean[n][n];
        for (int i = 0; i < n; i++) System.arraycopy(src[i], 0, out[i], 0, n);
        return out;
    }

    private static int penaltyScore(boolean[][] m) {
        int n = m.length;
        int score = 0;
        // Rule 1: runs of 5+ same-color modules
        for (int y = 0; y < n; y++) {
            int runR = 1, runC = 1;
            for (int x = 1; x < n; x++) {
                if (m[y][x] == m[y][x - 1]) {
                    runR++;
                    if (runR == 5) score += 3;
                    else if (runR > 5) score += 1;
                } else {
                    runR = 1;
                }
                if (m[x][y] == m[x - 1][y]) {
                    runC++;
                    if (runC == 5) score += 3;
                    else if (runC > 5) score += 1;
                } else {
                    runC = 1;
                }
            }
        }
        // Rule 2: 2x2 blocks
        for (int y = 0; y < n - 1; y++) {
            for (int x = 0; x < n - 1; x++) {
                boolean v = m[y][x];
                if (v == m[y][x + 1] && v == m[y + 1][x] && v == m[y + 1][x + 1]) score += 3;
            }
        }
        // Rule 4: dark/light balance
        int dark = 0;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) if (m[y][x]) dark++;
        }
        int k = Math.abs(dark * 20 - n * n * 10) / (n * n);
        score += k * 10;
        return score;
    }
}
