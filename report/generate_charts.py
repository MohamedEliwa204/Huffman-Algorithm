"""
Generate publication-grade 300 DPI charts for CSE321 Assignment 2 Report.
Matches the Deep Navy (#1B365D) / Steel Blue (#2B6CB0) / Muted Coral (#C53030)
academic palette defined in report/report.tex.
"""

import os
import matplotlib.pyplot as plt
import numpy as np

# Cohesive Academic Palette (matching report/report.tex)
DEEP_NAVY = "#1B365D"
STEEL_BLUE = "#2B6CB0"
TEAL_OPT = "#0F766E"
MUTED_CORAL = "#C53030"
WARM_AMBER = "#B7791F"
SLATE_GRAY = "#4A5568"
GRID_COLOR = "#E2E8F0"
SPINE_COLOR = "#CBD5E0"

plt.rcParams.update({
    "font.family": "DejaVu Sans",
    "font.size": 10,
    "axes.titlesize": 11.5,
    "axes.titleweight": "bold",
    "axes.titlepad": 10,
    "axes.labelsize": 10,
    "axes.labelcolor": "#1A202C",
    "axes.edgecolor": SPINE_COLOR,
    "axes.linewidth": 0.9,
    "xtick.color": SLATE_GRAY,
    "ytick.color": SLATE_GRAY,
    "grid.color": GRID_COLOR,
    "grid.linestyle": "-",
    "grid.linewidth": 0.7,
    "legend.frameon": True,
    "legend.facecolor": "white",
    "legend.edgecolor": "#E2E8F0",
    "legend.framealpha": 0.95,
    "figure.facecolor": "white",
})

OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "charts")
os.makedirs(OUT_DIR, exist_ok=True)

# =============================================================================
# Verified Experimental Data (Unchanged — 100% SHA-256 Verified)
# =============================================================================

N_VALS = np.array([1, 2, 3, 4, 5])

# File 1: gbbct10_old.seq (496,612,972 bytes)
SEQ_ORIG = 496_612_972
SEQ_COMP_BYTES = np.array([251_610_339, 208_469_012, 186_613_402, 174_824_223, 179_597_418])
SEQ_RATIOS = (SEQ_COMP_BYTES / SEQ_ORIG) * 100.0
SEQ_COMP_TIME_S = np.array([14.438, 9.648, 6.155, 19.355, 28.327])
SEQ_DECOMP_TIME_S = np.array([8.192, 5.759, 5.705, 7.389, 6.990])
SEQ_7Z_RATIO = (119_359_145 / SEQ_ORIG) * 100.0   # 24.03%
SEQ_ZIP_RATIO = (143_522_116 / SEQ_ORIG) * 100.0  # 28.90%
SEQ_GZ_RATIO = (156_514_757 / SEQ_ORIG) * 100.0   # 31.52%
SEQ_7Z_TIME_S = 183.196
SEQ_ZIP_TIME_S = 109.357

# File 2: Algorithms - Lectures 7 (Greedy algorithms).pdf (726,100 bytes)
PDF_ORIG = 726_100
PDF_COMP_BYTES = np.array([685_782, 767_313, 1_005_039, 910_068, 820_901])
PDF_RATIOS = (PDF_COMP_BYTES / PDF_ORIG) * 100.0
PDF_COMP_TIME_MS = np.array([276.52, 484.22, 575.32, 381.87, 310.97])
PDF_DECOMP_TIME_MS = np.array([89.46, 297.37, 191.14, 160.15, 143.05])
PDF_7Z_RATIO = (509_537 / PDF_ORIG) * 100.0       # 70.17%
PDF_ZIP_RATIO = (522_337 / PDF_ORIG) * 100.0      # 71.94%

# Thread Scaling Data (12 logical cores, n=2)
THREADS = np.array([1, 2, 4, 6, 8, 12])
SCALE_TOTAL_MS = {
    "1 MB (512 KB, 2 blk)":  np.array([120, 50, 51, 53, 60, 54]),
    "4 MB (512 KB, 8 blk)":  np.array([383, 208, 123, 122, 88, 88]),
    "16 MB (2 MB, 8 blk)":   np.array([1479, 807, 493, 449, 376, 342]),
    "32 MB (2 MB, 16 blk)":  np.array([3167, 1649, 1001, 800, 693, 702]),
}


def style_axis(ax, grid_axis="y"):
    ax.spines["top"].set_visible(False)
    ax.spines["right"].set_visible(False)
    ax.spines["left"].set_color(SPINE_COLOR)
    ax.spines["bottom"].set_color(SPINE_COLOR)
    ax.tick_params(axis="both", length=3, color=SPINE_COLOR)
    ax.grid(axis=grid_axis, zorder=0, alpha=0.85)


def save(fig, name):
    path = os.path.join(OUT_DIR, name)
    fig.savefig(path, dpi=300, bbox_inches="tight", facecolor="white")
    plt.close(fig)
    print(f"Saved: {path}")


# =============================================================================
# Chart 1: Compression Ratio Comparison (Huffman n=1..5 vs 7-Zip)
# =============================================================================
def plot_compression_ratios():
    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(11.6, 4.4))

    # Left: gbbct10_old.seq
    colors_seq = [DEEP_NAVY if n != 4 else STEEL_BLUE for n in N_VALS]
    bars1 = ax1.bar(N_VALS, SEQ_RATIOS, width=0.56, color=colors_seq, edgecolor="none", zorder=3)
    ax1.axhline(SEQ_7Z_RATIO, color=MUTED_CORAL, linestyle="--", linewidth=1.7,
                label=f"7-Zip .7z (LZMA2): {SEQ_7Z_RATIO:.2f}%", zorder=4)
    ax1.axhline(SEQ_ZIP_RATIO, color=WARM_AMBER, linestyle="-.", linewidth=1.6,
                label=f"7-Zip .zip (Deflate): {SEQ_ZIP_RATIO:.2f}%", zorder=4)
    ax1.axhline(SEQ_GZ_RATIO, color=SLATE_GRAY, linestyle=":", linewidth=1.4,
                label=f"Original .gz: {SEQ_GZ_RATIO:.2f}%", zorder=4)
    for bar, val, n in zip(bars1, SEQ_RATIOS, N_VALS):
        tag = f"{val:.2f}%" + ("\n(best)" if n == 4 else "")
        ax1.text(bar.get_x() + bar.get_width() / 2, val + 1.2, tag,
                 ha="center", va="bottom", fontsize=8.8,
                 fontweight="bold", color=STEEL_BLUE if n == 4 else "#1A202C")
    style_axis(ax1, "y")
    ax1.set_title("File 1: gbbct10_old.seq (473.6 MB)", color=DEEP_NAVY)
    ax1.set_xlabel("Symbol Group Size (n bytes)")
    ax1.set_ylabel("Compression Ratio (%)")
    ax1.set_xticks(N_VALS)
    ax1.set_ylim(0, 62)
    ax1.legend(loc="upper right", fontsize=8.3)

    # Right: Lecture 7 PDF
    colors_pdf = [STEEL_BLUE if n == 1 else DEEP_NAVY for n in N_VALS]
    bars2 = ax2.bar(N_VALS, PDF_RATIOS, width=0.56, color=colors_pdf, edgecolor="none", zorder=3)
    ax2.axhline(100.0, color=SLATE_GRAY, linestyle="-", linewidth=1.1, alpha=0.65,
                label="Break-even (100%)", zorder=4)
    ax2.axhline(PDF_7Z_RATIO, color=MUTED_CORAL, linestyle="--", linewidth=1.7,
                label=f"7-Zip .7z (LZMA2): {PDF_7Z_RATIO:.2f}%", zorder=4)
    ax2.axhline(PDF_ZIP_RATIO, color=WARM_AMBER, linestyle="-.", linewidth=1.6,
                label=f"7-Zip .zip (Deflate): {PDF_ZIP_RATIO:.2f}%", zorder=4)
    for bar, val, n in zip(bars2, PDF_RATIOS, N_VALS):
        if n == 1:
            ax2.text(bar.get_x() + bar.get_width() / 2, val - 4.5, f"{val:.2f}%\n(best)",
                     ha="center", va="top", fontsize=8.5,
                     fontweight="bold", color="white", zorder=5)
        else:
            ax2.text(bar.get_x() + bar.get_width() / 2, val + 2.5, f"{val:.2f}%",
                     ha="center", va="bottom", fontsize=8.8,
                     fontweight="bold", color="#1A202C", zorder=5)
    style_axis(ax2, "y")
    ax2.set_title("File 2: Greedy Algorithms Lecture PDF (709 KB)", color=DEEP_NAVY)
    ax2.set_xlabel("Symbol Group Size (n bytes)")
    ax2.set_ylabel("Compression Ratio (%)")
    ax2.set_xticks(N_VALS)
    ax2.set_ylim(0, 158)
    ax2.legend(loc="lower right", fontsize=8.3)

    fig.tight_layout(w_pad=2.5)
    save(fig, "compression_ratio_comparison.png")


# =============================================================================
# Chart 2: Compression & Decompression Time vs n
# =============================================================================
def plot_runtime_vs_n():
    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(11.6, 4.3))
    w = 0.35

    # Left: gbbct10_old.seq (seconds)
    b1 = ax1.bar(N_VALS - w / 2, SEQ_COMP_TIME_S, width=w, color=DEEP_NAVY, label="Compression", zorder=3)
    b2 = ax1.bar(N_VALS + w / 2, SEQ_DECOMP_TIME_S, width=w, color=STEEL_BLUE, label="Decompression", zorder=3)
    for bar in b1:
        v = bar.get_height()
        ax1.text(bar.get_x() + bar.get_width() / 2, v + 0.65, f"{v:.1f}s",
                 ha="center", va="bottom", fontsize=8.3, color=DEEP_NAVY, fontweight="bold")
    for bar in b2:
        v = bar.get_height()
        ax1.text(bar.get_x() + bar.get_width() / 2, v + 0.65, f"{v:.1f}s",
                 ha="center", va="bottom", fontsize=8.3, color=STEEL_BLUE, fontweight="bold")
    style_axis(ax1, "y")
    ax1.set_title("File 1: gbbct10_old.seq (473.6 MB)", color=DEEP_NAVY)
    ax1.set_xlabel("Symbol Group Size (n bytes)")
    ax1.set_ylabel("Elapsed Time (seconds)")
    ax1.set_xticks(N_VALS)
    ax1.set_ylim(0, 33.5)
    ax1.legend(loc="upper left", fontsize=8.8)

    # Right: Lecture 7 PDF (milliseconds)
    b3 = ax2.bar(N_VALS - w / 2, PDF_COMP_TIME_MS, width=w, color=DEEP_NAVY, label="Compression", zorder=3)
    b4 = ax2.bar(N_VALS + w / 2, PDF_DECOMP_TIME_MS, width=w, color=STEEL_BLUE, label="Decompression", zorder=3)
    for bar in b3:
        v = bar.get_height()
        ax2.text(bar.get_x() + bar.get_width() / 2, v + 13, f"{v:.0f}",
                 ha="center", va="bottom", fontsize=8.3, color=DEEP_NAVY, fontweight="bold")
    for bar in b4:
        v = bar.get_height()
        ax2.text(bar.get_x() + bar.get_width() / 2, v + 13, f"{v:.0f}",
                 ha="center", va="bottom", fontsize=8.3, color=STEEL_BLUE, fontweight="bold")
    style_axis(ax2, "y")
    ax2.set_title("File 2: Greedy Algorithms Lecture PDF (709 KB)", color=DEEP_NAVY)
    ax2.set_xlabel("Symbol Group Size (n bytes)")
    ax2.set_ylabel("Elapsed Time (ms)")
    ax2.set_xticks(N_VALS)
    ax2.set_ylim(0, 665)
    ax2.legend(loc="upper right", fontsize=8.8)

    fig.tight_layout(w_pad=2.5)
    save(fig, "runtime_vs_n.png")


# =============================================================================
# Chart 3: Thread Scaling & Parallel Speedup
# =============================================================================
def plot_thread_scaling():
    fig, (ax1, ax2) = plt.subplots(1, 2, figsize=(11.6, 4.3))
    palette = [SLATE_GRAY, "#63B3ED", STEEL_BLUE, DEEP_NAVY]
    markers = ["s", "^", "D", "o"]

    for (label, times), color, marker in zip(SCALE_TOTAL_MS.items(), palette, markers):
        ax1.plot(THREADS, times, marker=marker, linewidth=2.0, markersize=6, color=color, label=label, zorder=3)
        speedup = times[0] / times
        ax2.plot(THREADS, speedup, marker=marker, linewidth=2.0, markersize=6, color=color, label=label, zorder=3)

    ax1.axvline(9, color=MUTED_CORAL, linestyle="--", linewidth=1.4, label="Default cap: ceil(0.75 x 12) = 9")
    style_axis(ax1, "y")
    ax1.set_title("Total Runtime (Comp + Decomp) vs. Threads", color=DEEP_NAVY)
    ax1.set_xlabel("Worker Thread Count")
    ax1.set_ylabel("Total Time (ms, log scale)")
    ax1.set_yscale("log")
    ax1.set_xticks(THREADS)
    ax1.legend(loc="upper right", fontsize=8.0)

    ax2.axvline(9, color=MUTED_CORAL, linestyle="--", linewidth=1.4, label="Default cap = 9 threads")
    style_axis(ax2, "y")
    ax2.set_title("Measured End-to-End Speedup (T1 / Tp)", color=DEEP_NAVY)
    ax2.set_xlabel("Worker Thread Count")
    ax2.set_ylabel("Speedup Factor (x)")
    ax2.set_xticks(THREADS)
    ax2.set_ylim(0.8, 5.15)
    ax2.legend(loc="upper left", fontsize=8.0)

    fig.tight_layout(w_pad=2.5)
    save(fig, "thread_scaling.png")


# =============================================================================
# Chart 4: Speed vs. Compression Ratio Trade-off on 473.6 MB gbbct10_old.seq
# =============================================================================
def plot_speed_vs_ratio():
    fig, ax = plt.subplots(figsize=(8.8, 4.4))

    ax.plot(SEQ_COMP_TIME_S, SEQ_RATIOS, color=STEEL_BLUE, linestyle="-", linewidth=1.5, alpha=0.45, zorder=2)
    ax.scatter(SEQ_COMP_TIME_S, SEQ_RATIOS, s=90, color=DEEP_NAVY, zorder=4, label="Parallel Huffman (n = 1..5)")
    ax.scatter([SEQ_COMP_TIME_S[3]], [SEQ_RATIOS[3]], s=115, color=STEEL_BLUE, edgecolor=DEEP_NAVY,
               linewidth=1.5, zorder=5, label="Optimal Huffman (n = 4)")

    offsets = {
        1: (6, 1.0),
        2: (7, 0.5),
        3: (-3, -8.5),
        4: (16, -7.8),
        5: (7, 2.2),
    }
    for n, t, r in zip(N_VALS, SEQ_COMP_TIME_S, SEQ_RATIOS):
        dx, dy = offsets[n]
        ax.annotate(
            f"n={n} ({t:.1f}s, {r:.1f}%)",
            (t, r),
            xytext=(t + dx, r + dy),
            fontsize=8.5,
            fontweight="bold",
            color=STEEL_BLUE if n == 4 else DEEP_NAVY,
            arrowprops=dict(arrowstyle="-", color="#A0AEC0", lw=0.8) if n in (3, 4) else None,
        )

    ax.scatter([SEQ_ZIP_TIME_S], [SEQ_ZIP_RATIO], s=125, marker="s", color=WARM_AMBER, edgecolor="#2D3748",
               linewidth=0.9, zorder=5, label="7-Zip .zip (Deflate)")
    ax.annotate(f"7-Zip .zip\n({SEQ_ZIP_TIME_S:.1f}s, {SEQ_ZIP_RATIO:.1f}%)",
                (SEQ_ZIP_TIME_S, SEQ_ZIP_RATIO), xytext=(SEQ_ZIP_TIME_S - 24, SEQ_ZIP_RATIO + 4.2),
                fontsize=8.6, fontweight="bold", color=WARM_AMBER)

    ax.scatter([SEQ_7Z_TIME_S], [SEQ_7Z_RATIO], s=135, marker="D", color=MUTED_CORAL, edgecolor="#2D3748",
               linewidth=0.9, zorder=5, label="7-Zip .7z (LZMA2)")
    ax.annotate(f"7-Zip .7z\n({SEQ_7Z_TIME_S:.1f}s, {SEQ_7Z_RATIO:.1f}%)",
                (SEQ_7Z_TIME_S, SEQ_7Z_RATIO), xytext=(SEQ_7Z_TIME_S - 36, SEQ_7Z_RATIO + 4.5),
                fontsize=8.6, fontweight="bold", color=MUTED_CORAL)

    style_axis(ax, "both")
    ax.set_title("Speed vs. Compression Ratio Trade-off — gbbct10_old.seq (473.6 MB)", color=DEEP_NAVY)
    ax.set_xlabel("Compression Time (seconds — lower is faster)")
    ax.set_ylabel("Compression Ratio (% — lower is smaller)")
    ax.set_xlim(0, 205)
    ax.set_ylim(18, 56)
    ax.legend(loc="upper right", fontsize=8.5)
    fig.tight_layout()
    save(fig, "speed_vs_ratio_tradeoff.png")


if __name__ == "__main__":
    plot_compression_ratios()
    plot_runtime_vs_n()
    plot_thread_scaling()
    plot_speed_vs_ratio()
    print("All publication-grade charts generated.")
