package com.lisf.search.dw.pojo;

import java.util.List;

/**
 * Trie树最基本的索引结构
 */
public abstract class AbstractTrieNodeObject {

    /**
     * 当前节点的编码key
     */
    private int key = -1;

    /**
     * 从树根到当前节点为止整个节点链的编码
     */
    private int code = -1;

    /**
     * 子节点列表
     */
    private List<? extends AbstractTrieNodeObject> children = null;

    /**
     * 构造方法
     *
     * @param key 当前节点的编码key
     */
    protected AbstractTrieNodeObject(int key) {
        this.key = key;
    }

    /**
     * 获取当前节点的编码key
     *
     * @return 当前节点的编码key
     */
    public int getKey() {
        return key;
    }

    /**
     * 设置当前节点的编码key
     *
     * @param key 当前节点的编码key
     */
    public void setKey(int key) {
        this.key = key;
    }

    /**
     * 获取从树根到当前节点为止整个节点链的编码
     *
     * @return 从树根到当前节点为止整个节点链的编码
     */
    public int getCode() {
        return code;
    }

    /**
     * 设置从树根到当前节点为止整个节点链的编码
     *
     * @param code 从树根到当前节点为止整个节点链的编码
     */
    public void setCode(int code) {
        this.code = code;
    }

    /**
     * 获取子节点列表
     *
     * @return 子节点列表
     */
    public List<? extends AbstractTrieNodeObject> getChildren() {
        return children;
    }

    /**
     * 设置子节点列表
     *
     * @param children 子节点列表
     */
    public void setChildren(List<? extends AbstractTrieNodeObject> children) {
        this.children = children;
    }

}
