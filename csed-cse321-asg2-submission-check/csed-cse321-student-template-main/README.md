# Assignment 2: Weighted Activity Selection + Huffman's Algorithm

You submit **two runnable jars**. Each jar **must also contain your source code** (a `Main-Class` in the manifest).
Compile with Java 21 or older.

| Question | Jar name | How it is run |
|---|---|---|
| Q1 Weighted activity selection | `activity_<id>.jar` | `java -jar activity_<id>.jar <absolute path of input file>` |
| Q2 Huffman | `huffman_<id>.jar` | `java -jar huffman_<id>.jar c <absolute path> <n>` and `java -jar huffman_<id>.jar d <absolute path of .hc file>` |

`<id>` is your academic id (digits only). Put both jars in `submissions/`, commit and push.

## Run the check

Go to the **Actions** tab -> **Check my submission** -> **Run workflow**, choose `both`, `q1-activity` or `q2-huffman`.
The result appears in each job's summary page. A green check means the jar is well-formed, contains its sources, produces
the right file names on the public sample. Grading uses additional hidden tests.

## What is checked

This is a **format check**, not a full test: it makes sure your jars are named correctly, contain their sources, run, and use the
right input/output file names. Grading uses additional hidden tests (correctness, edge cases, speed).

**Q1** (`activity_<id>.jar`): runs on the sample input. Your program must write `<input name without extension>_<id>.out`
**in the directory of the input file** (for `test1.in` -> `test1_<id>.out`), containing one integer.

**Q2** (`huffman_<id>.jar`): one small file is compressed and decompressed for n = 1, 2, 3 and compared with the original.
- `c <file> <n>` must create `<id>.<n>.<file name>.hc` next to the file and print the compression ratio and the compression time.
- `d <file>.hc` must create `extracted.<name of the .hc file without ".hc">` next to it (e.g. `19016172.2.abc.exe.hc` -> `extracted.19016172.2.abc.exe`)
  and print the decompression time. The original file is deleted before decompression, so the `.hc` file must be self-contained.
- A warning is shown if the ratio/time is not printed.
