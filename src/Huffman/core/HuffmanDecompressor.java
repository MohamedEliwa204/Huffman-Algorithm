package Huffman.core;

import Huffman.IO.BitInputStream;
import Huffman.model.CodeWord;
import Huffman.model.HuffmanNode;
import Huffman.model.Symbol;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

public class HuffmanDecompressor {

    private static final int IO_BUFFER_SIZE = 64 * 1024;

    public void decompress(Path inputPath, Path outputPath) throws IOException {
        try (BitInputStream bitIn = new BitInputStream(inputPath.toString());
             OutputStream out = new BufferedOutputStream(Files.newOutputStream(outputPath), IO_BUFFER_SIZE)) {

            int empty = bitIn.readBit();
            if (empty == -1) {
                throw new EOFException("Compressed file is empty or corrupted!");
            }
            if (empty == 1) {
                return; // Output file was already created empty and will close cleanly
            }

            // Read header: [n][originalFileSize][serialized tree]
            int n = bitIn.readInt();
            if (n < 1) {
                throw new IOException("Invalid chunk size in header: " + n);
            }
            long originalFileSize = bitIn.readLong();
            if (originalFileSize < 0) {
                throw new IOException("Invalid original file size in header: " + originalFileSize);
            }

            HuffmanNode root = HuffmanTreeCodec.deserializeTree(bitIn, n);

            // Decode symbols until we have written all originalFileSize bytes
            long remainingBytes = originalFileSize;
            while (remainingBytes > 0) {
                Symbol symbol = decodeNextSymbol(root, bitIn);
                int bytesToWrite = (int) Math.min(n, remainingBytes);
                symbol.writeTo(out, bytesToWrite);
                remainingBytes -= bytesToWrite;
            }
        }
    }

    private Symbol decodeNextSymbol(HuffmanNode root, BitInputStream bitIn) throws IOException {
        // Single-symbol file: compressor wrote 1 bit ('0') per chunk
        if (root.isLeaf()) {
            int bit = bitIn.readBit();
            if (bit == -1) {
                throw new EOFException("Unexpected EOF while decoding single-symbol stream!");
            }
            return root.getSymbol();
        }

        HuffmanNode current = root;
        while (!current.isLeaf()) {
            int bit = bitIn.readBit();
            if (bit == -1) {
                throw new EOFException("Unexpected EOF while decoding compressed data!");
            }
            current = (bit == 1) ? current.getRight() : current.getLeft();
        }
        return current.getSymbol();
    }
}
