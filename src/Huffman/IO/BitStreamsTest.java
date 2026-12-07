package Huffman.IO;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class BitStreamsTest {

    private static int passed = 0;
    private static int failed = 0;

    @FunctionalInterface
    interface ThrowingRunnable {
        void run() throws Exception;
    }

    public static void main(String[] args) {
        // --- BitInputStream tests ---
        runTest("BitInputStream: empty stream returns -1 and readBits(0) returns 0", BitStreamsTest::testInputEmptyStream);
        runTest("BitInputStream: single byte MSB-first ordering (10110010)", BitStreamsTest::testInputSingleByteMsbFirst);
        runTest("BitInputStream: signed byte values (0xFF, 0x80, 0x00, 0x7F)", BitStreamsTest::testInputSignedByteValues);
        runTest("BitInputStream: variable-width readBits across byte boundaries", BitStreamsTest::testInputCrossByteBoundaryReads);
        runTest("BitInputStream: readBits(31) all ones equals Integer.MAX_VALUE", BitStreamsTest::testInputMax31BitsAllOnes);
        runTest("BitInputStream: partial EOF mid-readBits returns -1", BitStreamsTest::testInputPartialEofMidReadBits);
        runTest("BitInputStream: invalid howManyBits throws IllegalArgumentException", BitStreamsTest::testInputInvalidBitCounts);
        runTest("BitInputStream: double close is safe and post-close reads throw IOException", BitStreamsTest::testInputCloseLifecycle);
        runTest("BitInputStream: File and String constructors", BitStreamsTest::testInputFileAndStringConstructors);

        // --- BitOutputStream tests ---
        runTest("BitOutputStream: EOF footer and padding for all buffer states (0..7 bits)", BitStreamsTest::testOutputEofFooterAllBufferStates);
        runTest("BitOutputStream: empty stream writes 1-byte footer (padding=5)", BitStreamsTest::testOutputEmptyStreamFooter);
        runTest("BitOutputStream: write(int) and writeBit(int) ignore upper bits", BitStreamsTest::testOutputUpperBitsIgnored);
        runTest("BitOutputStream: writeBits(32, value) including negative and 0xFFFFFFFF", BitStreamsTest::testOutputWrite32Bits);
        runTest("BitOutputStream: writeBits(0, value) is a no-op", BitStreamsTest::testOutputWriteZeroBits);
        runTest("BitOutputStream: mid-stream flush() does not inject EOF footer", BitStreamsTest::testOutputMidStreamFlush);
        runTest("BitOutputStream: invalid howManyBits throws IllegalArgumentException", BitStreamsTest::testOutputInvalidBitCounts);
        runTest("BitOutputStream: double close (and try-with-resources) writes footer once; post-close throws IOException", BitStreamsTest::testOutputCloseLifecycle);
        runTest("BitOutputStream: String fileName constructor", BitStreamsTest::testOutputStringConstructor);

        // --- Round-trip & stress tests ---
        runTest("Round-trip: mixed bit widths (1..31 bits) across bytes", BitStreamsTest::testRoundTripMixedWidths);
        runTest("Round-trip: large randomized stream (>16 KB, exceeds BufferedStream buffer)", BitStreamsTest::testRoundTripLargeRandomStream);

        System.out.println("\n========================================");
        System.out.printf("Results: %d passed, %d failed (total %d)%n", passed, failed, passed + failed);
        System.out.println("========================================");
        if (failed > 0) {
            System.exit(1);
        }
    }

    // =========================================================================
    // BitInputStream Tests
    // =========================================================================

    private static void testInputEmptyStream() throws IOException {
        try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(new byte[0]))) {
            assertEquals(0, bis.readBits(0), "readBits(0) on empty stream");
            assertEquals(-1, bis.readBit(), "readBit() on empty stream");
            assertEquals(-1, bis.read(), "read() on empty stream");
            assertEquals(-1, bis.readBits(5), "readBits(5) on empty stream");
        }
    }

    private static void testInputSingleByteMsbFirst() throws IOException {
        byte[] data = {(byte) 0b10110010};
        int[] expected = {1, 0, 1, 1, 0, 0, 1, 0};

        try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(data))) {
            for (int i = 0; i < expected.length; i++) {
                assertEquals(expected[i], bis.readBit(), "Bit at index " + i);
            }
            assertEquals(-1, bis.readBit(), "EOF after 8 bits");
            assertEquals(-1, bis.readBit(), "Repeated EOF read");
        }
    }

    private static void testInputSignedByteValues() throws IOException {
        byte[] data = {(byte) 0xFF, (byte) 0x80, (byte) 0x00, (byte) 0x7F};
        try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(data))) {
            assertEquals(0xFF, bis.read(), "0xFF should read as 255, not -1");
            assertEquals(0x80, bis.read(), "0x80 should read as 128, not -128");
            assertEquals(0x00, bis.read(), "0x00 should read as 0");
            assertEquals(0x7F, bis.read(), "0x7F should read as 127");
            assertEquals(-1, bis.read(), "EOF after 4 bytes");
        }
    }

    private static void testInputCrossByteBoundaryReads() throws IOException {
        // Bits: 101 | 10010 11 | 001010 0111 | 0001
        byte[] data = {
                (byte) 0b10110010,
                (byte) 0b11001010,
                (byte) 0b01110001
        };
        try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(data))) {
            assertEquals(0b101, bis.readBits(3), "First 3 bits");
            assertEquals(0b1001011, bis.readBits(7), "Next 7 bits crossing byte 0->1");
            assertEquals(0b0010100111, bis.readBits(10), "Next 10 bits crossing byte 1->2");
            assertEquals(0b0001, bis.readBits(4), "Final 4 bits");
            assertEquals(-1, bis.readBit(), "EOF after 24 bits");
        }
    }

    private static void testInputMax31BitsAllOnes() throws IOException {
        byte[] data = {(byte) 0xFF, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF};
        try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(data))) {
            assertEquals(Integer.MAX_VALUE, bis.readBits(31), "31 one-bits should be Integer.MAX_VALUE");
            assertEquals(1, bis.readBit(), "32nd bit should be 1");
            assertEquals(-1, bis.readBit(), "EOF after 32 bits");
        }
    }

    private static void testInputPartialEofMidReadBits() throws IOException {
        byte[] data = {(byte) 0b11010111};
        try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(data))) {
            assertEquals(0b11010, bis.readBits(5), "First 5 bits");
            // Only 3 bits remain, requesting 5 bits should hit EOF and return -1
            assertEquals(-1, bis.readBits(5), "Partial read past EOF should return -1");
        }
    }

    private static void testInputInvalidBitCounts() throws IOException {
        try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(new byte[]{0}))) {
            assertThrows(IllegalArgumentException.class, () -> bis.readBits(-1), "readBits(-1)");
            assertThrows(IllegalArgumentException.class, () -> bis.readBits(32), "readBits(32)");
            assertThrows(IllegalArgumentException.class, () -> bis.readBits(100), "readBits(100)");
        }
    }

    private static void testInputCloseLifecycle() throws IOException {
        BitInputStream bis = new BitInputStream(new ByteArrayInputStream(new byte[]{(byte) 0b10110010}));
        assertEquals(1, bis.readBit(), "Read 1 bit leaving 7 bits in internal buffer");

        bis.close();
        bis.close(); // Second close must be a no-op

        assertThrows(IOException.class, bis::readBit, "readBit() after close()");
        assertThrows(IOException.class, bis::read, "read() after close()");
        assertThrows(IOException.class, () -> bis.readBits(0), "readBits(0) after close()");
    }

    private static void testInputFileAndStringConstructors() throws IOException {
        Path temp = Files.createTempFile("bit-in-test-", ".bin");
        try {
            Files.write(temp, new byte[]{(byte) 0b11001010});

            try (BitInputStream bisFile = new BitInputStream(temp.toFile())) {
                assertEquals(0b11001010, bisFile.read(), "Read via File constructor");
                assertEquals(-1, bisFile.readBit(), "EOF via File constructor");
            }

            try (BitInputStream bisStr = new BitInputStream(temp.toString())) {
                assertEquals(0b1100, bisStr.readBits(4), "Upper nibble via String constructor");
                assertEquals(0b1010, bisStr.readBits(4), "Lower nibble via String constructor");
                assertEquals(-1, bisStr.readBit(), "EOF via String constructor");
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    // =========================================================================
    // BitOutputStream Tests
    // =========================================================================

    private static void testOutputEofFooterAllBufferStates() throws IOException {
        // Test writing 0..7 data bits (and also 8..15 data bits) to verify every buffer state
        for (int numBits = 0; numBits <= 15; numBits++) {
            int bitsInLastBuffer = numBits % 8;
            int expectedPadding = (bitsInLastBuffer <= 5) ? (5 - bitsInLastBuffer) : (13 - bitsInLastBuffer);
            int expectedTotalBits = numBits + expectedPadding + 3;
            assertEquals(0, expectedTotalBits % 8, "Total bits must be byte-aligned for numBits=" + numBits);

            // Build deterministic bit pattern (all 1s so padding 0s are clearly distinguishable)
            int pattern = (numBits == 0) ? 0 : ((1 << numBits) - 1);

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            try (BitOutputStream bos = new BitOutputStream(baos)) {
                bos.writeBits(numBits, pattern);
            }

            byte[] written = baos.toByteArray();
            assertEquals(expectedTotalBits / 8, written.length,
                    "Output byte count for numBits=" + numBits);

            // Verify exact bit layout: [numBits data bits][expectedPadding zero bits][3-bit padding value]
            try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(written))) {
                assertEquals(pattern, bis.readBits(numBits), "Data bits for numBits=" + numBits);
                assertEquals(0, bis.readBits(expectedPadding), "Zero padding bits for numBits=" + numBits);
                assertEquals(expectedPadding, bis.readBits(3), "3-bit footer value for numBits=" + numBits);
                assertEquals(-1, bis.readBit(), "Exact EOF after footer for numBits=" + numBits);
            }
        }
    }

    private static void testOutputEmptyStreamFooter() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (BitOutputStream bos = new BitOutputStream(baos)) {
            // Write nothing
        }
        byte[] bytes = baos.toByteArray();
        assertEquals(1, bytes.length, "Empty BitOutputStream writes 1 footer byte");
        // 5 zero padding bits + 3-bit value 5 (101) = 00000101 = 5
        assertEquals(0b00000101, bytes[0] & 0xFF, "Empty stream footer byte should be 00000101");
    }

    private static void testOutputUpperBitsIgnored() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (BitOutputStream bos = new BitOutputStream(baos)) {
            bos.write(0x1AB);       // Should only write 0xAB (10101011)
            bos.writeBit(0b101);    // Should write 1
            bos.writeBit(0b100);    // Should write 0
            bos.writeBits(3, 0xFF); // Should write 111
        }
        try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            assertEquals(0xAB, bis.read(), "write(0x1AB) writes low 8 bits");
            assertEquals(1, bis.readBit(), "writeBit(0b101) writes LSB 1");
            assertEquals(0, bis.readBit(), "writeBit(0b100) writes LSB 0");
            assertEquals(0b111, bis.readBits(3), "writeBits(3, 0xFF) writes low 3 bits");
        }
    }

    private static void testOutputWrite32Bits() throws IOException {
        int[] values = {0xFFFFFFFF, Integer.MIN_VALUE, Integer.MAX_VALUE, 0x12345678, 0};
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (BitOutputStream bos = new BitOutputStream(baos)) {
            for (int v : values) {
                bos.writeBits(32, v);
            }
        }
        try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            for (int expected : values) {
                int high16 = bis.readBits(16);
                int low16 = bis.readBits(16);
                int actual = (high16 << 16) | low16;
                assertEquals(expected, actual, "32-bit value 0x" + Integer.toHexString(expected));
            }
        }
    }

    private static void testOutputWriteZeroBits() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (BitOutputStream bos = new BitOutputStream(baos)) {
            bos.writeBits(0, 0xFFFFFFFF);
            bos.writeBits(4, 0b1010);
            bos.writeBits(0, 0x12345678);
            bos.writeBits(4, 0b0101);
        }
        byte[] bytes = baos.toByteArray();
        assertEquals(2, bytes.length, "1 data byte + 1 footer byte");
        assertEquals(0b10100101, bytes[0] & 0xFF, "writeBits(0) must not emit any bits");
    }

    private static void testOutputMidStreamFlush() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (BitOutputStream bos = new BitOutputStream(baos)) {
            bos.writeBits(3, 0b101);
            bos.flush(); // Must NOT inject EOF footer here!
            bos.writeBits(5, 0b01100);
            bos.flush(); // Byte 10101100 should now be flushed to baos
            assertEquals(1, baos.size(), "Completed byte should be flushed to underlying stream");
            assertEquals(0b10101100, baos.toByteArray()[0] & 0xFF, "Flushed byte content");
        }
        // After close, footer byte is appended cleanly (total 2 bytes)
        byte[] all = baos.toByteArray();
        assertEquals(2, all.length, "Total bytes after close");
        assertEquals(0b10101100, all[0] & 0xFF, "Data byte intact");
        assertEquals(0b00000101, all[1] & 0xFF, "Footer byte at end");
    }

    private static void testOutputInvalidBitCounts() throws IOException {
        try (BitOutputStream bos = new BitOutputStream(new ByteArrayOutputStream())) {
            assertThrows(IllegalArgumentException.class, () -> bos.writeBits(-1, 0), "writeBits(-1, 0)");
            assertThrows(IllegalArgumentException.class, () -> bos.writeBits(33, 0), "writeBits(33, 0)");
            assertThrows(IllegalArgumentException.class, () -> bos.writeBits(100, 0), "writeBits(100, 0)");
        }
    }

    private static void testOutputCloseLifecycle() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        BitOutputStream bosRef;
        try (BitOutputStream bos = new BitOutputStream(baos)) {
            bosRef = bos;
            bos.writeBits(3, 0b101);
            bos.close(); // Explicit close inside try-with-resources -> close() will run twice!
        }

        // Verify footer was written ONLY ONCE (3 data bits + 2 padding + 3 footer = 1 byte)
        byte[] bytes = baos.toByteArray();
        assertEquals(1, bytes.length, "Double close must write footer only once");
        assertEquals(0b10100010, bytes[0] & 0xFF, "Byte should be 101_00_010");

        // All write/flush operations after close must throw IOException
        assertThrows(IOException.class, () -> bosRef.writeBit(1), "writeBit() after close()");
        assertThrows(IOException.class, () -> bosRef.write(0x55), "write() after close()");
        assertThrows(IOException.class, () -> bosRef.writeBits(0, 0), "writeBits(0) after close()");
        assertThrows(IOException.class, bosRef::flush, "flush() after close()");
    }

    private static void testOutputStringConstructor() throws IOException {
        Path temp = Files.createTempFile("bit-out-test-", ".bin");
        try {
            try (BitOutputStream bos = new BitOutputStream(temp.toString())) {
                bos.writeBits(5, 0b10110);
            }
            try (BitInputStream bis = new BitInputStream(temp.toString())) {
                assertEquals(0b10110, bis.readBits(5), "Data bits written via String constructor");
                assertEquals(0b000, bis.readBits(3), "Footer (padding=0) for 5 data bits");
                assertEquals(-1, bis.readBit(), "EOF");
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    // =========================================================================
    // Round-Trip & Stress Tests
    // =========================================================================

    private static void testRoundTripMixedWidths() throws IOException {
        int[] widths = {1, 2, 3, 5, 7, 8, 11, 13, 19, 24, 31};
        int[] values = {
                0b1,
                0b10,
                0b101,
                0b11001,
                0b1010101,
                0b11110000,
                0b10110011101,
                0b1100101010111,
                0x5A3C7,
                0xABCDEF,
                0x5F3A9C1E
        };

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (BitOutputStream bos = new BitOutputStream(baos)) {
            for (int i = 0; i < widths.length; i++) {
                bos.writeBits(widths[i], values[i]);
            }
        }

        try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            for (int i = 0; i < widths.length; i++) {
                assertEquals(values[i], bis.readBits(widths[i]),
                        "Chunk " + i + " (" + widths[i] + " bits)");
            }
        }
    }

    private static void testRoundTripLargeRandomStream() throws IOException {
        Random rng = new Random(42L);
        int numChunks = 10_000; // ~160,000 bits (~20 KB > 8 KB default BufferedStream size)
        List<Integer> widths = new ArrayList<>(numChunks);
        List<Integer> values = new ArrayList<>(numChunks);
        long totalDataBits = 0;

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (BitOutputStream bos = new BitOutputStream(baos)) {
            for (int i = 0; i < numChunks; i++) {
                int w = 1 + rng.nextInt(31); // 1..31 bits
                int mask = (w == 31) ? Integer.MAX_VALUE : ((1 << w) - 1);
                int v = rng.nextInt() & mask;
                widths.add(w);
                values.add(v);
                bos.writeBits(w, v);
                totalDataBits += w;
            }
        }

        try (BitInputStream bis = new BitInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            for (int i = 0; i < numChunks; i++) {
                int actual = bis.readBits(widths.get(i));
                if (actual != values.get(i)) {
                    throw new AssertionError("Mismatch at chunk " + i + " (width=" + widths.get(i)
                            + "): expected " + values.get(i) + ", got " + actual);
                }
            }
            // Verify trailing EOF footer matches totalDataBits
            int bitsInLastBuffer = (int) (totalDataBits % 8);
            int expectedPadding = (bitsInLastBuffer <= 5) ? (5 - bitsInLastBuffer) : (13 - bitsInLastBuffer);
            assertEquals(0, bis.readBits(expectedPadding), "Stress test trailing zero padding");
            assertEquals(expectedPadding, bis.readBits(3), "Stress test 3-bit footer");
            assertEquals(-1, bis.readBit(), "Stress test EOF");
        }
    }

    // =========================================================================
    // Tiny Assertion Helpers
    // =========================================================================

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
            throw new AssertionError(message + " | expected: " + expected + " (0b" + Integer.toBinaryString(expected)
                    + "), actual: " + actual + " (0b" + Integer.toBinaryString(actual) + ")");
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
