package Huffman.core;

import Huffman.IO.BitOutputStream;
import Huffman.model.CodeWord;
import Huffman.model.HuffmanNode;
import Huffman.model.Symbol;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class HuffmanCompressor {
    private static final int IO_BUFFER_SIZE = 64 * 1024; // 64 KB
    private final int targetBlockSize; // 0 means auto-select based on fileSize
    private final int numThreads;

    private record RawBlock(byte[] data, int length) {}
    private record EncodedBlock(int origBytes, byte[] compBytes) {}

    public HuffmanCompressor() {
        this.targetBlockSize = 0; // adaptive
        this.numThreads = defaultMaxThreads();
    }

    public HuffmanCompressor(int targetBlockSize, int numThreads) {
        if (targetBlockSize < 1) {
            throw new IllegalArgumentException("targetBlockSize must be >= 1");
        }
        if (numThreads < 1) {
            throw new IllegalArgumentException("numThreads must be >= 1");
        }
        this.targetBlockSize = targetBlockSize;
        this.numThreads = numThreads;
    }

    private static int defaultMaxThreads() {
        int cores = Runtime.getRuntime().availableProcessors();
        return Math.max(1, (int) Math.ceil(cores * 0.75));
    }

    private static int chooseBlockSize(long fileSize) {
        if (fileSize < 512L * 1024)        return (int) Math.max(1L, fileSize); // < 512 KB -> 1 block (1 thread)
        if (fileSize < 8L * 1024 * 1024)   return 512 * 1024;                   // 512 KB..8 MB -> 512 KB blocks
        if (fileSize < 64L * 1024 * 1024)  return 2 * 1024 * 1024;              // 8..64 MB -> 2 MB blocks
        return 4 * 1024 * 1024;                                                 // >= 64 MB -> 4 MB blocks
    }

    public void compress(Path inputPath, Path outputPath, int n) throws IOException {
        if (n < 1) {
            throw new IllegalArgumentException("n must be greater than or equal 1!");
        }
        long fileSize = Files.size(inputPath);
        try (DataOutputStream dos = new DataOutputStream(
                new BufferedOutputStream(Files.newOutputStream(outputPath), IO_BUFFER_SIZE))) {

            if (fileSize == 0) {
                dos.writeByte(1); // empty flag
                return;
            }

            // Pick target block size adaptively (unless explicitly set) and align to a multiple of n
            int chosenTarget = (targetBlockSize > 0) ? targetBlockSize : chooseBlockSize(fileSize);
            int blockSize = (n >= chosenTarget) ? n : (chosenTarget / n) * n;
            int blockCount = (int) ((fileSize + blockSize - 1) / blockSize);
            int effectiveThreads = Math.min(numThreads, blockCount);

            ExecutorService pool = (effectiveThreads > 1) ? Executors.newFixedThreadPool(effectiveThreads) : null;
            try {
                // Pass 1: count frequencies across all blocks -> 1 global frequency map
                Map<Symbol, Long> freq = countFrequencies(inputPath, n, blockSize, effectiveThreads, pool);

                HuffmanNode root = HuffmanTreeCodec.buildTree(freq);
                Map<Symbol, CodeWord> table = HuffmanTreeCodec.buildCodeTable(root);

                // Serialize the shared Huffman tree into its own byte[]
                byte[] treeBytes = serializeTreeToBytes(root);

                // Write byte-aligned header
                dos.writeByte(0);               // not empty
                dos.writeInt(n);                // chunk size
                dos.writeLong(fileSize);        // exact original byte count
                dos.writeInt(blockCount);       // number of independent blocks
                dos.writeInt(treeBytes.length); // serialized tree length
                dos.write(treeBytes);           // serialized tree bytes

                // Pass 2: encode each block (in parallel if >1 thread) and write in exact order
                encodeAndWriteBlocks(inputPath, dos, n, blockSize, effectiveThreads, table, pool);
            } finally {
                if (pool != null) {
                    pool.shutdownNow();
                }
            }
        }
    }

    private Map<Symbol, Long> countFrequencies(Path inputPath, int n, int blockSize,
                                               int maxInFlight, ExecutorService pool) throws IOException {
        Map<Symbol, Long> globalFreq = new HashMap<>();

        try (InputStream in = new BufferedInputStream(Files.newInputStream(inputPath), IO_BUFFER_SIZE)) {
            if (pool == null) {
                RawBlock block;
                while ((block = readBlock(in, blockSize)) != null) {
                    mergeFreq(globalFreq, countBlock(block.data(), block.length(), n));
                }
                return globalFreq;
            }

            Queue<Future<Map<Symbol, Long>>> inFlight = new ArrayDeque<>(maxInFlight);
            RawBlock block;
            while ((block = readBlock(in, blockSize)) != null) {
                final RawBlock current = block;
                inFlight.add(pool.submit(() -> countBlock(current.data(), current.length(), n)));
                if (inFlight.size() >= maxInFlight) {
                    mergeFreq(globalFreq, unwrapFuture(inFlight.poll()));
                }
            }
            while (!inFlight.isEmpty()) {
                mergeFreq(globalFreq, unwrapFuture(inFlight.poll()));
            }
        }
        return globalFreq;
    }

    private void encodeAndWriteBlocks(Path inputPath, DataOutputStream dos, int n, int blockSize,
                                      int maxInFlight, Map<Symbol, CodeWord> table,
                                      ExecutorService pool) throws IOException {
        try (InputStream in = new BufferedInputStream(Files.newInputStream(inputPath), IO_BUFFER_SIZE)) {
            if (pool == null) {
                RawBlock block;
                while ((block = readBlock(in, blockSize)) != null) {
                    writeEncodedBlock(dos, encodeBlock(block.data(), block.length(), n, table));
                }
                return;
            }

            Queue<Future<EncodedBlock>> inFlight = new ArrayDeque<>(maxInFlight);
            RawBlock block;
            while ((block = readBlock(in, blockSize)) != null) {
                final RawBlock current = block;
                inFlight.add(pool.submit(() -> encodeBlock(current.data(), current.length(), n, table)));
                if (inFlight.size() >= maxInFlight) {
                    writeEncodedBlock(dos, unwrapFuture(inFlight.poll()));
                }
            }
            while (!inFlight.isEmpty()) {
                writeEncodedBlock(dos, unwrapFuture(inFlight.poll()));
            }
        }
    }

    private static Map<Symbol, Long> countBlock(byte[] data, int length, int n) {
        Map<Symbol, Long> localFreq = new HashMap<>();
        for (int offset = 0; offset < length; offset += n) {
            Symbol symbol = extractSymbol(data, offset, length, n);
            localFreq.merge(symbol, 1L, Long::sum);
        }
        return localFreq;
    }

    private static EncodedBlock encodeBlock(byte[] data, int length, int n,
                                            Map<Symbol, CodeWord> table) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream(Math.max(64, length / 2));
        try (BitOutputStream bitOut = new BitOutputStream(baos)) {
            for (int offset = 0; offset < length; offset += n) {
                Symbol symbol = extractSymbol(data, offset, length, n);
                CodeWord code = table.get(symbol);
                bitOut.writeBits(code.getLength(), code.getPattern());
            }
        }
        return new EncodedBlock(length, baos.toByteArray());
    }

    private static Symbol extractSymbol(byte[] data, int offset, int length, int n) {
        if (offset + n <= length) {
            return new Symbol(data, offset, n);
        }
        // Final partial chunk in the last block -> zero-pad to length n
        byte[] padded = new byte[n];
        System.arraycopy(data, offset, padded, 0, length - offset);
        return new Symbol(padded);
    }

    private static byte[] serializeTreeToBytes(HuffmanNode root) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (BitOutputStream bitOut = new BitOutputStream(baos)) {
            HuffmanTreeCodec.serializeTree(root, bitOut);
        }
        return baos.toByteArray();
    }

    private static void writeEncodedBlock(DataOutputStream dos, EncodedBlock block) throws IOException {
        dos.writeInt(block.origBytes());
        dos.writeInt(block.compBytes().length);
        dos.write(block.compBytes());
    }

    private static RawBlock readBlock(InputStream in, int maxBytes) throws IOException {
        byte[] buffer = new byte[maxBytes];
        int offset = 0;
        while (offset < maxBytes) {
            int read = in.read(buffer, offset, maxBytes - offset);
            if (read == -1) {
                break;
            }
            offset += read;
        }
        return (offset == 0) ? null : new RawBlock(buffer, offset);
    }

    private static void mergeFreq(Map<Symbol, Long> globalFreq, Map<Symbol, Long> localFreq) {
        localFreq.forEach((symbol, count) -> globalFreq.merge(symbol, count, Long::sum));
    }

    private static <T> T unwrapFuture(Future<T> future) throws IOException {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Compression interrupted", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof IOException ioe) throw ioe;
            if (cause instanceof RuntimeException re) throw re;
            throw new IOException("Worker failed during compression", cause);
        }
    }
}