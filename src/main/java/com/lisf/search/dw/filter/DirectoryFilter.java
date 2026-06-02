package com.lisf.search.dw.filter;

import java.io.File;
import java.io.FileFilter;

/**
 * 目录过滤器
 *
 * @author lisf
 */
public class DirectoryFilter implements FileFilter {

    @Override
    public boolean accept(File file) {
        return file.isDirectory();
    }

}
