package com.lisf.search.dw.core;

import com.lisf.search.pojo.FileNames;
import com.lisf.search.util.common.StringUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * 语料分析器
 */
public class CorpusAnalyzer {

    /**
     * 日志对象
     */
    private static final Logger LOGGER = LoggerFactory.getLogger(CorpusAnalyzer.class);

    /**
     * 语料总数
     */
    private int corpusTotal = 0;

    /**
     * 语料大小
     */
    private int corpusSize = 0;

    /**
     * 双数组Trie树的base数组
     */
    private int[] base = null;

    /**
     * 双数组Trie树的check数组
     */
    private int[] check = null;

    /**
     * 语料的熵值
     */
    private double[] entropy = null;

    /**
     * 语料的作用范围（也就是语料在语料索引中出现的频率）
     */
    private int[] scope = null;

    /**
     * 构造方法
     *
     * @param corpusType 语料类型，normal表示正序、reverse表示逆序
     * @param indexDir   语料索引文件目录
     */
    public CorpusAnalyzer(String corpusType, File indexDir) {
        StringBuilder name = new StringBuilder(corpusType);
        name.append('.');
        int length = name.length();
        try {
            FileInputStream in = new FileInputStream(
                    new File(indexDir, name.append(FileNames.META.getName()).toString()));
            name.delete(length, name.length());
            byte[] bytes = new byte[8];
            in.read(bytes);
            ByteBuffer byteBuffer = ByteBuffer.wrap(bytes);
            this.corpusTotal = byteBuffer.getInt();
            this.corpusSize = byteBuffer.getInt();
            byteBuffer.clear();
            in.close();

            in = new FileInputStream(new File(indexDir, name.append(FileNames.CODE.getName()).toString()));
            name.delete(length, name.length());
            bytes = new byte[4];
            in.read(bytes);
            byteBuffer = ByteBuffer.wrap(bytes);
            int size = byteBuffer.getInt();
            byteBuffer.clear();
            bytes = new byte[size * 8];
            in.read(bytes);
            in.close();
            byteBuffer = ByteBuffer.wrap(bytes);
            int i = 0;
            this.base = new int[size];
            this.check = new int[size];
            while (i < size) {
                this.base[i] = byteBuffer.getInt();
                this.check[i++] = byteBuffer.getInt();
            }
            byteBuffer.clear();

            in = new FileInputStream(new File(indexDir, name.append(FileNames.STAT.getName()).toString()));
            name.delete(length, name.length());
            bytes = new byte[4];
            in.read(bytes);
            byteBuffer = ByteBuffer.wrap(bytes);
            size = byteBuffer.getInt();
            byteBuffer.clear();
            bytes = new byte[size * 12];
            in.read(bytes);
            in.close();
            byteBuffer = ByteBuffer.wrap(bytes);
            i = 0;
            this.entropy = new double[size];
            this.scope = new int[size];
            while (i < size) {
                this.entropy[i] = byteBuffer.getDouble();
                this.scope[i++] = byteBuffer.getInt();
            }
            byteBuffer.clear();
            byteBuffer = null;
        } catch (FileNotFoundException e) {
            CorpusAnalyzer.LOGGER.error(e.getMessage(), e);
        } catch (IOException e) {
            CorpusAnalyzer.LOGGER.error(e.getMessage(), e);
        }
    }

    /**
     * 获取语料总数
     *
     * @return 语料总数
     */
    public int getTotal() {
        return this.corpusTotal;
    }

    /**
     * 获取语料大小
     *
     * @return 语料大小
     */
    public int getSize() {
        return this.corpusSize;
    }

    /**
     * 使用双数组Trie树对给定的语料进行编码查找，编码查找失败返回-1
     *
     * @param corpus 语料
     * @return 给定语料的双数组Trie树编码
     */
    private int encode(String corpus) {
        if (!StringUtil.isEmpty(corpus)) {
            int i = 0;
            int lastC = corpus.charAt(i++);
            int lastBase = this.base[lastC];
            if (lastBase > Integer.MIN_VALUE) {
                int length = corpus.length();
                while (i < length) {
                    int currC = lastBase + corpus.charAt(i);
                    if (currC >= 0 && this.check[currC] == lastC) {
                        lastC = currC;
                        lastBase = this.base[lastC];
                        ++i;
                    } else {
                        break;
                    }
                }
                if (i < length) {
                    return -1;
                } else {
                    return lastC;
                }
            } else {
                return -1;
            }
        } else {
            return -1;
        }
    }

    /**
     * 搜索语料的熵值和作用范围（也就是语料在语料索引中出现的频率）
     *
     * @param corpus 输入语料
     * @return 包含熵值和作用范围（也就是语料在语料索引中出现的频率）的数组，索引0为熵值，索引1为作用范围（也就是语料在语料索引中出现的频率）
     */
    public double[] search(String corpus) {
        int corpusCode = this.encode(corpus);
        if (corpusCode >= 0) {
            return new double[]{this.entropy[corpusCode], this.scope[corpusCode]};
        }
        return null;
    }

    /**
     * 搜索语料的熵值
     *
     * @param corpus 输入语料
     * @return 熵值
     */
    public double searchEntropy(String corpus) {
        int corpusCode = this.encode(corpus);
        if (corpusCode >= 0) {
            return this.entropy[corpusCode];
        }
        return 0.00D;
    }

    /**
     * 搜索语料的作用范围（也就是语料在语料索引中出现的频率）
     *
     * @param corpus 输入语料
     * @return 作用范围（也就是语料在语料索引中出现的频率）
     */
    public double searchFrequency(String corpus) {
        int corpusCode = this.encode(corpus);
        if (corpusCode >= 0) {
            return this.scope[corpusCode];
        }
        return 0.00D;
    }

}
