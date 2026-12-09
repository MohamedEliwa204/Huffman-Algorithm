package Huffman.IO;

import java.io.*;

public class BitOutputStream extends OutputStream implements AutoCloseable{
    private final OutputStream out;
    private int currentByte;
    private int remainingBits;
    private boolean closed = false;
    public BitOutputStream(OutputStream out){
        this.out = new BufferedOutputStream(out);
        currentByte = 0;
        remainingBits = 8;
    }

    public BitOutputStream(String fileName) throws FileNotFoundException {
        this(new FileOutputStream(new File(fileName)));
    }

    @Override
    public void write(int b) throws IOException {
        this.writeBits(8, b);
    }

    @Override
    public void close() throws IOException {
        if (closed) {
            return; // Safe to call close() multiple times
        }
        try {
            writeEofFooter();
            this.out.flush();
        } finally {
            closed = true;
            this.out.close();
        }
    }

    public void flush() throws IOException {
        if (closed) {
            throw new IOException("Stream is closed");
        }
        this.out.flush();
    }

    public void writeBits(int howManyBits, int value) throws IOException {
        if (howManyBits < 0 || howManyBits > 32) {
            throw new IllegalArgumentException("howManyBits must be between 0 and 32");
        }
        writeBits(howManyBits, (long) value);
    }

    public void writeBits(int howManyBits, long value) throws IOException {
        if (closed) {
            throw new IOException("Stream is closed");
        }
        if (howManyBits < 0 || howManyBits > 64) {
            throw new IllegalArgumentException("howManyBits must be between 0 and 64");
        }
        while (howManyBits > 0) {
            howManyBits--;
            int bit = (int) ((value >>> howManyBits) & 1L);
            remainingBits--;
            currentByte = currentByte | (bit << remainingBits);
            if (remainingBits == 0) {
                out.write(currentByte);
                currentByte = 0;
                remainingBits = 8;
            }
        }
    }

    public void writeInt(int value) throws IOException {
        writeBits(32, value);
    }

    public void writeLong(long value) throws IOException {
        writeBits(64, value);
    }
    private void writeEofFooter() throws IOException {
        int bitsInBuffer = 8 - remainingBits;
        int padding = (bitsInBuffer <= 5) ? (5 - bitsInBuffer) : (13 - bitsInBuffer);
        writeBits(padding, 0);
        writeBits(3, padding);
    }
    public void writeBit(int value) throws IOException {
        this.writeBits(1, value);
    }
}
