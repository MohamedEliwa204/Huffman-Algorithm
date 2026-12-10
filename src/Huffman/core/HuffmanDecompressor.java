package Huffman.core;

import Huffman.IO.BitInputStream;
import Huffman.model.HuffmanNode;
import Huffman.model.Symbol;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.concurrent.*;

public class HuffmanDecompressor {

    private static final int IO_BUFFER_SIZE = 64 * 1024;
    private final int numThreads;

    public HuffmanDecompressor() {
        this(defaultMaxThreads());
    }

    public HuffmanDecompressor(int numThreads) {
        if (numThreads < 1) {
            throw new IllegalArgumentException("numThreads must be >= 1");
        }
        this.numThreads = numThreads;
    }

    private static int defaultMaxThreads() {
        int cores = Runtime.getRuntime().availableProcessors();
        return Math.max(1, (int) Math.ceil(cores * 0.75));
    }

    public void decompress(Path inputPath, Path outputPath) throws IOException {
        try (DataInputStream dis = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(inputPath), IO_BUFFER_SIZE));
             OutputStream out = new BufferedOutputStream(
                     Files.newOutputStream(outputPath), IO_BUFFER_SIZE)) {

            int emptyFlag = dis.read();
            if (emptyFlag == -1) throw new EOFException("Compressed file is empty or corrupted!");
            if (emptyFlag == 1) return;
            if (emptyFlag != 0) throw new IOException("Invalid empty flag: " + emptyFlag);

            // 1. Read header & deserialize the shared Huffman tree
            int n = dis.readInt();
            long originalFileSize = dis.readLong();
            int blockCount = dis.readInt();
            int treeLength = dis.readInt();
            if (n < 1 || originalFileSize < 0 || blockCount < 1 || treeLength < 1) {
                throw new IOException("Corrupted file header!");
            }

            byte[] treeBytes = new byte[treeLength];
            dis.readFully(treeBytes);
            HuffmanNode root;
            try (BitInputStream treeIn = new BitInputStream(new ByteArrayInputStream(treeBytes))) {
                root = HuffmanTreeCodec.deserializeTree(treeIn, n);
            }

            // 2. Decode all blocks (cap workers to blockCount to avoid idle threads)
            int effectiveThreads = Math.min(numThreads, blockCount);
            long totalWritten = (effectiveThreads == 1)
                    ? decodeSequential(dis, out, blockCount, n, root)
                    : decodeParallel(dis, out, blockCount, n, root, effectiveThreads);

            // 3. Sanity check
            if (totalWritten != originalFileSize) {
                throw new IOException("Size mismatch: expected " + originalFileSize + ", got " + totalWritten);
            }
        }
    }

    private long decodeSequential(DataInputStream dis, OutputStream out,
                                  int blockCount, int n, HuffmanNode root) throws IOException {
        long total = 0;
        for (int i = 0; i < blockCount; i++) {
            int origBytes = dis.readInt();
            int compBytesLen = dis.readInt();
            if (origBytes < 1 || compBytesLen < 1) throw new IOException("Corrupted block header!");
            byte[] compBytes = new byte[compBytesLen];
            dis.readFully(compBytes);

            byte[] decoded = decodeBlock(compBytes, origBytes, n, root);
            out.write(decoded);
            total += decoded.length;
        }
        return total;
    }

    private long decodeParallel(DataInputStream dis, OutputStream out,
                                int blockCount, int n, HuffmanNode root, int threads) throws IOException {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        Queue<Future<byte[]>> inFlight = new ArrayDeque<>(threads);
        long total = 0;
        try {
            for (int i = 0; i < blockCount; i++) {
                int origBytes = dis.readInt();
                int compBytesLen = dis.readInt();
                if (origBytes < 1 || compBytesLen < 1) throw new IOException("Corrupted block header!");
                byte[] compBytes = new byte[compBytesLen];
                dis.readFully(compBytes);

                inFlight.add(pool.submit(() -> decodeBlock(compBytes, origBytes, n, root)));
                if (inFlight.size() >= threads) {
                    byte[] decoded = unwrap(inFlight.poll());
                    out.write(decoded);
                    total += decoded.length;
                }
            }
            while (!inFlight.isEmpty()) {
                byte[] decoded = unwrap(inFlight.poll());
                out.write(decoded);
                total += decoded.length;
            }
            return total;
        } finally {
            pool.shutdownNow();
        }
    }

    private static byte[] decodeBlock(byte[] compBytes, int origBytes, int n,
                                      HuffmanNode root) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(origBytes);
        try (BitInputStream bitIn = new BitInputStream(new ByteArrayInputStream(compBytes))) {
            int remaining = origBytes;
            while (remaining > 0) {
                Symbol symbol = decodeNextSymbol(root, bitIn);
                int toWrite = Math.min(n, remaining);
                symbol.writeTo(baos, toWrite);
                remaining -= toWrite;
            }
        }
        return baos.toByteArray();
    }

    private static Symbol decodeNextSymbol(HuffmanNode root, BitInputStream bitIn) throws IOException {
        if (root.isLeaf()) {
            if (bitIn.readBit() == -1) throw new EOFException("Truncated single-symbol block!");
            return root.getSymbol();
        }
        HuffmanNode curr = root;
        while (!curr.isLeaf()) {
            int bit = bitIn.readBit();
            if (bit == -1) throw new EOFException("Truncated compressed block!");
            curr = (bit == 1) ? curr.getRight() : curr.getLeft();
        }
        return curr.getSymbol();
    }

    private static byte[] unwrap(Future<byte[]> future) throws IOException {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Decompression interrupted", e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof IOException ioe) throw ioe;
            if (e.getCause() instanceof RuntimeException re) throw re;
            throw new IOException("Worker failed during decompression", e.getCause());
        }
    }
}