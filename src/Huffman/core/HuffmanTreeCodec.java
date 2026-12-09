package Huffman.core;

import Huffman.IO.BitInputStream;
import Huffman.IO.BitOutputStream;
import Huffman.model.CodeWord;
import Huffman.model.HuffmanNode;
import Huffman.model.Symbol;

import java.io.EOFException;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;

public class HuffmanTreeCodec {

    public static HuffmanNode buildTree(Map<Symbol, Long> freqMap) {
        PriorityQueue<HuffmanNode> pq = new PriorityQueue<>();
        freqMap.forEach((key, value) -> {
            HuffmanNode node = new HuffmanNode(value, key);
            pq.add(node);
        });
        while(pq.size() >= 2){
            HuffmanNode left = pq.poll();
            HuffmanNode right = pq.poll();
            HuffmanNode node = new HuffmanNode(left, right);
            pq.add(node);
        }
        HuffmanNode root = pq.poll();
        return root;
    }

    public static Map<Symbol, CodeWord> buildCodeTable(HuffmanNode root){
        Map<Symbol, CodeWord> table = new HashMap<>();

        if(root == null){
            throw new IllegalArgumentException("root can't be null!");
        }
        if(root.isLeaf()){
            table.put(root.getSymbol(), new CodeWord(0L, 1));
            return table;
        }
        dfs(root.getLeft(), 0L, 1, table);
        dfs(root.getRight(), 1L, 1, table);
        return table;
    }

    private static void dfs(HuffmanNode node, long pattern, int length, Map<Symbol, CodeWord> table){
        if(node.isLeaf()){
            table.put(node.getSymbol(), new CodeWord(pattern, length));
            return;
        }
        dfs(node.getLeft(), pattern << 1, length + 1, table);
        dfs(node.getRight(), (pattern << 1) | 1L, length + 1, table);
    }
    public static void serializeTree(HuffmanNode root, BitOutputStream bitOut) throws IOException {
        if(root.isLeaf()){
            bitOut.writeBit(1);
            root.getSymbol().writeTo(bitOut);
            return;
        }
        bitOut.writeBit(0);
        serializeTree(root.getLeft(), bitOut);
        serializeTree(root.getRight(), bitOut);
    }

    public static HuffmanNode deserializeTree(BitInputStream bitIn, int n) throws IOException {
        int bit = bitIn.readBit();
        if(bit == -1){
            throw new EOFException("error in the file header! may be truncated or corrupted!");
        }
        if(bit == 1){
            byte[] buf = new byte[n];
            for (int i = 0; i < n; i++) {
                int b = bitIn.readBits(8);
                if (b == -1) {
                    throw new EOFException("Unexpected EOF while reading leaf symbol!");
                }
                buf[i] = (byte) b;
            }
            return new HuffmanNode(0L, new Symbol(buf));
        } else {
            HuffmanNode left = deserializeTree(bitIn, n);
            HuffmanNode right = deserializeTree(bitIn, n);
            return new HuffmanNode(0L, left, right, null);
        }
    }

}
