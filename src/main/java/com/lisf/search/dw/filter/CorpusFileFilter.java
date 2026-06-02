package com.lisf.search.dw.filter;

import com.lisf.search.dw.util.DWConstants;

import java.io.File;
import java.io.FileFilter;

/**
 * 语料文件过滤器
 *
 * @author lisf
 */
public class CorpusFileFilter implements FileFilter {

    @Override
    public boolean accept(File file) {
        return file.isFile() && DWConstants.CORPUS_FILE_NAME_REGEX.matcher(file.getName()).matches();
    }

}
