package Huffman.IO;

import java.io.*;

public class BitInputStream extends InputStream implements AutoCloseable{

    private InputStream in;
    private int currentByte;
    private int remainingBits;
    private boolean closed = false;
    public BitInputStream(InputStream in){
        this.in = new BufferedInputStream(in);
        remainingBits = 0;
    }
    public BitInputStream(File file) throws IOException {
        this(new FileInputStream(file));
    }
    public BitInputStream(String fileName) throws IOException {
        this(new File(fileName));
    }

    @Override
    public int read() throws IOException {

        return readBits(8);
    }

    public int readBit() throws IOException {
        return readBits(1);
    }
    public int readBits(int howManyBits) throws IOException {
        if (closed) {
            throw new IOException("Stream is closed");
        }
        if (howManyBits < 0 || howManyBits > 31) {
            throw new IllegalArgumentException("howManyBits must be between 0 and 32");
        }
        int result = 0;
        while( howManyBits > 0){
            if (remainingBits == 0) {
                currentByte = in.read();
                if (currentByte == -1) {
                    return -1; // EOF reached
                }
                remainingBits = 8;
            }
            remainingBits--;
            int bit = (currentByte >> remainingBits) & 1;
            result = (result << 1) | bit;
            howManyBits--;
        }
        return result;
    }
    @Override
    public void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        remainingBits = 0;
        if (in != null) {
            in.close();
        }
    }
}
