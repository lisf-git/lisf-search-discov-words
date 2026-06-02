package com.lisf.search.dw.core;

import com.lisf.search.aer.core.AreaAnalyser;
import com.lisf.search.aer.pojo.Area;
import com.lisf.search.dw.util.DWConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.util.HashMap;
import java.util.Map;

/**
 * 新词过滤器，对新词挖掘器挖掘出的新词进行过滤，主要用于后处理
 *
 * @author lisf
 */
public class NewWordFilter {

    /**
     * 日志对象
     */
    private static final Logger LOGGER = LoggerFactory.getLogger(NewWordFilter.class);

    /**
     * 数字到汉字的映射表
     */
    private static Map<Character, Character> NUMBER_2_WORD_MAP = null;

    static {
        NewWordFilter.NUMBER_2_WORD_MAP = new HashMap<Character, Character>();
        NewWordFilter.NUMBER_2_WORD_MAP.put(Character.valueOf('0'), Character.valueOf('零'));
        NewWordFilter.NUMBER_2_WORD_MAP.put(Character.valueOf('1'), Character.valueOf('一'));
        NewWordFilter.NUMBER_2_WORD_MAP.put(Character.valueOf('2'), Character.valueOf('二'));
        NewWordFilter.NUMBER_2_WORD_MAP.put(Character.valueOf('3'), Character.valueOf('三'));
        NewWordFilter.NUMBER_2_WORD_MAP.put(Character.valueOf('4'), Character.valueOf('四'));
        NewWordFilter.NUMBER_2_WORD_MAP.put(Character.valueOf('5'), Character.valueOf('五'));
        NewWordFilter.NUMBER_2_WORD_MAP.put(Character.valueOf('6'), Character.valueOf('六'));
        NewWordFilter.NUMBER_2_WORD_MAP.put(Character.valueOf('7'), Character.valueOf('七'));
        NewWordFilter.NUMBER_2_WORD_MAP.put(Character.valueOf('8'), Character.valueOf('八'));
        NewWordFilter.NUMBER_2_WORD_MAP.put(Character.valueOf('9'), Character.valueOf('九'));
    }

    /**
     * @param args
     */
    public static void main(String[] args) {
        String charset = "UTF-8";
        try {
            NewWordFilter.filter(AreaAnalyser.getInstance(),
                    new BufferedReader(
                            new InputStreamReader(new FileInputStream("F:/data/nlp/new_word.txt.more"), charset)),
                    new BufferedWriter(new OutputStreamWriter(new FileOutputStream("F:/data/nlp/new_word.txt"), charset)),
                    new BufferedWriter(
                            new OutputStreamWriter(new FileOutputStream("F:/data/nlp/new_word.txt.filtered"), charset)));
        } catch (IOException e) {
            NewWordFilter.LOGGER.error(e.getMessage(), e);
        }
    }

    /**
     * 将新词挖掘器挖掘出的新词结果进行过滤，过滤掉与行政区划相关的词
     *
     * @param areaAnalyser 行政区划分析器
     * @param in           新词结果输入流
     * @param out          需要保留的输出流
     * @param filteredOut  被过滤掉的输出流
     * @throws IOException
     */
    private static void filter(AreaAnalyser areaAnalyser, BufferedReader in, BufferedWriter out,
                               BufferedWriter filteredOut) throws IOException {
        String line = in.readLine();
        while (line != null) {
            line = line.trim();
            if (!line.startsWith("#")) {
                try {
                    String[] newWordInfo = DWConstants.TAB_REGEX.split(line, 0);
                    int length = newWordInfo.length;
                    if (length <= 0) {
                        line = in.readLine();
                        continue;
                    }
                    String newWord = newWordInfo[0];
                    if (NewWordFilter.isFiltered(areaAnalyser, NewWordFilter.number2Word(newWord))) {
                        filteredOut.write(newWord);
                        filteredOut.newLine();
                    } else {
                        out.write(line);
                        out.newLine();
                    }
                } catch (Exception e) {
                    NewWordFilter.LOGGER.error(line, e);
                }
            }
            line = in.readLine();
        }
        out.flush();
        out.close();
        out = null;
        filteredOut.flush();
        filteredOut.close();
        filteredOut = null;
        in.close();
        in = null;
    }

    /**
     * 将文本中的阿拉伯数字转换成汉字
     *
     * @param text 输入文本
     * @return 转换后的文本
     */
    private static String number2Word(String text) {
        int i = 0;
        text = text.replace("1000000000000000", "千兆").replace("100000000000000", "百兆").replace("10000000000000", "十兆")
                .replace("1000000000000", "兆").replace("100000000000", "千亿").replace("10000000000", "百亿")
                .replace("1000000000", "十亿").replace("100000000", "亿").replace("10000000", "千万")
                .replace("1000000", "百万").replace("100000", "十万").replace("10000", "万").replace("1000", "千")
                .replace("100", "百").replace("10", "十");
        int length = text.length();
        StringBuilder result = new StringBuilder();
        while (i < length) {
            char c = text.charAt(i++);
            Character value = NewWordFilter.NUMBER_2_WORD_MAP.get(Character.valueOf(c));
            if (value != null) {
                result.append(value.charValue());
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }

    /**
     * 过滤掉与行政区划相关的词
     *
     * @param areaAnalyser  行政区划分析器
     * @param newWordPlayer 新词选手
     * @return 新词选手是否被过滤掉，true表示新词选手被过滤掉、false表示新词选手需要保留
     */
    private static boolean isFiltered(AreaAnalyser areaAnalyser, String newWordPlayer) {
        if (newWordPlayer.length() <= 3) {
            return false;
        }
        Area area = areaAnalyser.getArea(newWordPlayer);
        if (area != null) {
            String name = area.getName().toLowerCase();
            return !newWordPlayer.equals(name) && !name.startsWith(newWordPlayer);
        }
        return false;
    }

}
