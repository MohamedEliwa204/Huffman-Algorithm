package p1;
import java.io.*;
import java.nio.file.*;
import java.util.*;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class Main {
    private static final String STUDENT_ID = "23010763";
    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Usage: java -jar activity_" + STUDENT_ID + ".jar <absolute_path_to_input_file>");
            System.exit(1);
        }
        Path inputPath = Paths.get(args[0]);
        Path outputPath = buildOutputPath(inputPath);
        try {
            int[][] activities = readInput(inputPath);
            long maxWeight = Solve2.maxWeight(activities);
            Files.writeString(outputPath, String.valueOf(maxWeight));
        } catch (IOException e) {
            System.err.println("File error: " + e.getMessage());
            System.exit(1);
        }
    }
    private static Path buildOutputPath(Path inputPath) {
        String fileName = inputPath.getFileName().toString();
        int dotIndex = fileName.lastIndexOf('.');
        String baseName = (dotIndex == -1) ? fileName : fileName.substring(0, dotIndex);
        String outputFileName = baseName + "_" + STUDENT_ID + ".out";
        Path parent = inputPath.getParent();
        return (parent != null) ? parent.resolve(outputFileName) : Paths.get(outputFileName);
    }
    private static int[][] readInput(Path inputPath) throws IOException {
        try (BufferedReader br = Files.newBufferedReader(inputPath)) {
            String firstLine = nextNonEmptyLine(br);
            if (firstLine == null) {
                return new int[0][3];
            }
            int n = Integer.parseInt(firstLine.trim());
            int[][] activities = new int[n][3];

            for (int i = 0; i < n; i++) {
                String line = nextNonEmptyLine(br);
                StringTokenizer st = new StringTokenizer(line);
                activities[i][0] = Integer.parseInt(st.nextToken()); // start
                activities[i][1] = Integer.parseInt(st.nextToken()); // finish
                activities[i][2] = Integer.parseInt(st.nextToken()); // weight
            }
            return activities;
        }
    }
    private static String nextNonEmptyLine(BufferedReader br) throws IOException {
        String line;
        while ((line = br.readLine()) != null) {
            if (!line.trim().isEmpty()) {
                return line;
            }
        }
        return null;
    }
}