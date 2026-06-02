package com.lisf.search.dw.pojo;

import java.util.Map;

/**
 * 新词发现Trie树的索引结构
 */
public class TrieNode4NewWordObject extends AbstractTrieNodeObject {

    /**
     * 以从树根到当前节点为止为前缀的所有下一个邻居字符的统计信息，key为邻居字符，value为与key对应邻居字符在语料库里出现的频率
     */
    private Map<Character, Integer> neighbor = null;

    /**
     * 以从树根到当前节点为止为前缀的字符串在语料库里出现的频率
     */
    private int scope = 1;

    /**
     * 构造方法
     *
     * @param key      当前节点的编码key
     * @param neighbor 以从树根到当前节点为止为前缀的所有下一个邻居字符的统计信息，key为邻居字符，value为与key对应邻居字符在语料库里出现的频率
     */
    public TrieNode4NewWordObject(int key, Map<Character, Integer> neighbor) {
        super(key);
        this.neighbor = neighbor;
    }

    /**
     * 获取以从树根到当前节点为止为前缀的所有下一个邻居字符的统计信息
     *
     * @return 以从树根到当前节点为止为前缀的所有下一个邻居字符的统计信息
     */
    public Map<Character, Integer> getNeighbor() {
        return neighbor;
    }

    /**
     * 获取以从树根到当前节点为止为前缀的字符串在语料库里出现的频率
     *
     * @return 以从树根到当前节点为止为前缀的字符串在语料库里出现的频率
     */
    public int getScope() {
        return scope;
    }

    /**
     * 设置以从树根到当前节点为止为前缀的字符串在语料库里出现的频率
     *
     * @param scope 以从树根到当前节点为止为前缀的字符串在语料库里出现的频率
     */
    public void setScope(int scope) {
        this.scope = scope;
    }

}
