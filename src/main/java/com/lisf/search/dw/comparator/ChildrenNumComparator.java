package com.lisf.search.dw.comparator;

import com.lisf.search.dw.pojo.AbstractTrieNodeObject;

import java.util.Comparator;

/**
 * 子节点数量降序比较器
 */
public class ChildrenNumComparator implements Comparator<AbstractTrieNodeObject> {

    @Override
    public int compare(AbstractTrieNodeObject o1, AbstractTrieNodeObject o2) {
        return (o2.getChildren() == null ? 0 : o2.getChildren().size()) - (o1.getChildren() == null ? 0 : o1.getChildren().size());
    }

}
