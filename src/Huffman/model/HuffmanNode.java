package Huffman.model;

public class HuffmanNode implements Comparable<HuffmanNode>{
    private long freq;
    private HuffmanNode left;
    private HuffmanNode right;
    private Symbol s;
    public HuffmanNode(long freq, HuffmanNode left, HuffmanNode right, Symbol s){
        this.freq = freq;
        this.left = left;
        this.right = right;
        this.s = s;
    }
    public HuffmanNode(long freq, Symbol s) {
        this(freq, null, null, s);
    }
    public HuffmanNode(HuffmanNode left, HuffmanNode right) {
        this(left.freq + right.freq, left, right, null);
    }
    public void setLeft(HuffmanNode left){
        this.left = left;
    }
    public void setRight(HuffmanNode right){
        this.right = right;
    }
    public long getFreq() {
        return freq;
    }
    public HuffmanNode getLeft() {
        return left;
    }
    public HuffmanNode getRight() {
        return right;
    }
    public Symbol getSymbol() {
        return s;
    }
    public boolean isLeaf() {
        return left == null && right == null;
    }
    @Override
    public int compareTo(HuffmanNode other) {
        return Long.compare(this.freq, other.freq);
    }
}
