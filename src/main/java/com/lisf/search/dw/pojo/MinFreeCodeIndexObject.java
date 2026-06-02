package com.lisf.search.dw.pojo;

/**
 * 最小可用编码下的双数组Trie树（DAT）索引结构
 */
public class MinFreeCodeIndexObject {

    /**
     * 最小可用编码
     */
    private int code = -1;

    /**
     * 双数组Trie树（DAT）的索引结构
     */
    private AbstractIndexObject index = null;

    /**
     *
     * @param code  最小可用编码
     * @param index 双数组Trie树（DAT）的索引结构
     */
    public MinFreeCodeIndexObject(int code, AbstractIndexObject index) {
        this.code = code;
        this.index = index;
    }

    /**
     * 获取最小可用编码
     *
     * @return 最小可用编码
     */
    public int getCode() {
        return code;
    }

    /**
     * 获取双数组Trie树（DAT）的索引结构
     *
     * @return 双数组Trie树（DAT）的索引结构
     */
    public AbstractIndexObject getIndex() {
        return index;
    }

}
