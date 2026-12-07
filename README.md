# Algorithms Assignment — Progress Update (December 7)

## Overview
This checkpoint covers:
1. **Part 1 (`p1`):** Completed Weighted Activity Selection problem with both top-down (memoized) and bottom-up (iterative) dynamic programming solutions plus file I/O CLI.
2. **Part 2 (`Huffman`):** Initial package architecture and the completed, tested bit-level I/O layer (`BitInputStream` & `BitOutputStream`) for Huffman compression/decompression.

## Project Structure So Far
```text
src/
├── p1/
│   ├── Main.java                # CLI file I/O driver for weighted activity selection
│   ├── Solve.java               # Top-down DP (memoization) + binary search
│   └── Solve2.java              # Bottom-up (iterative) DP + binary search
└── Huffman/
    ├── IO/
    │   ├── BitInputStream.java  # Implemented & tested
    │   ├── BitOutputStream.java # Implemented & tested
    │   └── BitStreamsTest.java  # 20 unit & stress tests (all passing)
    ├── model/                   # Planned: Huffman node, tree, code table
    ├── core/                    # Planned: Encoder & decoder pipelines
    └── Main.java                # Planned: CLI entry point
```

---

## Part 1: Weighted Activity Selection (`p1`) — Completed

### Problem & Approach
Given `n` activities, each with a `(start, finish, weight)`, find the maximum total weight of a subset of non-overlapping activities.

1. **Sorting:** Sort all activities in ascending order of their finish time (`O(n log n)`).
2. **Compatibility lookup (`p(i)`):** For activity `i`, use binary search on `[0, i - 1]` to find the rightmost compatible activity `j` such that `finish[j] <= start[i]` (`O(log n)` per activity).
3. **DP Recurrence:** For each activity `i`, choose the better of:
   - **Take `i`:** `weight[i] + dp[p(i)]` (or just `weight[i]` if `p(i) == -1`)
   - **Skip `i`:** `dp[i - 1]`
   - Result: `dp[i] = max(take, leave)` using `long` to prevent 32-bit overflow.

- **Time Complexity:** `O(n log n)` (sorting + `n` binary searches)
- **Space Complexity:** `O(n)` for the DP table

### Files Implemented
- **`p1/Main.java`:** Reads the input file path from command-line arguments, parses `n` and each `(start, finish, weight)` tuple (skipping blank lines), runs the solver, and writes the maximum weight to `<input_name>_23010763.out` alongside the input file.
- **`p1/Solve.java`:** Top-down recursive DP solution with `Long[] dp` memoization.
- **`p1/Solve2.java`:** Bottom-up iterative DP solution using `long[] dp`, achieving the same `O(n log n)` runtime without recursion stack overhead on large inputs.

---

## Part 2: Huffman Compression (`Huffman`) — In Progress

### What Has Been Done

#### 1. Bit-Level Input (`BitInputStream`)
- Wraps an `InputStream` with a `BufferedInputStream` and reads bits in **MSB-first** (big-endian) order using an internal 1-byte buffer and remaining-bit counter.
- Supports `readBit()`, `readBits(int howManyBits)` (0–31 bits so `-1` remains unambiguous for EOF), and byte-level `read()`.
- Supports constructing from an `InputStream`, `File`, or file path `String`.
- Handles safe resource cleanup via `close()` (idempotent double-close, prevents stale buffered reads after closing).

#### 2. Bit-Level Output (`BitOutputStream`)
- Wraps an `OutputStream` with a `BufferedOutputStream` and packs bits in **MSB-first** order.
- Supports `writeBit(int)`, `writeBits(int howManyBits, int value)` (0–32 bits), and `write(int)`.
- Implements a 3-bit EOF padding footer (`writeEofFooter`) written once on `close()`, ensuring every final buffer state (0–7 bits) aligns cleanly to a byte boundary.
- Keeps `flush()` separate from stream finalization so mid-stream flushes do not corrupt data, and guards against double-close or writes after closing.

#### 3. Testing (`BitStreamsTest`)
- Built a standalone test suite with **20 test cases (20/20 passing)** covering:
  - Empty streams, MSB-first bit ordering, and Java signed byte edge cases (`0xFF`, `0x80`, `0x00`, `0x7F`).
  - Cross-byte boundary reads/writes and 31-bit / 32-bit limits.
  - All EOF footer padding states (0–15 data bits, including 1-byte and 2-byte footer transitions).
  - Mid-stream `flush()`, double `close()` / `try-with-resources`, invalid arguments, and post-close `IOException` checks.
  - Large randomized round-trip stress test (~160,000 bits / ~20 KB across 10,000 variable-width chunks, exceeding the default 8 KB buffer).
