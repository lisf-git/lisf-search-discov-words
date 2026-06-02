package com.lisf.search.dw.pojo;

/**
 * 新词发现双数组Trie树（DAT）的索引结构
 */
public class Index4NewWordObject extends AbstractIndexObject {

    /**
     * 熵值（也就是语料在语料索引中自由度，该值越高说明当前语料的使用场景越多）数组
     */
    private double[] entropy = null;

    /**
     * 作用范围（也就是语料在语料索引中出现的次数）数组
     */
    private int[] scope = null;

    /**
     * 构造方法
     *
     * @param capacity 索引容量
     * @param base     基数组
     * @param check    检查数组
     * @param entropy  熵值数组
     * @param scope    作用范围（也就是语料在语料索引中出现的频率）数组
     */
    public Index4NewWordObject(int capacity, int[] base, int[] check, double[] entropy, int[] scope) {
        super(capacity, base, check);
        this.entropy = entropy;
        this.scope = scope;
    }

    /**
     * 获取熵值数组
     *
     * @return 熵值数组
     */
    public double[] getEntropy() {
        return entropy;
    }

    /**
     * 获取作用范围（也就是语料在语料索引中出现的频率）
     *
     * @return 作用范围（也就是语料在语料索引中出现的频率）
     */
    public int[] getScope() {
        return scope;
    }

}
