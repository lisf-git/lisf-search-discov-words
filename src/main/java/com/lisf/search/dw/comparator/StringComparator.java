package com.lisf.search.dw.comparator;

import com.lisf.search.dw.util.DWConstants;

import java.util.Comparator;

/**
 * 字符串升序比较器，按照等号前的字符串进行比较
 *
 * @author lisf
 */
public class StringComparator implements Comparator<String> {

    @Override
    public int compare(String o1, String o2) {
        return DWConstants.EQUAL_REGEX.split(o1, 0)[0].compareToIgnoreCase(DWConstants.EQUAL_REGEX.split(o2, 0)[0]);
    }

}
