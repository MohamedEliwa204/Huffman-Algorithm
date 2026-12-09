package Huffman.core;

import Huffman.IO.BitInputStream;
import Huffman.IO.BitOutputStream;
import Huffman.model.CodeWord;
import Huffman.model.HuffmanNode;
import Huffman.model.Symbol;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class HuffmanCompressor {
    private static final int IO_BUFFER_SIZE = 64 * 1024; // 64 KB
    public  void compress(Path inputPath, Path outputPath, int n) throws IOException {
        if (n < 1){
            throw new IllegalArgumentException("n must be greater than or equal 1!");
        }
        long fileSize = Files.size(inputPath);
        try (BitOutputStream bitOut = new BitOutputStream(outputPath.toString())) {
            if (fileSize == 0) {
                bitOut.writeBit(1); // empty flag
                return;
            }

            // Pass 1: count frequencies of n-byte chunks
            Map<Symbol, Long> freq;
            try (InputStream in = new BufferedInputStream(Files.newInputStream(inputPath), IO_BUFFER_SIZE)) {
                freq = countfreqs(in, n);
            }

            HuffmanNode root = HuffmanTreeCodec.buildTree(freq);
            Map<Symbol, CodeWord> table = HuffmanTreeCodec.buildCodeTable(root);

            // Write header: [empty=0][n][originalFileSize][serialized tree]
            bitOut.writeBit(0);
            bitOut.writeInt(n);
            bitOut.writeLong(fileSize);
            HuffmanTreeCodec.serializeTree(root, bitOut);

            // Pass 2: encode every n-byte chunk (zero-padding the final partial chunk)
            try (InputStream in = new BufferedInputStream(Files.newInputStream(inputPath), IO_BUFFER_SIZE)) {
                byte[] buffer = new byte[n];
                while (readNextChunk(in, buffer)) {
                    CodeWord code = table.get(new Symbol(buffer));
                    bitOut.writeBits(code.getLength(), code.getPattern());
                }
            }
        }

    }
    private Map<Symbol, Long> countfreqs(InputStream in, int n) throws IOException {
        Map<Symbol, Long> freq = new HashMap<>();
        byte[] buffer = new byte[n];
        while (readNextChunk(in, buffer)) {
            Symbol symbol = new Symbol(buffer);
            freq.merge(symbol, 1L, Long::sum);
        }
        return freq;
    }
    private boolean readNextChunk(InputStream in, byte[] buffer) throws IOException {
        int offset = 0;
        while (offset < buffer.length) {
            int read = in.read(buffer, offset, buffer.length - offset);
            if (read == -1) {
                break;
            }
            offset += read;
        }
        if (offset == 0) {
            return false; // true EOF
        }
        if (offset < buffer.length) {
            Arrays.fill(buffer, offset, buffer.length, (byte) 0);
        }
        return true;
    }
}
