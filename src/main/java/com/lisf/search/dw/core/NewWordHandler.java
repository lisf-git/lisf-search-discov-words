package com.lisf.search.dw.core;

import com.lisf.search.dw.util.DWConstants;
import com.lisf.search.util.common.StringUtil;
import com.lisf.search.util.common.WordToNumber;

import java.io.*;
import java.util.HashSet;
import java.util.Set;

/**
 * 新词处理器，对新词挖掘器挖掘出的新词进行处理，主要用于后处理
 *
 * @author lisf
 */
public class NewWordHandler {

    /**
     * @param args
     */
    public static void main(String[] args) {
        String charset = DWConstants.DEFAULT_DATA_CHARSET;
        Set<String> districts = new HashSet<String>();
        try {
            NewWordHandler.loadDistrict(new File("F:/data/nlp/district.txt"), charset, districts);
            NewWordHandler.build("F:/data/nlp/8.txt", "F:/data/nlp/1.txt", "F:/data/nlp/2.txt", charset, districts);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /**
     * 构建新词处理器的处理结果
     *
     * @param inPath    新词挖掘器挖掘出的新词结果文件路径
     * @param outPath   行政区划新词输出文件路径
     * @param nonPath   非行政区划新词输出文件路径
     * @param charset   文件编码
     * @param districts 行政区划数据集合
     * @throws IOException
     */
    private static void build(final String inPath, final String outPath, final String nonPath, final String charset,
                              final Set<String> districts) throws IOException {
        BufferedWriter out = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(outPath), charset));
        BufferedWriter non = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(nonPath), charset));
        BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(inPath), charset));
        String line = in.readLine();
        while (line != null) {
            if (!line.startsWith("#")) {
                line = line.trim();
                if (districts.contains(DWConstants.SPACE_REGEX.split(line, 0)[0])) {
                    out.write(line);
                    out.newLine();
                } else {
                    non.write(line);
                    non.newLine();
                }
            }
            line = in.readLine();
        }
        out.flush();
        out.close();
        out = null;
        non.flush();
        non.close();
        non = null;
        in.close();
        in = null;
    }

    /**
     * 加载行政区划数据，主要区分行政区划类的新词
     *
     * @param file      行政区划文件
     * @param charset   文件编码
     * @param districts 存储行政区划数据的集合
     * @throws IOException
     */
    private static void loadDistrict(final File file, final String charset, Set<String> districts) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), charset));
        String line = in.readLine();
        while (line != null) {
            if (!line.startsWith("#")) {
                line = StringUtil.toSingleByteCharacter(StringUtil.toSimplifiedChinese(line.trim()).toLowerCase());
                if (!StringUtil.isEmpty(line)) {
                    line = line.trim();
                    if (!StringUtil.isEmpty(line)) {
                        if (!districts.contains(line)) {
                            districts.add(line);
                        }
                        String number = WordToNumber.operate(line);
                        if (!StringUtil.isEmpty(number)) {
                            number = number.trim();
                            if (!StringUtil.isEmpty(number) && !line.equals(number) && !districts.contains(number)) {
                                districts.add(number);
                            }
                        }
                    }
                }
            }
            line = in.readLine();
        }
        in.close();
        in = null;
    }

}
