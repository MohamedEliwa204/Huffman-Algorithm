package Huffman;

import Huffman.core.HuffmanCompressor;
import Huffman.core.HuffmanDecompressor;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Main {

    private static final String STUDENT_ID = "23010763";

    public static void main(String[] args) {
        if (args.length < 2) {
            printUsage();
            System.exit(1);
        }

        String mode = args[0].trim();
        Path inputPath = Paths.get(args[1]);

        if (!Files.exists(inputPath) || !Files.isRegularFile(inputPath)) {
            System.err.println("Error: Input file does not exist or is not a regular file: " + inputPath);
            System.exit(1);
        }

        try {
            if ("c".equals(mode)) {
                if (args.length < 3) {
                    System.err.println("Error: Missing chunk size <n> for compression.");
                    printUsage();
                    System.exit(1);
                }
                int n;
                try {
                    n = Integer.parseInt(args[2].trim());
                } catch (NumberFormatException e) {
                    System.err.println("Error: n must be a valid integer, got: " + args[2]);
                    System.exit(1);
                    return;
                }
                if (n < 1) {
                    System.err.println("Error: n must be >= 1, got: " + n);
                    System.exit(1);
                }

                Path outputPath = buildCompressedOutputPath(inputPath, n);
                long originalSize = Files.size(inputPath);

                long startTime = System.nanoTime();
                new HuffmanCompressor().compress(inputPath, outputPath, n);
                long elapsedNanos = System.nanoTime() - startTime;

                long compressedSize = Files.size(outputPath);
                double ratio = (originalSize == 0) ? 0.0 : ((double) compressedSize / originalSize);
                double elapsedMs = elapsedNanos / 1_000_000.0;

                System.out.println("Output file       : " + outputPath.toAbsolutePath());
                System.out.println("Original size     : " + originalSize + " bytes");
                System.out.println("Compressed size   : " + compressedSize + " bytes");
                System.out.printf("Compression ratio : %.6f (%.2f%%)%n", ratio, ratio * 100.0);
                System.out.printf("Compression time  : %.2f ms (%.3f s)%n", elapsedMs, elapsedMs / 1000.0);

            } else if ("d".equals(mode)) {
                Path outputPath = buildDecompressedOutputPath(inputPath);

                long startTime = System.nanoTime();
                new HuffmanDecompressor().decompress(inputPath, outputPath);
                long elapsedNanos = System.nanoTime() - startTime;

                double elapsedMs = elapsedNanos / 1_000_000.0;

                System.out.println("Output file        : " + outputPath.toAbsolutePath());
                System.out.println("Decompressed size  : " + Files.size(outputPath) + " bytes");
                System.out.printf("Decompression time : %.2f ms (%.3f s)%n", elapsedMs, elapsedMs / 1000.0);

            } else {
                System.err.println("Error: Unknown mode '" + mode + "'. Expected 'c' or 'd'.");
                printUsage();
                System.exit(1);
            }
        } catch (IOException e) {
            System.err.println("I/O error: " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * abc.exe -> <id>.<n>.abc.exe.hc (in the same directory as inputPath)
     */
    private static Path buildCompressedOutputPath(Path inputPath, int n) {
        String fileName = inputPath.getFileName().toString();
        String outputFileName = STUDENT_ID + "." + n + "." + fileName + ".hc";
        Path parent = inputPath.getParent();
        return (parent != null) ? parent.resolve(outputFileName) : Paths.get(outputFileName);
    }

    /**
     * abc.exe.hc -> extracted.abc.exe (in the same directory as inputPath)
     */
    private static Path buildDecompressedOutputPath(Path inputPath) {
        String fileName = inputPath.getFileName().toString();
        String baseName = fileName.endsWith(".hc")
                ? fileName.substring(0, fileName.length() - 3)
                : fileName;
        String outputFileName = "extracted." + baseName;
        Path parent = inputPath.getParent();
        return (parent != null) ? parent.resolve(outputFileName) : Paths.get(outputFileName);
    }

    private static void printUsage() {
        System.err.println("Usage:");
        System.err.println("  Compress  : java -jar huffman_" + STUDENT_ID + ".jar c <absolute_path_to_input_file> <n>");
        System.err.println("  Decompress: java -jar huffman_" + STUDENT_ID + ".jar d <absolute_path_to_input_file>");
    }
}
