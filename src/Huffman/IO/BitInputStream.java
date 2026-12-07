package Huffman.IO;

import java.io.IOException;
import java.io.InputStream;

public class BitInputStream extends InputStream implements AutoCloseable{

    @Override
    public int read() throws IOException {
        return 0;
    }

    @Override
    public void close() {

    }
}
