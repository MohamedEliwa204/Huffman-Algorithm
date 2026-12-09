package Huffman.model;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Objects;

public final class Symbol {
    private final byte[] bytes;
    private final int hash;

    public Symbol(byte[] buffer) {
        this(Objects.requireNonNull(buffer, "buffer must not be null"), 0, buffer.length);
    }

    public Symbol(byte[] buffer, int length) {
        this(buffer, 0, length);
    }

    public Symbol(byte[] buffer, int offset, int length) {
        Objects.requireNonNull(buffer, "buffer must not be null");
        if (offset < 0 || length < 0 || offset > buffer.length - length) {
            throw new IllegalArgumentException(
                    "Invalid range: offset=" + offset + ", length=" + length + ", buffer.length=" + buffer.length);
        }
        this.bytes = Arrays.copyOfRange(buffer, offset, offset + length);
        this.hash = Arrays.hashCode(this.bytes);
    }

    public int length() {
        return bytes.length;
    }
    public byte byteAt(int index) {
        return bytes[index];
    }

    public void writeTo(OutputStream out) throws IOException {
        out.write(bytes);
    }

    public void writeTo(OutputStream out, int length) throws IOException {
        if (length < 0 || length > bytes.length) {
            throw new IllegalArgumentException("Invalid length: " + length + " (symbol length=" + bytes.length + ")");
        }
        out.write(bytes, 0, length);
    }
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Symbol other)) {
            return false;
        }
        if (this.hash != other.hash) {
            return false;
        }
        return Arrays.equals(this.bytes, other.bytes);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return Arrays.toString(bytes);
    }
}
