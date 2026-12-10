package Huffman.model;

public class CodeWord {
    private final long pattern;
    private final int length;
    public CodeWord(long pattern, int length){
        this.length = length;
        this.pattern = pattern;
    }
    public long getPattern(){
        return pattern;
    }
    public int getLength(){
        return length;
    }
}
