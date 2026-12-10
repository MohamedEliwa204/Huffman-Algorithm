package Huffman.core;

import Huffman.IO.BitInputStream;
import Huffman.IO.BitOutputStream;
import Huffman.model.CodeWord;
import Huffman.model.HuffmanNode;
import Huffman.model.Symbol;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class HuffmanCodecTest {

    private static int passed = 0;
    private static int failed = 0;

    @FunctionalInterface
    interface ThrowingRunnable {
        void run() throws Exception;
    }

    public static void main(String[] args) {
        // --- 1. HuffmanTreeCodec unit tests ---
        runTest("TreeCodec: prefix-free property and frequency-ordered code lengths", HuffmanCodecTest::testPrefixFreeCodeTable);
        runTest("TreeCodec: serialize/deserialize round-trip (single & multi-leaf, n=1 & n=4)", HuffmanCodecTest::testTreeSerializeDeserialize);
        runTest("TreeCodec: deep Fibonacci tree (>32-bit CodeWord using long pattern)", HuffmanCodecTest::testDeepTreeOver32BitCodeWord);

        // --- 2. Small & boundary-size round-trip tests ---
        runTest("Compressor/Decompressor: empty file (0 bytes) for n=1,2,5,16", HuffmanCodecTest::testEmptyFile);
        runTest("Compressor/Decompressor: every single 1-byte file (0x00..0xFF) for n=1 and n=4", HuffmanCodecTest::testEverySingleByteValueAsFile);
        runTest("Compressor/Decompressor: exhaustive size matrix (1..20 bytes x n=1..8)", HuffmanCodecTest::testExhaustiveSmallSizeMatrix);
        runTest("Compressor/Decompressor: file ending with literal 0x00 bytes is NOT stripped", HuffmanCodecTest::testTrailingLiteralZeroBytes);
        runTest("Compressor/Decompressor: single repeated symbol (single-leaf tree) + compression ratio", HuffmanCodecTest::testSingleRepeatedSymbol);
        runTest("Compressor/Decompressor: two-symbol & heavily skewed distributions", HuffmanCodecTest::testSkewedDistributions);
        runTest("Compressor/Decompressor: all 256 byte values together for n=1,2,3,4,7", HuffmanCodecTest::testAll256ByteValues);
        runTest("Compressor/Decompressor: UTF-8 multi-byte text (Arabic, emojis, mixed)", HuffmanCodecTest::testUtf8MultibyteText);
        runTest("Compressor/Decompressor: large chunk sizes (n=16, 64, 1024, 8192)", HuffmanCodecTest::testLargeChunkSizes);

        // --- 3. Parallel multi-block tests ---
        runTest("Parallel: multi-block alignment across non-divisible n (1,2,3,4,7,13) with 4 & 8 threads", HuffmanCodecTest::testParallelMultiBlockAlignment);
        runTest("Parallel: targetBlockSize < n edge case (targetBlockSize=2, n=7)", HuffmanCodecTest::testTargetBlockSizeSmallerThanN);
        runTest("Parallel: cross-thread compatibility (1->4 threads and 4->1 threads)", HuffmanCodecTest::testCrossThreadCompatibility);
        runTest("Parallel: single-leaf tree across multiple parallel blocks", HuffmanCodecTest::testParallelSingleLeafMultiBlock);

        // --- 4. Buffer boundaries, instance reuse, overwriting, nested compression ---
        runTest("Compressor/Decompressor: exact 64 KB I/O buffer boundaries (65535, 65536, 65537)", HuffmanCodecTest::testExactBufferBoundaries);
        runTest("Compressor/Decompressor: reusing same compressor/decompressor instances across files", HuffmanCodecTest::testInstanceReuseStatelessness);
        runTest("Compressor/Decompressor: overwriting non-empty output file (including empty .hc)", HuffmanCodecTest::testOverwriteExistingOutputFile);
        runTest("Compressor/Decompressor: double compression (compress -> compress -> decompress -> decompress)", HuffmanCodecTest::testDoubleCompressionRoundTrip);

        // --- 5. Large-file stress & parallel speedup benchmark ---
        runTest("Compressor/Decompressor: large compressible text (~200 KB) compresses smaller for n=1..4", HuffmanCodecTest::testLargeCompressibleText);
        runTest("Compressor/Decompressor: large random binary (250,003 bytes) multi-block parallel", HuffmanCodecTest::testLargeRandomBinary);
        runTest("Benchmark: 12 MB multi-block single-thread vs multi-thread speedup", HuffmanCodecTest::testParallelSpeedupBenchmark);

        // --- 6. Error & corruption handling ---
        runTest("Errors: invalid n, targetBlockSize, numThreads throw IllegalArgumentException", HuffmanCodecTest::testInvalidArguments);
        runTest("Errors: missing input file throws IOException", HuffmanCodecTest::testMissingInputFile);
        runTest("Errors: corrupted/truncated .hc files (0-byte, header, block, single-leaf, bad flags)", HuffmanCodecTest::testCorruptedAndTruncatedInputs);

        System.out.println("\n========================================");
        System.out.printf("Results: %d passed, %d failed (total %d)%n", passed, failed, passed + failed);
        System.out.println("========================================");
        if (failed > 0) {
            System.exit(1);
        }
    }

    // =========================================================================
    // 1. HuffmanTreeCodec Unit Tests
    // =========================================================================

    private static void testPrefixFreeCodeTable() {
        Map<Symbol, Long> freq = new HashMap<>();
        freq.put(new Symbol(new byte[]{'a'}), 50L);
        freq.put(new Symbol(new byte[]{'b'}), 25L);
        freq.put(new Symbol(new byte[]{'c'}), 12L);
        freq.put(new Symbol(new byte[]{'d'}), 6L);
        freq.put(new Symbol(new byte[]{'e'}), 3L);
        freq.put(new Symbol(new byte[]{'f'}), 1L);

        HuffmanNode root = HuffmanTreeCodec.buildTree(freq);
        Map<Symbol, CodeWord> table = HuffmanTreeCodec.buildCodeTable(root);
        assertEquals(freq.size(), table.size(), "Code table size");

        String[] codes = new String[table.size()];
        int idx = 0;
        for (CodeWord cw : table.values()) {
            String bin = Long.toBinaryString(cw.getPattern());
            while (bin.length() < cw.getLength()) {
                bin = "0" + bin;
            }
            codes[idx++] = bin;
        }
        for (int i = 0; i < codes.length; i++) {
            for (int j = 0; j < codes.length; j++) {
                if (i != j && codes[i].startsWith(codes[j])) {
                    throw new AssertionError("Prefix violation: " + codes[j] + " is a prefix of " + codes[i]);
                }
            }
        }
        int lenA = table.get(new Symbol(new byte[]{'a'})).getLength();
        int lenF = table.get(new Symbol(new byte[]{'f'})).getLength();
        if (lenA > lenF) {
            throw new AssertionError("Expected len('a') <= len('f'), got " + lenA + " vs " + lenF);
        }
    }

    private static void testTreeSerializeDeserialize() throws IOException {
        Symbol single = new Symbol(new byte[]{(byte) 0xFF, 0x00, (byte) 0x80, 0x7F});
        HuffmanNode singleRoot = new HuffmanNode(10L, single);
        HuffmanNode singleRestored = roundTripTree(singleRoot, 4);
        if (!singleRestored.isLeaf() || !single.equals(singleRestored.getSymbol())) {
            throw new AssertionError("Single-leaf tree round-trip mismatch");
        }

        Map<Symbol, Long> freq = new HashMap<>();
        for (int b = 0; b < 16; b++) {
            freq.put(new Symbol(new byte[]{(byte) (b * 17)}), (long) (b + 1));
        }
        HuffmanNode root = HuffmanTreeCodec.buildTree(freq);
        HuffmanNode restored = roundTripTree(root, 1);

        Map<Symbol, CodeWord> origTable = HuffmanTreeCodec.buildCodeTable(root);
        Map<Symbol, CodeWord> restoredTable = HuffmanTreeCodec.buildCodeTable(restored);
        assertEquals(origTable.size(), restoredTable.size(), "Restored tree symbol count");
        for (Map.Entry<Symbol, CodeWord> e : origTable.entrySet()) {
            CodeWord other = restoredTable.get(e.getKey());
            if (other == null
                    || other.getLength() != e.getValue().getLength()
                    || other.getPattern() != e.getValue().getPattern()) {
                throw new AssertionError("Code mismatch for symbol " + e.getKey());
            }
        }
    }

    private static HuffmanNode roundTripTree(HuffmanNode root, int n) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (BitOutputStream bitOut = new BitOutputStream(baos)) {
            HuffmanTreeCodec.serializeTree(root, bitOut);
        }
        try (BitInputStream bitIn = new BitInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            return HuffmanTreeCodec.deserializeTree(bitIn, n);
        }
    }

    private static void testDeepTreeOver32BitCodeWord() throws IOException {
        Map<Symbol, Long> freq = new HashMap<>();
        long a = 1, b = 1;
        for (int i = 0; i < 42; i++) {
            freq.put(new Symbol(new byte[]{(byte) i}), a);
            long next = a + b;
            a = b;
            b = next;
        }
        HuffmanNode root = HuffmanTreeCodec.buildTree(freq);
        Map<Symbol, CodeWord> table = HuffmanTreeCodec.buildCodeTable(root);

        int maxLen = 0;
        Symbol deepestSymbol = null;
        for (Map.Entry<Symbol, CodeWord> e : table.entrySet()) {
            if (e.getValue().getLength() > maxLen) {
                maxLen = e.getValue().getLength();
                deepestSymbol = e.getKey();
            }
        }
        if (maxLen <= 32) {
            throw new AssertionError("Expected tree depth > 32, got " + maxLen);
        }

        CodeWord deepCode = table.get(deepestSymbol);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (BitOutputStream bitOut = new BitOutputStream(baos)) {
            bitOut.writeBits(deepCode.getLength(), deepCode.getPattern());
        }
        try (BitInputStream bitIn = new BitInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            HuffmanNode curr = root;
            while (!curr.isLeaf()) {
                int bit = bitIn.readBit();
                curr = (bit == 1) ? curr.getRight() : curr.getLeft();
            }
            if (!deepestSymbol.equals(curr.getSymbol())) {
                throw new AssertionError("Failed to decode >32-bit CodeWord (len=" + maxLen + ")");
            }
        }
    }

    // =========================================================================
    // 2. Small & Boundary-Size Round-Trip Tests
    // =========================================================================

    private static void testEmptyFile() throws IOException {
        for (int n : new int[]{1, 2, 5, 16}) {
            byte[] compressed = assertRoundTrip(new byte[0], n);
            assertEquals(1, compressed.length, "Empty file must compress to 1 byte (emptyFlag=1) for n=" + n);
        }
    }

    private static void testEverySingleByteValueAsFile() throws IOException {
        HuffmanCompressor compressor = new HuffmanCompressor();
        HuffmanDecompressor decompressor = new HuffmanDecompressor();
        Path orig = Files.createTempFile("huff-1b-orig-", ".bin");
        Path comp = Files.createTempFile("huff-1b-comp-", ".hc");
        Path decomp = Files.createTempFile("huff-1b-dec-", ".bin");
        try {
            for (int v = 0; v < 256; v++) {
                byte[] input = new byte[]{(byte) v};
                for (int n : new int[]{1, 4}) {
                    Files.write(orig, input);
                    compressor.compress(orig, comp, n);
                    decompressor.decompress(comp, decomp);
                    byte[] actual = Files.readAllBytes(decomp);
                    if (!Arrays.equals(input, actual)) {
                        throw new AssertionError("Mismatch for single byte 0x" + Integer.toHexString(v) + " with n=" + n);
                    }
                }
            }
        } finally {
            Files.deleteIfExists(orig);
            Files.deleteIfExists(comp);
            Files.deleteIfExists(decomp);
        }
    }

    private static void testExhaustiveSmallSizeMatrix() throws IOException {
        HuffmanCompressor compressor = new HuffmanCompressor();
        HuffmanDecompressor decompressor = new HuffmanDecompressor();
        Path orig = Files.createTempFile("huff-mat-orig-", ".bin");
        Path comp = Files.createTempFile("huff-mat-comp-", ".hc");
        Path decomp = Files.createTempFile("huff-mat-dec-", ".bin");
        Random rng = new Random(77L);
        try {
            for (int size = 1; size <= 20; size++) {
                byte[] input = new byte[size];
                rng.nextBytes(input);
                for (int n = 1; n <= 8; n++) {
                    Files.write(orig, input);
                    compressor.compress(orig, comp, n);
                    decompressor.decompress(comp, decomp);
                    byte[] actual = Files.readAllBytes(decomp);
                    if (!Arrays.equals(input, actual)) {
                        throw new AssertionError("Matrix mismatch at size=" + size + ", n=" + n);
                    }
                }
            }
        } finally {
            Files.deleteIfExists(orig);
            Files.deleteIfExists(comp);
            Files.deleteIfExists(decomp);
        }
    }

    private static void testTrailingLiteralZeroBytes() throws IOException {
        byte[][] cases = {
                new byte[]{0x00, 0x00, 0x00},
                new byte[]{'H', 'i', 0x00},
                new byte[]{'A', 0x00, 0x00, 0x00, 0x00},
                new byte[]{(byte) 0xFF, 0x00, (byte) 0xFF, 0x00, 0x00}
        };
        for (byte[] data : cases) {
            for (int n : new int[]{1, 2, 3, 4, 6}) {
                assertRoundTrip(data, n);
            }
        }
    }

    private static void testSingleRepeatedSymbol() throws IOException {
        byte[] repeatedA = new byte[10_000];
        Arrays.fill(repeatedA, (byte) 'A');
        for (int n : new int[]{1, 2, 4, 5}) {
            byte[] compressed = assertRoundTrip(repeatedA, n);
            if (compressed.length >= repeatedA.length / 4) {
                throw new AssertionError("Poor compression on single-symbol input (n=" + n + "): "
                        + compressed.length + " bytes");
            }
        }
    }

    private static void testSkewedDistributions() throws IOException {
        byte[] twoSym = new byte[10_000];
        Arrays.fill(twoSym, (byte) 'A');
        twoSym[9_999] = 'B';
        assertRoundTrip(twoSym, 1);
        assertRoundTrip(twoSym, 3);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        for (int sym = 0; sym < 16; sym++) {
            int count = 1 << sym;
            for (int k = 0; k < count; k++) {
                baos.write(sym);
            }
        }
        byte[] skewed = baos.toByteArray();
        byte[] compressed = assertRoundTrip(skewed, 1);
        if (compressed.length >= skewed.length / 2) {
            throw new AssertionError("Expected >50% savings on skewed data, got " + compressed.length + "/" + skewed.length);
        }
        assertRoundTrip(skewed, 2);
    }

    private static void testAll256ByteValues() throws IOException {
        byte[] allBytes = new byte[256];
        for (int i = 0; i < 256; i++) {
            allBytes[i] = (byte) i;
        }
        for (int n : new int[]{1, 2, 3, 4, 7}) {
            assertRoundTrip(allBytes, n);
        }
    }

    private static void testUtf8MultibyteText() throws IOException {
        String text = "مرحبا بالعالم! Huffman Compression 🚀🔥💻 — العربية + English + 日本語 + Ελληνικά\n".repeat(50);
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        for (int n : new int[]{1, 2, 3, 4}) {
            byte[] compressed = assertRoundTrip(bytes, n);
            if (compressed.length >= bytes.length) {
                throw new AssertionError("Expected compression on repeated UTF-8 text for n=" + n);
            }
        }
    }

    private static void testLargeChunkSizes() throws IOException {
        Random rng = new Random(999L);
        byte[] data = new byte[5_000];
        rng.nextBytes(data);
        for (int n : new int[]{16, 64, 1024, 8192}) {
            assertRoundTrip(data, n);
        }
    }

    // =========================================================================
    // 3. Parallel Multi-Block Tests
    // =========================================================================

    private static void testParallelMultiBlockAlignment() throws IOException {
        // Force many blocks (100-byte and 4096-byte targets) with non-divisible chunk sizes
        Random rng = new Random(54321L);
        byte[] smallMulti = new byte[2_503]; // ~25 blocks at targetBlockSize=100
        rng.nextBytes(smallMulti);

        for (int n : new int[]{1, 2, 3, 4, 7, 13}) {
            assertRoundTripWithConfig(smallMulti, n, 100, 4, 4);
            assertRoundTripWithConfig(smallMulti, n, 100, 8, 8);
        }

        byte[] mediumMulti = new byte[50_009]; // ~13 blocks at targetBlockSize=4096
        rng.nextBytes(mediumMulti);
        for (int n : new int[]{1, 3, 5, 11}) {
            assertRoundTripWithConfig(mediumMulti, n, 4096, 4, 4);
        }
    }

    private static void testTargetBlockSizeSmallerThanN() throws IOException {
        // targetBlockSize (2) < n (7): blockSize must clamp up to n (7), never 0!
        byte[] data = "Testing targetBlockSize smaller than n! 0123456789".getBytes(StandardCharsets.UTF_8);
        assertRoundTripWithConfig(data, 7, 2, 4, 4);
    }

    private static void testCrossThreadCompatibility() throws IOException {
        Random rng = new Random(8888L);
        byte[] data = new byte[40_003];
        rng.nextBytes(data);

        // Compress with 1 thread (multiple blocks), decompress with 4 threads
        assertRoundTripWithConfig(data, 3, 4096, 1, 4);
        // Compress with 4 threads (multiple blocks), decompress with 1 thread
        assertRoundTripWithConfig(data, 3, 4096, 4, 1);
    }

    private static void testParallelSingleLeafMultiBlock() throws IOException {
        // Single repeated symbol split across ~25 parallel blocks
        byte[] repeated = new byte[100_000];
        Arrays.fill(repeated, (byte) 'X');
        assertRoundTripWithConfig(repeated, 1, 4096, 4, 4);
        assertRoundTripWithConfig(repeated, 4, 4096, 4, 4);
    }

    // =========================================================================
    // 4. Buffer Boundaries, Instance Reuse, Overwriting, Double Compression
    // =========================================================================

    private static void testExactBufferBoundaries() throws IOException {
        Random rng = new Random(2026L);
        for (int size : new int[]{65_535, 65_536, 65_537}) {
            byte[] data = new byte[size];
            rng.nextBytes(data);
            for (int n : new int[]{1, 2, 3, 4, 5}) {
                assertRoundTrip(data, n);
            }
        }
    }

    private static void testInstanceReuseStatelessness() throws IOException {
        HuffmanCompressor compressor = new HuffmanCompressor(4096, 4);
        HuffmanDecompressor decompressor = new HuffmanDecompressor(4);
        Path orig = Files.createTempFile("huff-reuse-orig-", ".bin");
        Path comp = Files.createTempFile("huff-reuse-comp-", ".hc");
        Path decomp = Files.createTempFile("huff-reuse-dec-", ".bin");
        try {
            byte[][] payloads = {
                    new byte[0],
                    "single".getBytes(StandardCharsets.UTF_8),
                    "AAAAAAAAAAAAAAAAAAAA".getBytes(StandardCharsets.UTF_8),
                    new byte[]{0, 1, 2, (byte) 0xFF, (byte) 0x80, 0},
                    "The quick brown fox jumps over the lazy dog!".repeat(500).getBytes(StandardCharsets.UTF_8)
            };
            int[] ns = {1, 2, 4, 3, 2};
            for (int i = 0; i < payloads.length; i++) {
                Files.write(orig, payloads[i]);
                compressor.compress(orig, comp, ns[i]);
                decompressor.decompress(comp, decomp);
                if (!Arrays.equals(payloads[i], Files.readAllBytes(decomp))) {
                    throw new AssertionError("Stateless reuse failed at iteration " + i);
                }
            }
        } finally {
            Files.deleteIfExists(orig);
            Files.deleteIfExists(comp);
            Files.deleteIfExists(decomp);
        }
    }

    private static void testOverwriteExistingOutputFile() throws IOException {
        HuffmanCompressor compressor = new HuffmanCompressor();
        HuffmanDecompressor decompressor = new HuffmanDecompressor();
        Path orig = Files.createTempFile("huff-ow-orig-", ".bin");
        Path comp = Files.createTempFile("huff-ow-comp-", ".hc");
        Path decomp = Files.createTempFile("huff-ow-dec-", ".bin");
        try {
            byte[] garbage = "STALE GARBAGE DATA THAT MUST BE OVERWRITTEN COMPLETELY".getBytes(StandardCharsets.UTF_8);
            Files.write(comp, garbage);
            Files.write(decomp, garbage);

            Files.write(orig, new byte[0]);
            compressor.compress(orig, comp, 1);
            decompressor.decompress(comp, decomp);
            assertEquals(0, Files.readAllBytes(decomp).length, "Existing output file must be truncated to 0 bytes");

            Files.write(decomp, garbage);
            byte[] tiny = new byte[]{'x', 'y', 'z'};
            Files.write(orig, tiny);
            compressor.compress(orig, comp, 2);
            decompressor.decompress(comp, decomp);
            if (!Arrays.equals(tiny, Files.readAllBytes(decomp))) {
                throw new AssertionError("Overwritten output file did not match 3-byte input");
            }
        } finally {
            Files.deleteIfExists(orig);
            Files.deleteIfExists(comp);
            Files.deleteIfExists(decomp);
        }
    }

    private static void testDoubleCompressionRoundTrip() throws IOException {
        HuffmanCompressor compressor = new HuffmanCompressor(4096, 4);
        HuffmanDecompressor decompressor = new HuffmanDecompressor(4);
        Path orig = Files.createTempFile("huff-dbl-orig-", ".bin");
        Path comp1 = Files.createTempFile("huff-dbl-c1-", ".hc");
        Path comp2 = Files.createTempFile("huff-dbl-c2-", ".hc");
        Path dec1 = Files.createTempFile("huff-dbl-d1-", ".hc");
        Path dec2 = Files.createTempFile("huff-dbl-d2-", ".bin");
        try {
            byte[] data = "Double compression test! 0123456789 ABCDEF\n".repeat(400).getBytes(StandardCharsets.UTF_8);
            Files.write(orig, data);

            compressor.compress(orig, comp1, 2);
            compressor.compress(comp1, comp2, 1);
            decompressor.decompress(comp2, dec1);
            decompressor.decompress(dec1, dec2);

            if (!Arrays.equals(data, Files.readAllBytes(dec2))) {
                throw new AssertionError("Double compression round-trip mismatch");
            }
        } finally {
            Files.deleteIfExists(orig);
            Files.deleteIfExists(comp1);
            Files.deleteIfExists(comp2);
            Files.deleteIfExists(dec1);
            Files.deleteIfExists(dec2);
        }
    }

    // =========================================================================
    // 5. Large-File Stress & Parallel Speedup Benchmark
    // =========================================================================

    private static void testLargeCompressibleText() throws IOException {
        String pattern = "Huffman coding assigns shorter codes to more frequent symbols! 0123456789\n";
        StringBuilder sb = new StringBuilder(210_000);
        while (sb.length() < 200_000) {
            sb.append(pattern);
        }
        byte[] data = sb.toString().getBytes(StandardCharsets.UTF_8);

        for (int n : new int[]{1, 2, 3, 4}) {
            byte[] compressed = assertRoundTripWithConfig(data, n, 32 * 1024, 4, 4);
            if (compressed.length >= data.length) {
                throw new AssertionError("Expected compression on repetitive text (n=" + n + "): orig="
                        + data.length + ", compressed=" + compressed.length);
            }
        }
    }

    private static void testLargeRandomBinary() throws IOException {
        Random rng = new Random(12345L);
        byte[] data = new byte[250_003];
        rng.nextBytes(data);

        for (int n : new int[]{1, 2, 3, 4, 5}) {
            assertRoundTripWithConfig(data, n, 32 * 1024, 4, 4);
        }
    }

    private static void testParallelSpeedupBenchmark() throws IOException {
        // 12 MB realistic semi-structured payload across 12 x 1 MB blocks
        Random rng = new Random(314159L);
        String[] words = {"algorithm ", "huffman ", "compression ", "tree ", "binary ", "stream ", "byte ", "\n"};
        ByteArrayOutputStream baos = new ByteArrayOutputStream(12_200_000);
        while (baos.size() < 12_000_000) {
            if (rng.nextInt(10) < 9) {
                baos.write(words[rng.nextInt(words.length)].getBytes(StandardCharsets.UTF_8));
            } else {
                baos.write(rng.nextInt(256));
            }
        }
        byte[] data = baos.toByteArray();

        int cores = Runtime.getRuntime().availableProcessors();
        int blockSize = 1024 * 1024; // 1 MB -> 12 blocks

        Path orig = Files.createTempFile("huff-12mb-orig-", ".bin");
        Path comp1 = Files.createTempFile("huff-12mb-c1-", ".hc");
        Path compP = Files.createTempFile("huff-12mb-cp-", ".hc");
        Path dec1 = Files.createTempFile("huff-12mb-d1-", ".bin");
        Path decP = Files.createTempFile("huff-12mb-dp-", ".bin");
        try {
            Files.write(orig, data);

            for (int n : new int[]{1, 2, 4}) {
                // Single-threaded
                HuffmanCompressor cSingle = new HuffmanCompressor(blockSize, 1);
                HuffmanDecompressor dSingle = new HuffmanDecompressor(1);
                long t0 = System.nanoTime();
                cSingle.compress(orig, comp1, n);
                long t1 = System.nanoTime();
                dSingle.decompress(comp1, dec1);
                long t2 = System.nanoTime();

                // Multi-threaded
                HuffmanCompressor cPar = new HuffmanCompressor(blockSize, cores);
                HuffmanDecompressor dPar = new HuffmanDecompressor(cores);
                long t3 = System.nanoTime();
                cPar.compress(orig, compP, n);
                long t4 = System.nanoTime();
                dPar.decompress(compP, decP);
                long t5 = System.nanoTime();

                if (!Arrays.equals(data, Files.readAllBytes(dec1)) || !Arrays.equals(data, Files.readAllBytes(decP))) {
                    throw new AssertionError("12 MB benchmark mismatch for n=" + n);
                }

                long compBytes = Files.size(compP);
                double ratio = 100.0 * compBytes / data.length;
                long c1Ms = (t1 - t0) / 1_000_000;
                long d1Ms = (t2 - t1) / 1_000_000;
                long cPMs = (t4 - t3) / 1_000_000;
                long dPMs = (t5 - t4) / 1_000_000;
                System.out.printf("       -> 12MB n=%d | ratio=%.1f%% | 1-thread: comp=%dms decomp=%dms | %d-threads: comp=%dms decomp=%dms%n",
                        n, ratio, c1Ms, d1Ms, cores, cPMs, dPMs);
            }
        } finally {
            Files.deleteIfExists(orig);
            Files.deleteIfExists(comp1);
            Files.deleteIfExists(compP);
            Files.deleteIfExists(dec1);
            Files.deleteIfExists(decP);
        }
    }

    // =========================================================================
    // 6. Error & Corruption Handling Tests
    // =========================================================================

    private static void testInvalidArguments() throws IOException {
        assertThrows(IllegalArgumentException.class, () -> new HuffmanCompressor(0, 1), "targetBlockSize=0");
        assertThrows(IllegalArgumentException.class, () -> new HuffmanCompressor(1024, 0), "compressor numThreads=0");
        assertThrows(IllegalArgumentException.class, () -> new HuffmanDecompressor(0), "decompressor numThreads=0");

        Path tempIn = Files.createTempFile("huff-in-", ".bin");
        Path tempOut = Files.createTempFile("huff-out-", ".hc");
        try {
            Files.write(tempIn, "abc".getBytes(StandardCharsets.UTF_8));
            HuffmanCompressor compressor = new HuffmanCompressor();
            assertThrows(IllegalArgumentException.class, () -> compressor.compress(tempIn, tempOut, 0), "n=0");
            assertThrows(IllegalArgumentException.class, () -> compressor.compress(tempIn, tempOut, -5), "n=-5");
        } finally {
            Files.deleteIfExists(tempIn);
            Files.deleteIfExists(tempOut);
        }
    }

    private static void testMissingInputFile() throws IOException {
        Path missing = Path.of("definitely_nonexistent_file_123456789.bin");
        Path tempOut = Files.createTempFile("huff-miss-out-", ".bin");
        try {
            assertThrows(NoSuchFileException.class, () -> new HuffmanCompressor().compress(missing, tempOut, 1),
                    "Compressor on missing input file");
            assertThrows(IOException.class, () -> new HuffmanDecompressor().decompress(missing, tempOut),
                    "Decompressor on missing input file");
        } finally {
            Files.deleteIfExists(tempOut);
        }
    }

    private static void testCorruptedAndTruncatedInputs() throws IOException {
        HuffmanCompressor compressor = new HuffmanCompressor(128, 4);
        HuffmanDecompressor decompressor = new HuffmanDecompressor(4);

        Path orig = Files.createTempFile("huff-orig-", ".bin");
        Path comp = Files.createTempFile("huff-comp-", ".hc");
        Path bad = Files.createTempFile("huff-bad-", ".hc");
        Path out = Files.createTempFile("huff-out-", ".bin");

        try {
            // 1. Completely empty (0-byte) .hc file
            Files.write(bad, new byte[0]);
            assertThrows(EOFException.class, () -> decompressor.decompress(bad, out), "0-byte .hc file");

            // 2. Truncated multi-block .hc file (inside header and mid-file)
            byte[] payload = "abracadabra! abracadabra! testing truncation edge cases.".repeat(10)
                    .getBytes(StandardCharsets.UTF_8);
            Files.write(orig, payload);
            compressor.compress(orig, comp, 2);
            byte[] validBytes = Files.readAllBytes(comp);

            Files.write(bad, Arrays.copyOf(validBytes, 4));
            assertThrows(EOFException.class, () -> decompressor.decompress(bad, out), "Truncated header");

            Files.write(bad, Arrays.copyOf(validBytes, validBytes.length / 2));
            assertThrows(EOFException.class, () -> decompressor.decompress(bad, out), "Truncated mid-file");

            // 3. Truncated single-symbol .hc file
            byte[] repeated = new byte[500];
            Arrays.fill(repeated, (byte) 'Z');
            Files.write(orig, repeated);
            compressor.compress(orig, comp, 1);
            byte[] singleLeafValid = Files.readAllBytes(comp);
            Files.write(bad, Arrays.copyOf(singleLeafValid, singleLeafValid.length - 5));
            assertThrows(EOFException.class, () -> decompressor.decompress(bad, out), "Truncated single-leaf payload");

            // 4. Corrupted emptyFlag = 2
            Files.write(bad, new byte[]{2});
            assertThrows(IOException.class, () -> decompressor.decompress(bad, out), "Invalid emptyFlag=2");

            // 5. Corrupted byte-aligned header: n=0
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (DataOutputStream dos = new DataOutputStream(baos)) {
                dos.writeByte(0);
                dos.writeInt(0);   // invalid n
                dos.writeLong(10L);
                dos.writeInt(1);
                dos.writeInt(2);
            }
            Files.write(bad, baos.toByteArray());
            assertThrows(IOException.class, () -> decompressor.decompress(bad, out), "Header with n=0");

            // 6. Corrupted byte-aligned header: originalFileSize=-1
            baos.reset();
            try (DataOutputStream dos = new DataOutputStream(baos)) {
                dos.writeByte(0);
                dos.writeInt(1);
                dos.writeLong(-1L); // invalid size
                dos.writeInt(1);
                dos.writeInt(2);
            }
            Files.write(bad, baos.toByteArray());
            assertThrows(IOException.class, () -> decompressor.decompress(bad, out), "Header with negative size");

            // 7. Corrupted byte-aligned header: blockCount=0
            baos.reset();
            try (DataOutputStream dos = new DataOutputStream(baos)) {
                dos.writeByte(0);
                dos.writeInt(1);
                dos.writeLong(10L);
                dos.writeInt(0);   // invalid blockCount
                dos.writeInt(2);
            }
            Files.write(bad, baos.toByteArray());
            assertThrows(IOException.class, () -> decompressor.decompress(bad, out), "Header with blockCount=0");
        } finally {
            Files.deleteIfExists(orig);
            Files.deleteIfExists(comp);
            Files.deleteIfExists(bad);
            Files.deleteIfExists(out);
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private static byte[] assertRoundTrip(byte[] original, int n) throws IOException {
        Path origFile = Files.createTempFile("huff-orig-", ".bin");
        Path compFile = Files.createTempFile("huff-comp-", ".hc");
        Path decompFile = Files.createTempFile("huff-decomp-", ".bin");
        try {
            Files.write(origFile, original);
            new HuffmanCompressor().compress(origFile, compFile, n);
            new HuffmanDecompressor().decompress(compFile, decompFile);

            byte[] decompressed = Files.readAllBytes(decompFile);
            if (!Arrays.equals(original, decompressed)) {
                throw new AssertionError("Round-trip mismatch for size=" + original.length + ", n=" + n
                        + " (decompressed size=" + decompressed.length + ")");
            }
            return Files.readAllBytes(compFile);
        } finally {
            Files.deleteIfExists(origFile);
            Files.deleteIfExists(compFile);
            Files.deleteIfExists(decompFile);
        }
    }

    private static byte[] assertRoundTripWithConfig(byte[] original, int n, int targetBlockSize,
                                                    int compThreads, int decompThreads) throws IOException {
        Path origFile = Files.createTempFile("huff-cfg-orig-", ".bin");
        Path compFile = Files.createTempFile("huff-cfg-comp-", ".hc");
        Path decompFile = Files.createTempFile("huff-cfg-dec-", ".bin");
        try {
            Files.write(origFile, original);
            new HuffmanCompressor(targetBlockSize, compThreads).compress(origFile, compFile, n);
            new HuffmanDecompressor(decompThreads).decompress(compFile, decompFile);

            byte[] decompressed = Files.readAllBytes(decompFile);
            if (!Arrays.equals(original, decompressed)) {
                throw new AssertionError("Parallel round-trip mismatch for size=" + original.length
                        + ", n=" + n + ", blockSize=" + targetBlockSize
                        + ", compThreads=" + compThreads + ", decompThreads=" + decompThreads);
            }
            return Files.readAllBytes(compFile);
        } finally {
            Files.deleteIfExists(origFile);
            Files.deleteIfExists(compFile);
            Files.deleteIfExists(decompFile);
        }
    }

    private static void runTest(String name, ThrowingRunnable test) {
        try {
            test.run();
            passed++;
            System.out.println("[PASS] " + name);
        } catch (Throwable t) {
            failed++;
            System.out.println("[FAIL] " + name);
            t.printStackTrace(System.out);
        }
    }

    private static void assertEquals(int expected, int actual, String message) {
        if (expected != actual) {
            throw new AssertionError(message + " | expected: " + expected + ", actual: " + actual);
        }
    }

    private static void assertThrows(Class<? extends Throwable> expectedType, ThrowingRunnable action, String message) {
        try {
            action.run();
        } catch (Throwable t) {
            if (expectedType.isInstance(t)) {
                return;
            }
            throw new AssertionError(message + " | expected " + expectedType.getSimpleName()
                    + " but got " + t.getClass().getSimpleName() + ": " + t.getMessage(), t);
        }
        throw new AssertionError(message + " | expected " + expectedType.getSimpleName() + " but nothing was thrown");
    }
}
