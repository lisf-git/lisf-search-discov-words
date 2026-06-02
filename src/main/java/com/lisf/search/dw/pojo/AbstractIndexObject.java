package com.lisf.search.dw.pojo;

/**
 * 双数组Trie树（DAT）最基本的索引结构
 */
public abstract class AbstractIndexObject {

    /**
     * base数组
     */
    private int[] base = null;

    /**
     * check数组
     */
    private int[] check = null;

    /**
     * 索引容量
     */
    private int capacity = -1;

    /**
     * 构造方法
     *
     * @param capacity 索引容量
     * @param base     base数组
     * @param check    check数组
     */
    protected AbstractIndexObject(int capacity, int[] base, int[] check) {
        this.capacity = capacity;
        this.base = base;
        this.check = check;
    }

    /**
     * 获取base数组
     *
     * @return base数组
     */
    public int[] getBase() {
        return base;
    }

    /**
     * 获取check数组
     *
     * @return check数组
     */
    public int[] getCheck() {
        return check;
    }

    /**
     * 获取索引容量
     *
     * @return 索引容量
     */
    public int getCapacity() {
        return capacity;
    }

}
