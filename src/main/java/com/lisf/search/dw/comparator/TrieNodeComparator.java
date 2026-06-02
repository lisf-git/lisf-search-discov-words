package com.lisf.search.dw.comparator;

import com.lisf.search.dw.pojo.AbstractTrieNodeObject;

import java.util.Comparator;

/**
 * TrieNode对象升序比较器
 */
public class TrieNodeComparator implements Comparator<AbstractTrieNodeObject> {

    @Override
    public int compare(AbstractTrieNodeObject o1, AbstractTrieNodeObject o2) {
        return o1.getKey() - o2.getKey();
    }

}
