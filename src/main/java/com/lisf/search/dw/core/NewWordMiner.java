package com.lisf.search.dw.core;

import com.lisf.search.aer.core.AreaAnalyser;
import com.lisf.search.dw.comparator.ChildrenNumComparator;
import com.lisf.search.dw.comparator.StringComparator;
import com.lisf.search.dw.comparator.TrieNodeComparator;
import com.lisf.search.dw.filter.CorpusFileFilter;
import com.lisf.search.dw.filter.DirectoryFilter;
import com.lisf.search.dw.pojo.Index4NewWordObject;
import com.lisf.search.dw.pojo.MinFreeCodeIndexObject;
import com.lisf.search.dw.pojo.TrieNode4NewWordObject;
import com.lisf.search.dw.util.DWConfig;
import com.lisf.search.dw.util.DWConstants;
import com.lisf.search.pojo.Analyzers;
import com.lisf.search.pojo.Fields;
import com.lisf.search.pojo.FileNames;
import com.lisf.search.qsp.tag.TagAnalyzer;
import com.lisf.search.qsp.type.TypeAnalyzer;
import com.lisf.search.util.common.FileUtil;
import com.lisf.search.util.common.StringUtil;
import com.lisf.search.util.common.WordToNumber;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.*;
import org.apache.lucene.search.BooleanClause.Occur;
import org.apache.lucene.search.*;
import org.apache.lucene.store.FSDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.wltea.analyzer.lucene.IKAnalyzer;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.Map.Entry;
import java.util.concurrent.*;
import java.util.regex.Matcher;

/**
 * 新词挖掘器
 *
 * @author lishf
 */
public class NewWordMiner {

    /**
     * 日志对象
     */
    private static final Logger LOGGER = LoggerFactory.getLogger(NewWordMiner.class);

    /**
     * 新词挖掘器的实例
     */
    private static NewWordMiner instance = null;

    /**
     * 新词挖掘器获取实例的锁
     */
    private static byte[] lock = new byte[0];

    /**
     * 正序语料分析器
     */
    private static byte[] normalLock = new byte[0];

    /**
     * 逆序语料分析器
     */
    private static byte[] reverseLock = new byte[0];

    /**
     * 配置信息
     */
    private DWConfig config = null;

    /**
     * 索引路径
     */
    private File indexPath = null;

    /**
     * 多值字段集合
     */
    private Set<String> multiValueIncludes = null;

    /**
     * 包含字段集合
     */
    private Set<String> fetchIncludes = null;

    /**
     * 排除字段集合
     */
    private Set<String> fetchExcludes = null;

    /**
     * 结果队列大小
     */
    private int resultQueueSize = 0;

    /**
     * 新词发现成词的最大长度
     */
    private int windowThreshold = 0;

    /**
     * 语料结尾位置下一个邻居字符采取随机策略的次数
     */
    private int endNeighborNum = 0;

    /**
     * 新词发现成词的最小频率
     */
    private int frequencyMin = 0;

    /**
     * 新词发现成词的最小熵值
     */
    private double entropyMin = 0.00D;

    /**
     * 新词发现成词的最小凝固度
     */
    private double clottingMin = 0.00D;

    /**
     * 线程池
     */
    private ExecutorService threadPool = null;

    /**
     * 数据字符集编码
     */
    private String charset = null;

    /**
     * 原始待分析数据的ID数据目录
     */
    private File srcDir = null;

    /**
     * 新词挖掘的工作空间目录
     */
    private File workspaceDir = null;

    /**
     * 目录过滤器
     */
    private DirectoryFilter directoryFilter = null;

    /**
     * 语料文件过滤器
     */
    private CorpusFileFilter corpusFileFilter = null;

    /**
     * 字符串类型升序比较器
     */
    private StringComparator stringComparator = null;

    /**
     * TrieNode对象升序比较器
     */
    private TrieNodeComparator trieNodeComparator = null;

    /**
     * 子节点数量降序比较器
     */
    private ChildrenNumComparator childrenNumComparator = null;

    /**
     * 正序语料分析器
     */
    private CorpusAnalyzer normalAnalyzer = null;

    /**
     * 逆序语料分析器
     */
    private CorpusAnalyzer reverseAnalyzer = null;

    /**
     * 行政区解析器
     */
    private AreaAnalyser areaAnalyser = null;

    /**
     * 索引中类型是int的字段名称集合
     */
    private Set<String> intValueFieldSet = null;

    /**
     * 索引中类型是long的字段名称集合
     */
    private Set<String> longValueFieldSet = null;

    /**
     * 索引中类型是数值的字段名称集合
     */
    private Set<String> numberValueFieldSet = null;

    /**
     * 构造方法
     */
    private NewWordMiner() {
        this.config = DWConfig.getInstance();
        this.indexPath = new File(this.config.getConfig("config.index.path", DWConstants.DEFAULT_CONFIG_INDEX_PATH));
        this.multiValueIncludes = this.generateSetConfig(
                this.config.getConfig("config.multi.value.includes", DWConstants.DEFAULT_CONFIG_MULTI_VALUE_INCLUDES));
        this.fetchIncludes = this.generateSetConfig(
                this.config.getConfig("config.fetch.includes", DWConstants.DEFAULT_CONFIG_FETCH_INCLUDES));
        this.fetchExcludes = this.generateSetConfig(
                this.config.getConfig("config.fetch.excludes", DWConstants.DEFAULT_CONFIG_FETCH_EXCLUDES));
        this.resultQueueSize = Integer.parseInt(
                this.config.getConfig("config.result.queue.size", DWConstants.DEFAULT_CONFIG_RESULT_QUEUE_SIZE));
        this.windowThreshold = Integer.parseInt(
                this.config.getConfig("config.dw.length.max", DWConstants.DEFAULT_CONFIG_DW_LENGTH_MAX))
                + 1;
        this.endNeighborNum = Integer.parseInt(
                this.config.getConfig("config.dw.end.neighbor.num", DWConstants.DEFAULT_CONFIG_DW_END_NEIGHBOR_NUM));
        this.frequencyMin = Integer.parseInt(this.config.getConfig("config.dw.frequency.min",
                DWConstants.DEFAULT_CONFIG_DW_FREQUENCY_MIN));
        this.entropyMin = Double.parseDouble(this.config.getConfig("config.dw.entropy.min",
                DWConstants.DEFAULT_CONFIG_DW_ENTROPY_MIN));
        this.clottingMin = Double.parseDouble(this.config.getConfig("config.dw.clotting.min",
                DWConstants.DEFAULT_CONFIG_DW_CLOTTING_MIN));
        this.threadPool = new ThreadPoolExecutor(
                Integer.parseInt(this.config.getConfig("config.thread.pool.core.size",
                        DWConstants.DEFAULT_CONFIG_THREAD_POOL_CORE_SIZE)),
                Integer.parseInt(
                        this.config.getConfig("config.thread.pool.max.size",
                                DWConstants.DEFAULT_CONFIG_THREAD_POOL_MAX_SIZE)),
                Integer.parseInt(this.config.getConfig("config.thread.pool.max.alive.seconds",
                        DWConstants.DEFAULT_CONFIG_THREAD_POOL_MAX_ALIVE_SECONDS)),
                TimeUnit.SECONDS,
                new LinkedBlockingQueue<>(Integer.parseInt(this.config.getConfig("config.thread.pool.queue.size",
                        DWConstants.DEFAULT_CONFIG_THREAD_POOL_QUEUE_SIZE))),
                new ThreadPoolExecutor.CallerRunsPolicy());
        this.charset = this.config.getConfig("data.charset", DWConstants.DEFAULT_DATA_CHARSET);
        this.srcDir = new File(FileUtil
                .dirPathStandard(this.config.getConfig("config.src.id.orig.path", DWConstants.DEFAULT_CONFIG_SRC_ID_ORIG_PATH)));
        this.workspaceDir = new File(FileUtil.dirPathStandard(
                this.config.getConfig("config.dw.workspace.path", DWConstants.DEFAULT_CONFIG_DW_WORKSPACE_PATH)));
        this.directoryFilter = new DirectoryFilter();
        this.corpusFileFilter = new CorpusFileFilter();
        this.stringComparator = new StringComparator();
        this.trieNodeComparator = new TrieNodeComparator();
        this.childrenNumComparator = new ChildrenNumComparator();
        this.areaAnalyser = AreaAnalyser.getInstance();

        this.intValueFieldSet = new HashSet<String>();
        this.intValueFieldSet.add(Fields.PRIORITY.getName());
        this.intValueFieldSet.add("en_flag");
        this.longValueFieldSet = new HashSet<String>();
        this.longValueFieldSet.add(Fields.POPULARITY.getName());
        this.numberValueFieldSet = new HashSet<String>();
        this.numberValueFieldSet.addAll(this.intValueFieldSet);
        this.numberValueFieldSet.addAll(this.longValueFieldSet);
        this.numberValueFieldSet.add(Fields.LON.getName());
        this.numberValueFieldSet.add(Fields.LAT.getName());
    }

    /**
     * 生成集合配置
     *
     * @param configValue 配置值
     * @return 集合配置
     */
    private Set<String> generateSetConfig(String configValue) {
        String[] infos = DWConstants.COMMA_REGEX.split(configValue, 0);
        int i = 0;
        int size = infos.length;
        Set<String> setConfig = new HashSet<String>((int) Math.ceil(size / 0.75D));
        while (i < size) {
            setConfig.add(infos[i++]);
        }
        return setConfig;
    }

    /**
     * 获取新词挖掘器实例
     *
     * @return 新词挖掘器实例
     */
    public static NewWordMiner getInstance() {
        if (NewWordMiner.instance == null) {
            synchronized (NewWordMiner.lock) {
                if (NewWordMiner.instance == null) {
                    NewWordMiner.instance = new NewWordMiner();
                }
            }
        }
        return NewWordMiner.instance;
    }

    /**
     * 收集语料
     */
    public void collectCorpus() {
        long start = System.currentTimeMillis();
        int i = 0;
        if (!this.workspaceDir.exists()) {
            this.workspaceDir.mkdir();
        }
        File corpusDir = new File(this.workspaceDir, FileNames.CORPUS.getName());
        if (corpusDir.exists()) {
            FileUtil.deleteFile(corpusDir);
        }
        corpusDir.mkdir();
        File[] areaDirs = this.srcDir.listFiles(this.directoryFilter);
        int length = areaDirs.length;
        while (i < length) {
            int j = 0;
            File areaDir = areaDirs[i++];
            File outDir = new File(corpusDir, areaDir.getName());
            outDir.mkdir();
            File normalOutDir = new File(outDir, FileNames.NORMAL.getName());
            normalOutDir.mkdir();
            File reverseOutDir = new File(outDir, FileNames.REVERSE.getName());
            reverseOutDir.mkdir();
            File[] files = areaDir.listFiles();
            int currScope = files.length;
            CountDownLatch downLatch = new CountDownLatch(currScope);
            while (j < currScope) {
                this.threadPool.execute(new CorpusCollector(files[j++], normalOutDir, reverseOutDir, downLatch));
            }
            try {
                downLatch.await();
                downLatch = null;
            } catch (InterruptedException e) {
                NewWordMiner.LOGGER.error(e.getMessage(), e);
            }
        }
        NewWordMiner.LOGGER.info(new StringBuilder("collectCorpus: ").append(System.currentTimeMillis() - start)
                .append("ms.").toString());
    }

    /**
     * 语料收集器线程
     */
    private class CorpusCollector implements Runnable {

        /**
         * 语料源文件
         */
        private File srcFile = null;

        /**
         * 正序语料输出文件
         */
        private File normalOutDir = null;

        /**
         * 逆序语料输出文件
         */
        private File reverseOutDir = null;

        /**
         * 多线程同步计数器
         */
        private CountDownLatch downLatch = null;

        /**
         * 构造方法
         *
         * @param srcFile       语料源文件
         * @param normalOutDir  正序语料输出文件
         * @param reverseOutDir 逆序语料输出文件
         * @param downLatch     多线程同步计数器
         */
        public CorpusCollector(File srcFile, File normalOutDir, File reverseOutDir, CountDownLatch downLatch) {
            this.srcFile = srcFile;
            this.normalOutDir = normalOutDir;
            this.reverseOutDir = reverseOutDir;
            this.downLatch = downLatch;
        }

        /**
         * 语料收集多线程运行方法
         */
        @SuppressWarnings("unchecked")
        @Override
        public void run() {
            try {
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(new FileInputStream(this.srcFile), NewWordMiner.this.charset));
                String line = in.readLine();
                Map<String, BooleanQuery.Builder> request = new HashMap<String, BooleanQuery.Builder>();
                while (line != null) {
                    String[] infos = DWConstants.EQUAL_REGEX.split(line.trim(), 0);
                    String adcode = infos[1];
                    BooleanQuery.Builder query = request.get(adcode);
                    if (query == null) {
                        query = new BooleanQuery.Builder();
                        request.put(adcode, query);
                    }
                    query.add(new TermQuery(new Term("id", infos[0])), Occur.SHOULD);
                    line = in.readLine();
                }
                in.close();
                in = null;
                if (request.size() > 0) {
                    int total = 0;
                    List<String> normalList = new ArrayList<String>();
                    List<String> reverseList = new ArrayList<String>();
                    Iterator<Entry<String, BooleanQuery.Builder>> requestIterator = request.entrySet().iterator();
                    while (requestIterator.hasNext()) {
                        Entry<String, BooleanQuery.Builder> requestEntry = requestIterator.next();
                        IndexSearcher indexSearcher = NewWordMiner.this
                                .generateIndexSearcher(requestEntry.getKey());
                        BooleanQuery query = requestEntry.getValue().build();
                        TopDocs topDocs = indexSearcher.search(query, indexSearcher.count(query));
                        if (topDocs == null) {
                            continue;
                        }
                        ScoreDoc[] scoreDocs = topDocs.scoreDocs;
                        if (scoreDocs == null) {
                            continue;
                        }
                        int i = 0;
                        int size = scoreDocs.length;
                        StoredFields storedFields = indexSearcher.storedFields();
                        while (i < size) {
                            ScoreDoc scoreDoc = scoreDocs[i++];
                            if (scoreDoc == null) {
                                continue;
                            }
                            Document doc = storedFields.document(scoreDoc.doc, NewWordMiner.this.fetchIncludes);
                            if (doc == null) {
                                continue;
                            }
                            String id = doc.get("id");
                            if (StringUtil.isEmpty(id)) {
                                continue;
                            }
                            id = id.trim();
                            if (id.length() == 0) {
                                continue;
                            }
                            doc.removeField("id");
                            Map<String, Object> poi = this.doc2Map(doc);
                            if (poi != null) {
                                Map<String, String> nameMap = (Map<String, String>) poi.get(Fields.NAME.getName());
                                if (nameMap != null && nameMap.size() > 0) {
                                    String name = nameMap.get(Fields.DEFAULT.getName());
                                    if (!StringUtil.isEmpty(name)) {
                                        name = DWConstants.MULTI_SPACE_REGEX
                                                .matcher(StringUtil.toSingleByteCharacter(StringUtil.toSimplifiedChinese(name.replace('\r', ' ').replace('\n', ' ').trim().toLowerCase())))
                                                .replaceAll(" ");
                                        if (!StringUtil.isEmpty(name)) {
                                            total = this.collect(name, normalList) + total;
                                            StringBuilder reverseName = new StringBuilder(name);
                                            reverseName.reverse();
                                            this.collect(reverseName.toString(), reverseList);
                                            String numberName = WordToNumber.operate(name);
                                            if (!StringUtil.isEmpty(numberName)) {
                                                numberName = numberName.trim();
                                                if (!StringUtil.isEmpty(numberName) && !name.equals(numberName)) {
                                                    total = this.collect(numberName, normalList) + total;
                                                    reverseName.delete(0, reverseName.length());
                                                    reverseName.append(numberName);
                                                    reverseName.reverse();
                                                    this.collect(reverseName.toString(), reverseList);
                                                }
                                            }
                                            reverseName.delete(0, reverseName.length());
                                        }
                                    }
                                }
                            }
                        }
                        if (total > 0) {
                            String srcFileName = this.srcFile.getName();
                            int index = srcFileName.lastIndexOf(".");
                            StringBuilder fileName = new StringBuilder(srcFileName);
                            if (index == -1) {
                                fileName.append('_');
                                fileName.append(total);
                            } else {
                                fileName.insert(index, total);
                                fileName.insert(index, '_');
                            }
                            String targetFileName = fileName.toString();
                            this.write(normalList,
                                    new BufferedWriter(new OutputStreamWriter(
                                            new FileOutputStream(new File(this.normalOutDir, targetFileName)),
                                            NewWordMiner.this.charset)));
                            this.write(reverseList,
                                    new BufferedWriter(new OutputStreamWriter(
                                            new FileOutputStream(new File(this.reverseOutDir, targetFileName)),
                                            NewWordMiner.this.charset)));
                        }
                    }
                }
            } catch (IOException e) {
                NewWordMiner.LOGGER.error(e.getMessage(), e);
            } finally {
                this.downLatch.countDown();
                this.downLatch = null;
            }
        }

        /**
         * Lucene中的doc转Java中的Map
         *
         * @param doc Lucene中的doc
         * @return Java中的Map
         */
        @SuppressWarnings("unchecked")
        private Map<String, Object> doc2Map(Document doc) {
            Map<String, Object> map = new HashMap<String, Object>();
            Iterator<IndexableField> fieldIterator = doc.iterator();
            while (fieldIterator.hasNext()) {
                IndexableField field = fieldIterator.next();
                String rawFieldName = field.name();
                String[] fieldName = DWConstants.DOT_REGEX.split(rawFieldName, 0);
                if (NewWordMiner.this.fetchExcludes.contains(rawFieldName)
                        || NewWordMiner.this.fetchExcludes.contains(fieldName[0])) {
                    continue;
                }
                Map<String, Object> fieldMap = map;
                int size = fieldName.length - 1;
                int i = 0;
                while (i < size) {
                    Map<String, Object> currMap = (Map<String, Object>) fieldMap.get(fieldName[i]);
                    if (currMap == null) {
                        currMap = new HashMap<String, Object>();
                        fieldMap.put(fieldName[i], currMap);
                    }
                    fieldMap = currMap;
                    ++i;
                }
                if (NewWordMiner.this.multiValueIncludes.contains(rawFieldName)) {
                    List<String> values = (List<String>) fieldMap.get(fieldName[i]);
                    if (values == null) {
                        values = new ArrayList<String>();
                        fieldMap.put(fieldName[i], values);
                    }
                    String value = field.stringValue();
                    if (!StringUtil.isEmpty(value)) {
                        value = value.trim();
                        if (value.length() != 0) {
                            values.add(value);
                        }
                    }
                } else if (NewWordMiner.this.numberValueFieldSet.contains(fieldName[i])) {
                    Number value = field.numericValue();
                    if (value != null) {
                        if (NewWordMiner.this.intValueFieldSet.contains(fieldName[i])) {
                            fieldMap.put(fieldName[i], Integer.valueOf(value.intValue()));
                        } else if (NewWordMiner.this.longValueFieldSet.contains(fieldName[i])) {
                            fieldMap.put(fieldName[i], Long.valueOf(value.longValue()));
                        } else {
                            fieldMap.put(fieldName[i], Double.valueOf(value.doubleValue()));
                        }
                    }
                } else {
                    String value = field.stringValue();
                    if (!StringUtil.isEmpty(value)) {
                        value = value.trim();
                        if (value.length() != 0) {
                            fieldMap.put(fieldName[i], value);
                        }
                    }
                }
            }
            return map;
        }

        /**
         * 从一条原始语料中收集所有可分析的语料（包括自己和相关的子文本）
         *
         * @param text 输入的原始语料
         * @param list 存放可分析语料的列表
         * @return 输入原始语料的字符数
         */
        private int collect(String text, List<String> list) {
            int i = 0;
            int length = text.length();
            while (i < length) {
                String subText = text.substring(i++);
                if (subText.length() <= NewWordMiner.this.windowThreshold) {
                    list.add(subText);
                } else {
                    list.add(subText.substring(0, NewWordMiner.this.windowThreshold));
                }
            }
            return length;
        }

        /**
         * 将所有可分析语料按字符串升序排序后写入文件
         *
         * @param srcList 存放所有可分析语料的列表
         * @param out     语料文件输出流
         * @throws IOException
         */
        private void write(List<String> srcList, BufferedWriter out) throws IOException {
            int i = 0;
            int size = srcList.size();
            Collections.sort(srcList, NewWordMiner.this.stringComparator);
            while (i < size) {
                out.write(srcList.get(i++));
                out.newLine();
            }
            out.flush();
            out.close();
            out = null;
        }

    }

    /**
     * 生成Lucene的索引搜索器
     *
     * @param adcode 行政区划code
     * @return 当前行政区的Lucene索引搜索器
     * @throws IOException
     */
    private IndexSearcher generateIndexSearcher(String adcode) throws IOException {
        IndexReader reader = null;
        if (StringUtil.isEmpty(adcode)) {
            reader = this.generateIndexReader(this.indexPath);
        } else {
            adcode = adcode.trim();
            if (adcode.length() == 0) {
                reader = this.generateIndexReader(this.indexPath);
            } else {
                if (this.areaAnalyser.isMunicipalityOrSpecial(adcode)) {
                    reader = this.generateIndexReader(new File(this.indexPath, adcode));
                } else {
                    reader = DirectoryReader.open(FSDirectory.open(new File(
                            new File(this.indexPath, this.areaAnalyser.getAreaParents(adcode).get(0).getAdcode()),
                            adcode).toPath()));
                }
            }
        }
        return new IndexSearcher(reader);
    }

    /**
     * 递归查找给定目录下的所有Lucene索引，并将它们的DirectoryReader对象添加到indexReaders列表中
     *
     * @param dir          当前目录
     * @param indexReaders 存放所有查找到的DirectoryReader对象的列表
     * @throws IOException
     */
    private void find(File dir, List<DirectoryReader> indexReaders) throws IOException {
        if (!dir.isDirectory()) {
            NewWordMiner.LOGGER
                    .debug(new StringBuilder(dir.getAbsolutePath()).append(" is file, ignore").toString());
            return;
        } else {
            FSDirectory directory = FSDirectory.open(dir.toPath());
            if (DirectoryReader.indexExists(directory)) {
                indexReaders.add(DirectoryReader.open(directory));
            } else {
                File[] files = dir.listFiles();
                if (files != null) {
                    int i = 0;
                    int length = files.length;
                    while (i < length) {
                        this.find(files[i++], indexReaders);
                    }
                    files = null;
                }
            }
        }
    }

    /**
     * 生成Lucene索引读取器，如果给定目录下有多个索引，则将它们的DirectoryReader对象合并成一个MultiReader对象返回
     *
     * @param indexDir 索引目录
     * @return Lucene索引读取器
     * @throws IOException
     */
    private IndexReader generateIndexReader(File indexDir) throws IOException {
        List<DirectoryReader> indexReaders = new ArrayList<DirectoryReader>();
        this.find(indexDir, indexReaders);
        int size = indexReaders.size();
        if (size == 1) {
            return indexReaders.get(0);
        }
        return new MultiReader(indexReaders.toArray(new DirectoryReader[size]), false);
    }

    /**
     * 按语料类型合并全部的语料文件，合并时同一语料类型的文件按字符串升序排序后合并成一个文件
     */
    public void mergeCorpus() {
        long start = System.currentTimeMillis();
        int i = 0;
        if (!this.workspaceDir.exists()) {
            this.workspaceDir.mkdir();
            NewWordMiner.LOGGER.info(new StringBuilder("mergeCorpus: ").append(System.currentTimeMillis() - start)
                    .append("ms.").toString());
            return;
        }
        File corpusDir = new File(this.workspaceDir, FileNames.CORPUS.getName());
        if (!corpusDir.exists()) {
            NewWordMiner.LOGGER.info(new StringBuilder("mergeCorpus: ").append(System.currentTimeMillis() - start)
                    .append("ms.").toString());
            return;
        }
        File[] areaDirs = corpusDir.listFiles(this.directoryFilter);
        int length = areaDirs.length;
        File emptyFile = new File(FileNames.EMPTY.getName());
        LinkedBlockingQueue<File> resultQueue = new LinkedBlockingQueue<File>(this.resultQueueSize);
        while (i < length) {
            File areaDir = areaDirs[i++];
            this.threadPool
                    .execute(new CorpusMerger(new File(areaDir, FileNames.NORMAL.getName()), emptyFile, resultQueue));
            this.threadPool
                    .execute(new CorpusMerger(new File(areaDir, FileNames.REVERSE.getName()), emptyFile, resultQueue));
        }
        i = 0;
        length = length * 2;
        Map<String, List<File>> fileMap = new HashMap<String, List<File>>();
        while (i < length) {
            try {
                File file = resultQueue.take();
                if (file != emptyFile) {
                    Matcher matcher = DWConstants.CORPUS_FILE_TYPE_REGEX.matcher(file.getName());
                    if (matcher.find()) {
                        String type = matcher.group(1);
                        List<File> fileList = fileMap.get(type);
                        if (fileList == null) {
                            fileList = new ArrayList<File>();
                            fileMap.put(type, fileList);
                        }
                        fileList.add(file);
                    }
                }
            } catch (InterruptedException e) {
                NewWordMiner.LOGGER.error(e.getMessage(), e);
            }
            ++i;
        }
        CountDownLatch downLatch = new CountDownLatch(fileMap.size());
        Iterator<Entry<String, List<File>>> fileIterator = fileMap.entrySet().iterator();
        while (fileIterator.hasNext()) {
            Entry<String, List<File>> fileEntry = fileIterator.next();
            List<File> fileList = fileEntry.getValue();
            this.threadPool.execute(new CorpusSimpleMerger(fileList.toArray(new File[fileList.size()]), corpusDir,
                    fileEntry.getKey(), downLatch));
        }
        try {
            downLatch.await();
        } catch (InterruptedException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        }
        NewWordMiner.LOGGER.info(
                new StringBuilder("mergeCorpus: ").append(System.currentTimeMillis() - start).append("ms.").toString());
    }

    /**
     * 生成语料索引，索引类型是序列化的双数组Trie树（DAT）
     */
    public void generateCorpusIndex() {
        long start = System.currentTimeMillis();
        int i = 0;
        if (!this.workspaceDir.exists()) {
            this.workspaceDir.mkdir();
            NewWordMiner.LOGGER.info(new StringBuilder("generateCorpusIndex: ")
                    .append(System.currentTimeMillis() - start).append("ms.").toString());
            return;
        }
        File corpusDir = new File(this.workspaceDir, FileNames.CORPUS.getName());
        if (!corpusDir.exists()) {
            NewWordMiner.LOGGER.info(new StringBuilder("generateCorpusIndex: ")
                    .append(System.currentTimeMillis() - start).append("ms.").toString());
            return;
        }
        File indexDir = new File(corpusDir, FileNames.INDEX.getName());
        if (indexDir.exists()) {
            FileUtil.deleteFile(indexDir);
        }
        indexDir.mkdir();
        File[] corpusFiles = corpusDir.listFiles(this.corpusFileFilter);
        int length = corpusFiles.length;
        while (i < length) {
            File corpusFile = corpusFiles[i++];
            Matcher matcher = DWConstants.CORPUS_FILE_META_REGEX.matcher(corpusFile.getName());
            if (matcher.matches()) {
                this.write(matcher.group(1), Integer.parseInt(matcher.group(2)), Integer.parseInt(matcher.group(3)),
                        this.buildDat(this.buildCorpus(corpusFile)), indexDir);
            }
        }
        NewWordMiner.LOGGER.info(new StringBuilder("generateCorpusIndex: ").append(System.currentTimeMillis() - start)
                .append("ms.").toString());
    }

    /**
     * 挖掘新词，通过分析从2到最大词长度滑动窗口范围内的所有候选词的频率、左右邻居熵值和凝固度来挖掘新词，挖掘结果保存在工作空间目录下的new_word.txt文件中
     */
    public void miningNewWord() {
        long start = System.currentTimeMillis();
        if (!this.workspaceDir.exists()) {
            this.workspaceDir.mkdir();
            NewWordMiner.LOGGER.info(new StringBuilder("miningNewWord: ").append(System.currentTimeMillis() - start)
                    .append("ms.").toString());
            return;
        }
        File corpusDir = new File(this.workspaceDir, FileNames.CORPUS.getName());
        if (!corpusDir.exists()) {
            NewWordMiner.LOGGER.info(new StringBuilder("miningNewWord: ").append(System.currentTimeMillis() - start)
                    .append("ms.").toString());
            return;
        }
        File indexDir = new File(corpusDir, FileNames.INDEX.getName());
        if (!indexDir.exists()) {
            NewWordMiner.LOGGER.info(new StringBuilder("miningNewWord: ").append(System.currentTimeMillis() - start)
                    .append("ms.").toString());
            return;
        }
        File newWordFile = new File(this.workspaceDir,
                new StringBuilder(FileNames.NEW_WORD.getName()).append('.').append(FileNames.TXT.getName()).toString());
        if (newWordFile.exists()) {
            FileUtil.deleteFile(newWordFile);
        }
        if (this.normalAnalyzer == null) {
            synchronized (NewWordMiner.normalLock) {
                if (this.normalAnalyzer == null) {
                    this.normalAnalyzer = new CorpusAnalyzer(FileNames.NORMAL.getName(), indexDir);
                }
            }
        }
        int total = this.normalAnalyzer.getTotal();
        if (this.reverseAnalyzer == null) {
            synchronized (NewWordMiner.reverseLock) {
                if (this.reverseAnalyzer == null) {
                    this.reverseAnalyzer = new CorpusAnalyzer(FileNames.REVERSE.getName(), indexDir);
                }
            }
        }
        try {
            BufferedWriter out = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(newWordFile), this.charset));
            BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(new File(corpusDir,
                    new StringBuilder(FileNames.NORMAL.getName()).append('_').append(total).append('_')
                            .append(this.normalAnalyzer.getSize()).append('.').append(FileNames.TXT.getName())
                            .toString())),
                    this.charset));
            String line = in.readLine();
            Set<String> doneSet = new HashSet<String>();
            while (line != null) {
                if (!DWConstants.PUNCTUATION_REGEX.matcher(line).matches()) {
                    line = DWConstants.PUNCTUATION_END_REGEX
                            .matcher(DWConstants.PUNCTUATION_START_REGEX.matcher(line).replaceAll("")).replaceAll("");
                    if (!DWConstants.ENGLISH_WORD_REGEX.matcher(line).matches()) {
                        int window = 2;
                        int length = line.length();
                        if (length >= window) {
                            if (length > this.windowThreshold) {
                                length = this.windowThreshold;
                            }
                            while (window < length) {
                                String corpus = line.substring(0, window);
                                if (!DWConstants.PUNCTUATION_REGEX.matcher(corpus).matches()) {
                                    corpus = DWConstants.PUNCTUATION_END_REGEX
                                            .matcher(DWConstants.PUNCTUATION_START_REGEX.matcher(corpus).replaceAll(""))
                                            .replaceAll("");
                                    int corpusLength = corpus.length();
                                    if (corpusLength >= 2 && !DWConstants.ENGLISH_WORD_REGEX.matcher(corpus).matches()
                                            && !DWConstants.NEW_WORD_NOISE_REGEX.matcher(corpus).find()
                                            && ((!corpus.startsWith("氏") && !corpus.startsWith("记"))
                                            || corpusLength == 2)
                                            && !doneSet.contains(corpus)) {
                                        double[] stat = this.normalAnalyzer.search(corpus);
                                        if (stat != null) {
                                            int i = 1;
                                            double frequency = stat[i--];
                                            if (frequency >= this.frequencyMin) {
                                                StringBuilder reverseCorpus = new StringBuilder(corpus);
                                                reverseCorpus.reverse();
                                                double leftEntropy = this.reverseAnalyzer
                                                        .searchEntropy(reverseCorpus.toString());
                                                reverseCorpus.delete(0, reverseCorpus.length());
                                                double rightEntropy = stat[i];
                                                double entropy = leftEntropy;
                                                if (entropy > rightEntropy) {
                                                    entropy = rightEntropy;
                                                }
                                                if (entropy >= this.entropyMin) {
                                                    double clotting = this.computeClotting(corpus, corpus.length() - 1,
                                                            frequency, total, this.normalAnalyzer);
                                                    if (clotting >= this.clottingMin) {
                                                        out.write(new StringBuilder(corpus).append('\t')
                                                                .append(frequency).append('\t').append(leftEntropy)
                                                                .append('\t').append(rightEntropy).append('\t')
                                                                .append(entropy).append('\t').append(clotting)
                                                                .toString());
                                                        out.newLine();
                                                    }
                                                }
                                            }
                                        }
                                        doneSet.add(corpus);
                                    }
                                }
                                ++window;
                            }
                        }
                    }
                }
                line = in.readLine();
            }
            doneSet.clear();
            in.close();
            in = null;
            out.flush();
            out.close();
            out = null;
        } catch (UnsupportedEncodingException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        } catch (FileNotFoundException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        } catch (IOException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        }
        NewWordMiner.LOGGER.info(new StringBuilder("miningNewWord: ").append(System.currentTimeMillis() - start)
                .append("ms.").toString());
    }

    /**
     * 整个新词发现的全流程
     */
    public void overall() {
        long start = System.currentTimeMillis();
        this.collectCorpus();
        this.mergeCorpus();
        this.generateCorpusIndex();
        this.miningNewWord();
        NewWordMiner.LOGGER.info(
                new StringBuilder("overall: ").append(System.currentTimeMillis() - start).append("ms.").toString());
    }

    /**
     * 计算输入语料的凝固度，凝固度的计算方法是：输入语料的频率占比除以输入语料所有缝的最大联合概率，输入语料所有缝的联合概率是指将输入语料按照所有可能的方式切分成多个子文本后，这些子文本的频率占比的乘积，输入语料所有缝的最大联合概率是指输入语料所有缝的联合概率中的最大值
     *
     * @param corpus         输入语料
     * @param gap            输入语料的全部缝数
     * @param frequency      输入语料的频率
     * @param total          语料库中所有语料的总频率
     * @param corpusAnalyzer 语料分析器
     * @return 输入语料的凝固度
     */
    private double computeClotting(String corpus, int gap, double frequency, int total, CorpusAnalyzer corpusAnalyzer) {
        int i = 0;
        double jointProbabilityMax = Integer.MIN_VALUE;
        List<boolean[]> allSplitCase = StringUtil.generateAllSplitCase(gap);
        int size = allSplitCase.size();
        while (i < size) {
            int j = 0;
            double jointProbability = 1.00D;
            boolean[] splitCase = allSplitCase.get(i++);
            int length = splitCase.length;
            StringBuilder text = new StringBuilder();
            while (j < length) {
                text.append(corpus.charAt(j));
                if (splitCase[j++]) {
                    jointProbability = (corpusAnalyzer.searchFrequency(text.toString()) / total) * jointProbability;
                    text.delete(0, text.length());
                }
            }
            text.append(corpus.charAt(j));
            jointProbability = (corpusAnalyzer.searchFrequency(text.toString()) / total) * jointProbability;
            text.delete(0, text.length());
            if (jointProbabilityMax < jointProbability) {
                jointProbabilityMax = jointProbability;
            }
        }
        return (frequency / total) / jointProbabilityMax;
    }

    /**
     * 序列化双数组Trie树（DAT）数据结构写入到索引文件中，DAT的结构是：一个DAT对象包含一个base数组、一个check数组、一个entropy数组和一个scope数组，base数组和check数组共同描述了DAT树的结构，entropy数组存储了每个节点的熵值，scope数组存储了以从树根到当前节点为止为前缀的字符串在语料库里出现的频率
     *
     * @param corpusType  语料类型，normal表示正序、reverse表示逆序
     * @param corpusTotal 语料库中所有语料的总频率
     * @param corpusSize  语料库中语料的数量
     * @param datIndex    双数组Trie树索引对象
     * @param indexDir    索引文件目录
     */
    private void write(String corpusType, int corpusTotal, int corpusSize, Index4NewWordObject datIndex, File indexDir) {
        StringBuilder name = new StringBuilder(corpusType);
        name.append('.');
        int length = name.length();
        try {
            FileOutputStream out = new FileOutputStream(
                    new File(indexDir, name.append(FileNames.META.getName()).toString()));
            name.delete(length, name.length());
            ByteBuffer data = ByteBuffer.allocate(8);
            data.putInt(corpusTotal);
            data.putInt(corpusSize);
            out.write(data.array());
            out.flush();
            out.close();

            double[] entropy = datIndex.getEntropy();
            int[] scope = datIndex.getScope();
            int size = entropy.length;
            int i = 0;
            data = ByteBuffer.allocate(size * 12 + 4);
            data.putInt(size);
            while (i < size) {
                data.putDouble(entropy[i]);
                data.putInt(scope[i++]);
            }
            entropy = null;
            scope = null;
            out = new FileOutputStream(new File(indexDir, name.append(FileNames.STAT.getName()).toString()));
            name.delete(length, name.length());
            out.write(data.array());
            out.flush();
            out.close();

            int[] base = datIndex.getBase();
            int[] check = datIndex.getCheck();
            size = base.length;
            data = ByteBuffer.allocate(size * 8 + 4);
            data.putInt(size);
            i = 0;
            while (i < size) {
                data.putInt(base[i]);
                data.putInt(check[i++]);
            }
            base = null;
            check = null;
            out = new FileOutputStream(new File(indexDir, name.append(FileNames.CODE.getName()).toString()));
            name.delete(0, name.length());
            out.write(data.array());
            out.flush();
            out.close();
            out = null;
        } catch (FileNotFoundException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        } catch (IOException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        }
    }

    /**
     * 双倍扩容双数组Trie树（DAT）数据结构，DAT树的结构是：一个DAT对象包含一个base数组、一个check数组、一个entropy数组和一个scope数组，base数组和check数组共同描述了DAT树的结构，entropy数组存储了每个节点的熵值，scope数组存储了以从树根到当前节点为止为前缀的字符串在语料库里出现的频率
     *
     * @param capacity 当前容量
     * @param base     当前base数组
     * @param check    当前check数组
     * @param entropy  当前entropy数组
     * @param scope    当前scope数组
     * @return 扩容后的DAT索引对象
     */
    private Index4NewWordObject dilatate(int capacity, int[] base, int[] check, double[] entropy, int[] scope) {
        int[] oldBase = base;
        int[] oldCheck = check;
        double[] oldEntropy = entropy;
        int[] oldScope = scope;
        int newCapacity = 2 * capacity;
        base = new int[newCapacity];
        check = new int[newCapacity];
        entropy = new double[newCapacity];
        scope = new int[newCapacity];
        System.arraycopy(oldBase, 0, base, 0, capacity);
        System.arraycopy(oldCheck, 0, check, 0, capacity);
        System.arraycopy(oldEntropy, 0, entropy, 0, capacity);
        System.arraycopy(oldScope, 0, scope, 0, capacity);
        oldBase = null;
        oldCheck = null;
        oldEntropy = null;
        oldScope = null;
        int i = capacity;
        while (i < newCapacity) {
            base[i] = Integer.MIN_VALUE;
            check[i] = Integer.MIN_VALUE;
            entropy[i] = 0.00D;
            scope[i++] = 0;
        }
        return new Index4NewWordObject(newCapacity, base, check, entropy, scope);
    }

    /**
     * 生成最小可用编码下的双数组Trie树（DAT）索引结构，DAT树的结构是：一个DAT对象包含一个base数组、一个check数组、一个entropy数组和一个scope数组，base数组和check数组共同描述了DAT树的结构，entropy数组存储了每个节点的熵值，scope数组存储了以从树根到当前节点为止为前缀的字符串在语料库里出现的频率
     *
     * @param currCode 编码的当前起始位置
     * @param capacity 当前容量
     * @param base     当前base数组
     * @param check    当前check数组
     * @param entropy  当前entropy数组
     * @param scope    当前scope数组
     * @return 最小可用编码下的双数组Trie树（DAT）索引结构
     */
    private MinFreeCodeIndexObject generateFreeCode(int currCode, int capacity, int[] base, int[] check, double[] entropy,
                                                    int[] scope) {
        while (currCode < capacity) {
            if (check[currCode] <= Integer.MIN_VALUE) {
                break;
            }
            ++currCode;
        }
        if (currCode >= capacity) {
            return new MinFreeCodeIndexObject(capacity, this.dilatate(capacity, base, check, entropy, scope));
        } else {
            return new MinFreeCodeIndexObject(currCode, null);
        }
    }

    /**
     * 生成最小可用编码下base值的双数组Trie树（DAT）索引结构，DAT树的结构是：一个DAT对象包含一个base数组、一个check数组、一个entropy数组和一个scope数组，base数组和check数组共同描述了DAT树的结构，entropy数组存储了每个节点的熵值，scope数组存储了以从树根到当前节点为止为前缀的字符串在语料库里出现的频率
     *
     * @param size        子节点数量
     * @param children    子节点列表
     * @param minFreeCode 最小可用编码
     * @param capacity    容量
     * @param base        base数组
     * @param check       check数组
     * @param entropy     entropy数组
     * @param scope       scope数组
     * @return 最小可用编码下base值的双数组Trie树（DAT）索引结构
     */
    private MinFreeCodeIndexObject generateBaseValue(int size, List<TrieNode4NewWordObject> children, int minFreeCode,
                                                     int capacity, int[] base, int[] check, double[] entropy, int[] scope) {
        Index4NewWordObject index = null;
        int i = 0;
        int firstKey = children.get(i++).getKey();
        int baseValue = minFreeCode - firstKey;
        while (i < size) {
            int tempCode = baseValue + children.get(i).getKey();
            while (tempCode >= capacity) {
                index = this.dilatate(capacity, base, check, entropy, scope);
                capacity = index.getCapacity();
                base = index.getBase();
                check = index.getCheck();
                entropy = index.getEntropy();
                scope = index.getScope();
            }
            if (check[tempCode] > Integer.MIN_VALUE) {
                i = 1;
                MinFreeCodeIndexObject codeIndex = this.generateFreeCode(baseValue + firstKey + 1, capacity, base, check,
                        entropy, scope);
                index = (Index4NewWordObject) codeIndex.getIndex();
                if (index != null) {
                    capacity = index.getCapacity();
                    base = index.getBase();
                    check = index.getCheck();
                    entropy = index.getEntropy();
                    scope = index.getScope();
                }
                baseValue = codeIndex.getCode() - firstKey;
            } else {
                ++i;
            }
        }
        return new MinFreeCodeIndexObject(baseValue, index);
    }

    /**
     * 使用输入的Trie树索引结构构建双数组Trie树（DAT）索引结构，DAT树的结构是：一个DAT对象包含一个base数组、一个check数组、一个entropy数组和一个scope数组，base数组和check数组共同描述了DAT树的结构，entropy数组存储了每个节点的熵值，scope数组存储了以从树根到当前节点为止为前缀的字符串在语料库里出现的频率
     *
     * @param trieTree 输入的Trie树索引结构
     * @return 构建好了的双数组Trie树（DAT）索引结构
     */
    @SuppressWarnings("unchecked")
    private Index4NewWordObject buildDat(LinkedList<TrieNode4NewWordObject> trieTree) {
        int minFreeCode = Character.MAX_VALUE + 1;
        int[] base = new int[minFreeCode];
        int[] check = new int[minFreeCode];
        double[] entropy = new double[minFreeCode];
        int[] scope = new int[minFreeCode];
        for (int i = 0; i < minFreeCode; i++) {
            base[i] = Integer.MIN_VALUE;
            check[i] = Integer.MIN_VALUE;
        }
        for (TrieNode4NewWordObject firstTrieNode : trieTree) {
            firstTrieNode.setCode(firstTrieNode.getKey());
        }
        int capacity = minFreeCode;
        Collections.sort(trieTree, this.childrenNumComparator);
        int i = trieTree.size();
        int j = 0;
        while (trieTree.size() > 0) {
            // 获得待处理节点，同时在容器中移除此节点。
            TrieNode4NewWordObject node = trieTree.pollFirst();
            int code = node.getCode();
            entropy[code] = this.computeEntropy(node.getNeighbor());
            scope[code] = node.getScope();
            List<TrieNode4NewWordObject> children = (List<TrieNode4NewWordObject>) node.getChildren();
            if (children != null) {
                int size = children.size();
                if (size >= 1) {
                    while (minFreeCode >= capacity) {
                        Index4NewWordObject index = this.dilatate(capacity, base, check, entropy, scope);
                        capacity = index.getCapacity();
                        base = index.getBase();
                        check = index.getCheck();
                        entropy = index.getEntropy();
                        scope = index.getScope();
                    }
                    // 获得DAT数组中最小可用位移
                    MinFreeCodeIndexObject codeIndex = this.generateBaseValue(size, children, minFreeCode, capacity, base,
                            check, entropy, scope);
                    Index4NewWordObject index = (Index4NewWordObject) codeIndex.getIndex();
                    if (index != null) {
                        capacity = index.getCapacity();
                        base = index.getBase();
                        check = index.getCheck();
                        entropy = index.getEntropy();
                        scope = index.getScope();
                    }
                    int baseValue = codeIndex.getCode();
                    base[code] = baseValue;
                    j = j + size;
                    // 添加未处理节点到处理容器中
                    int k = 0;
                    while (k < size) {
                        TrieNode4NewWordObject child = children.get(k++);
                        int childCode = baseValue + child.getKey();
                        check[childCode] = code;
                        child.setCode(childCode);
                        trieTree.add(child);
                    }
                    codeIndex = this.generateFreeCode(minFreeCode, capacity, base, check, entropy, scope);
                    index = (Index4NewWordObject) codeIndex.getIndex();
                    if (index != null) {
                        capacity = index.getCapacity();
                        base = index.getBase();
                        check = index.getCheck();
                        entropy = index.getEntropy();
                        scope = index.getScope();
                    }
                    minFreeCode = codeIndex.getCode();
                }
            }
            if (--i <= 0) {
                Collections.sort(trieTree, this.childrenNumComparator);
                i = j;
                j = 0;
            }
        }
        i = capacity - 1;
        while (i >= 0) {
            if (check[i] <= Integer.MIN_VALUE) {
                --i;
            } else {
                break;
            }
        }
        capacity = i + 1;
        int codeCapacity = capacity + Character.MAX_VALUE + 1;
        int[] finalBase = new int[codeCapacity];
        int[] finalCheck = new int[codeCapacity];
        double[] finalEntropy = new double[capacity];
        int[] finalScope = new int[capacity];
        int currCapacity = base.length;
        if (currCapacity >= codeCapacity) {
            System.arraycopy(base, 0, finalBase, 0, codeCapacity);
            System.arraycopy(check, 0, finalCheck, 0, codeCapacity);
        } else {
            System.arraycopy(base, 0, finalBase, 0, currCapacity);
            System.arraycopy(check, 0, finalCheck, 0, currCapacity);
            while (currCapacity < codeCapacity) {
                finalBase[currCapacity] = Integer.MIN_VALUE;
                finalCheck[currCapacity++] = Integer.MIN_VALUE;
            }
        }
        System.arraycopy(entropy, 0, finalEntropy, 0, capacity);
        System.arraycopy(scope, 0, finalScope, 0, capacity);
        base = null;
        check = null;
        entropy = null;
        scope = null;
        return new Index4NewWordObject(capacity, finalBase, finalCheck, finalEntropy, finalScope);
    }

    /**
     * 根据以从树根到当前节点为止为前缀的所有下一个邻居字符的统计信息，key为邻居字符，value为与key对应邻居字符在语料库里出现的频率，计算以从树根到当前节点为止为前缀的字符串的熵值
     *
     * @param neighbor 以从树根到当前节点为止为前缀的所有下一个邻居字符的统计信息，key为邻居字符，value为与key对应邻居字符在语料库里出现的频率
     * @return 以从树根到当前节点为止为前缀的字符串的熵值
     */
    private double computeEntropy(Map<Character, Integer> neighbor) {
        int i = 0;
        int size = neighbor.size();
        double sum = 0.00D;
        int[] values = new int[size];
        Iterator<Integer> iterator = neighbor.values().iterator();
        while (iterator.hasNext()) {
            int value = iterator.next().intValue();
            values[i++] = value;
            sum = value + sum;
        }
        i = 0;
        double entropy = 0.00D;
        while (i < size) {
            double probability = values[i++] / sum;
            entropy = entropy - (probability * (Math.log10(probability) / Math.log10(2.00D)));
        }
        return entropy;
    }

    /**
     * 根据输入的按字符串升序排序后的语料文件构建Trie树索引结构
     *
     * @param file 输入的按字符串升序排序后的语料文件
     * @return 构建好了的Trie树索引结构
     */
    private LinkedList<TrieNode4NewWordObject> buildCorpus(File file) {
        LinkedList<TrieNode4NewWordObject> trieTree = new LinkedList<TrieNode4NewWordObject>();
        try {
            BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), this.charset));
            String lastIndexWord = in.readLine();
            if (lastIndexWord != null) {
                String lastFirstWord = String.valueOf(lastIndexWord.charAt(0));
                TrieNode4NewWordObject lastTree = this.initTrieTree(lastIndexWord);
                while (true) {
                    String currIndexWord = in.readLine();
                    if (currIndexWord == null) {
                        break;
                    }
                    if (currIndexWord.startsWith(lastFirstWord)) {
                        this.perfectTrieTree(currIndexWord, lastTree);
                    } else {
                        trieTree.add(lastTree);
                        lastIndexWord = currIndexWord;
                        lastFirstWord = String.valueOf(lastIndexWord.charAt(0));
                        lastTree = this.initTrieTree(lastIndexWord);
                    }
                }
                trieTree.add(lastTree);
            }
            in.close();
            in = null;
        } catch (UnsupportedEncodingException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        } catch (FileNotFoundException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        } catch (IOException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        }
        return trieTree;
    }

    /**
     * 使用输入的文本语料初始化生成一棵Trie树，这棵Trie树的高度就是输入文本语料的字符数，也就是说这棵Trie树就是一个链表
     *
     * @param indexWord 输入的文本语料
     * @return 初始化生成的一棵Trie树，这棵Trie树的高度就是输入文本语料的字符数，也就是说这棵Trie树就是一个链表
     */
    @SuppressWarnings("unchecked")
    private TrieNode4NewWordObject initTrieTree(String indexWord) {
        int length = indexWord.length();
        int i = length;
        char lastChar = indexWord.charAt(--i);
        TrieNode4NewWordObject trieTree = new TrieNode4NewWordObject(lastChar, new HashMap<Character, Integer>());
        this.updateNeighbor(length, trieTree.getNeighbor());
        while (i >= 1) {
            TrieNode4NewWordObject tempTree = trieTree;
            Map<Character, Integer> neighbor = new HashMap<Character, Integer>();
            neighbor.put(Character.valueOf(lastChar), Integer.valueOf(1));
            lastChar = indexWord.charAt(--i);
            trieTree = new TrieNode4NewWordObject(lastChar, neighbor);
            List<TrieNode4NewWordObject> children = (List<TrieNode4NewWordObject>) trieTree.getChildren();
            if (children == null) {
                children = new ArrayList<TrieNode4NewWordObject>();
            }
            children.add(tempTree);
            trieTree.setChildren(children);
        }
        return trieTree;
    }

    /**
     * 输入语料长度小于新词发现成词的最大长度时，根据配置中的随机次数更新语料结尾位置下一个邻居字符统计信息
     *
     * @param length   输入语料长度
     * @param neighbor 以当前输入语料为前缀的所有下一个邻居字符的统计信息，key为邻居字符，value为与key对应邻居字符在语料库里出现的频率
     */
    private void updateNeighbor(int length, Map<Character, Integer> neighbor) {
        if (length < this.windowThreshold) {
            int i = 0;
            Random random = new Random();
            while (i++ < this.endNeighborNum) {
                Character randomChar = Character.valueOf((char) random.nextInt(Character.MAX_VALUE + 1));
                Integer count = neighbor.get(randomChar);
                if (count != null) {
                    neighbor.put(randomChar, Integer.valueOf(count.intValue() + 1));
                } else {
                    neighbor.put(randomChar, Integer.valueOf(1));
                }
            }
        }
    }

    /**
     * 使用输入的文本语料完善当前Trie树
     *
     * @param indexWord 输入的文本语料
     * @param currTree  待完善的当前Trie树
     */
    private void perfectTrieTree(String indexWord, TrieNode4NewWordObject currTree) {
        if (StringUtil.isEmpty(indexWord)) {
            return;
        }
        int i = 0;
        if (currTree == null) {
            currTree = new TrieNode4NewWordObject(indexWord.charAt(i++), new HashMap<Character, Integer>());
        } else {
            ++i;
            currTree.setScope(currTree.getScope() + 1);
        }
        TrieNode4NewWordObject treePointer = currTree;
        int length = indexWord.length();
        while (i < length) {
            treePointer = this.perfectTrieTree(indexWord.charAt(i++), treePointer);
        }
        this.updateNeighbor(length, treePointer.getNeighbor());
    }

    /**
     * 使用输入的语料字符编码完善当前Trie树节点
     *
     * @param tempKey     输入的语料字符编码
     * @param treePointer 待完善的当前Trie树节点
     * @return 输入语料字符编码对应的Trie树节点
     */
    @SuppressWarnings("unchecked")
    private TrieNode4NewWordObject perfectTrieTree(int tempKey, TrieNode4NewWordObject treePointer) {
        Character tempChar = Character.valueOf((char) tempKey);
        TrieNode4NewWordObject tempTree = new TrieNode4NewWordObject(tempKey, new HashMap<Character, Integer>());
        List<TrieNode4NewWordObject> children = (List<TrieNode4NewWordObject>) treePointer.getChildren();
        if (children == null || children.size() <= 0) {
            if (children == null) {
                children = new ArrayList<TrieNode4NewWordObject>();
            }
            treePointer.getNeighbor().put(tempChar, Integer.valueOf(1));
            children.add(tempTree);
        } else {
            int j = Collections.binarySearch(children, tempTree, this.trieNodeComparator);
            if (j >= 0) {
                Map<Character, Integer> neighbor = treePointer.getNeighbor();
                neighbor.put(tempChar, Integer.valueOf(neighbor.get(tempChar).intValue() + 1));
                tempTree = children.get(j);
                tempTree.setScope(tempTree.getScope() + 1);
            } else {
                treePointer.getNeighbor().put(tempChar, Integer.valueOf(1));
                children.add(tempTree);
            }
        }
        treePointer.setChildren(children);
        treePointer = tempTree;
        return treePointer;
    }

    /**
     * 简单语料合并器线程
     */
    private class CorpusSimpleMerger implements Runnable {

        /**
         * 待合并的语料文件列表
         */
        private File[] files = null;

        /**
         * 合并输出语料文件的父目录
         */
        private File outParentDir = null;

        /**
         * 语料类型名称
         */
        private String name = null;

        /**
         * 多线程同步计数器
         */
        private CountDownLatch downLatch = null;

        /**
         * 构造方法
         *
         * @param files        待合并的语料文件列表
         * @param outParentDir 合并输出语料文件的父目录
         * @param name         语料类型名称
         * @param downLatch    多线程同步计数器
         */
        public CorpusSimpleMerger(File[] files, File outParentDir, String name, CountDownLatch downLatch) {
            this.files = files;
            this.outParentDir = outParentDir;
            this.name = name;
            this.downLatch = downLatch;
        }

        /**
         * 简单语料合并多线程运行方法
         */
        @Override
        public void run() {
            int length = this.files.length;
            if (length > 0) {
                File[] prepareFiles = NewWordMiner.this.prepareFiles4Merge(length, this.files, this.outParentDir,
                        this.name);
                try {
                    File mergeDir = prepareFiles[1];
                    NewWordMiner.this.merge(this.files, mergeDir, prepareFiles[0], 1);
                    FileUtil.deleteFile(mergeDir);
                    this.downLatch.countDown();
                } catch (IOException e) {
                    this.downLatch.countDown();
                    NewWordMiner.LOGGER.error(e.getMessage(), e);
                } catch (Throwable e) {
                    this.downLatch.countDown();
                    NewWordMiner.LOGGER.error(e.getMessage(), e);
                }
            } else {
                this.downLatch.countDown();
            }
        }

    }

    /**
     * 语料合并器线程
     */
    private class CorpusMerger implements Runnable {

        /**
         * 待合并的语料文件列表所在目录
         */
        private File srcDir = null;

        /**
         * 结束标志文件
         */
        private File emptyFile = null;

        /**
         * 存放合并后语料文件的异步队列
         */
        private LinkedBlockingQueue<File> resultQueue = null;

        /**
         * 构造方法
         *
         * @param srcDir      待合并的语料文件列表所在目录
         * @param emptyFile   结束标志文件
         * @param resultQueue 存放合并后语料文件的异步队列
         */
        public CorpusMerger(File srcDir, File emptyFile, LinkedBlockingQueue<File> resultQueue) {
            this.srcDir = srcDir;
            this.emptyFile = emptyFile;
            this.resultQueue = resultQueue;
        }

        /**
         * 语料合并多线程运行方法
         */
        @Override
        public void run() {
            File[] files = this.srcDir.listFiles(NewWordMiner.this.corpusFileFilter);
            int length = files.length;
            if (length > 0) {
                int i = 0;
                File parentDir = this.srcDir.getParentFile();
                File[] prepareFiles = NewWordMiner.this.prepareFiles4Merge(length, files, parentDir,
                        this.srcDir.getName());
                try {
                    File outFile = prepareFiles[i++];
                    File mergeDir = prepareFiles[i];
                    String name = outFile.getName();
                    int index = name.lastIndexOf(".");
                    StringBuilder finalName = new StringBuilder(name);
                    finalName.insert(index, NewWordMiner.this.merge(files, mergeDir, outFile, 1));
                    FileUtil.deleteFile(mergeDir);
                    finalName.insert(index, '_');
                    File finalFile = new File(parentDir, finalName.toString());
                    finalName.delete(0, finalName.length());
                    outFile.renameTo(finalFile);
                    this.resultQueue.put(finalFile);
                } catch (IOException e) {
                    try {
                        this.resultQueue.put(this.emptyFile);
                    } catch (InterruptedException e1) {
                        NewWordMiner.LOGGER.error(e1.getMessage(), e1);
                    }
                    NewWordMiner.LOGGER.error(e.getMessage(), e);
                } catch (InterruptedException e) {
                    try {
                        this.resultQueue.put(this.emptyFile);
                    } catch (InterruptedException e1) {
                        NewWordMiner.LOGGER.error(e1.getMessage(), e1);
                    }
                    NewWordMiner.LOGGER.error(e.getMessage(), e);
                } catch (Throwable e) {
                    try {
                        this.resultQueue.put(this.emptyFile);
                    } catch (InterruptedException e1) {
                        NewWordMiner.LOGGER.error(e1.getMessage(), e1);
                    }
                    NewWordMiner.LOGGER.error(e.getMessage(), e);
                }
            } else {
                try {
                    this.resultQueue.put(this.emptyFile);
                } catch (InterruptedException e) {
                    NewWordMiner.LOGGER.error(e.getMessage(), e);
                }
            }
        }

    }

    /**
     * 为语料文件合并准备所必需的文件信息，包括最终的合并输出语料文件和合并过程所需要的临时目录
     *
     * @param length    待合并的语料文件列表的长度
     * @param srcFiles  待合并的语料文件列表
     * @param parentDir 合并输出语料文件的父目录
     * @param name      语料类型名称
     * @return 语料文件合并所必需的文件信息，包括最终的合并输出语料文件和合并过程所需要的临时目录
     */
    private File[] prepareFiles4Merge(int length, File[] srcFiles, File parentDir, String name) {
        int i = 0;
        int total = 0;
        int size = 0;
        while (i < length) {
            Matcher matcher = DWConstants.CORPUS_FILE_STAT_REGEX.matcher(srcFiles[i++].getName());
            if (matcher.find()) {
                total = Integer.parseInt(matcher.group(1)) + total;
                String currSize = matcher.group(2);
                if (!StringUtil.isEmpty(currSize)) {
                    size = Integer.parseInt(currSize) + size;
                }
            }
        }
        StringBuilder fileName = new StringBuilder(name);
        fileName.append('_');
        length = fileName.length();
        fileName.append(total);
        if (size > 0) {
            fileName.append('_');
            fileName.append(size);
        }
        fileName.append('.').append(FileNames.TXT.getName());
        File outFile = new File(parentDir, fileName.toString());
        fileName.delete(length, fileName.length());
        if (outFile.exists()) {
            outFile.delete();
        }
        fileName.append(FileNames.MERGE.getName());
        File mergeDir = new File(parentDir, fileName.toString());
        fileName.delete(0, fileName.length());
        if (mergeDir.exists()) {
            FileUtil.deleteFile(mergeDir);
        }
        mergeDir.mkdir();
        return new File[]{outFile, mergeDir};
    }

    /**
     * 有序合并特征数据文件
     *
     * @param files      待合并的特征文件列表
     * @param mergeDir   文件合并目录
     * @param result     存放最终合并结果的特征数据文件
     * @param mergeCount 合并深度
     * @throws IOException
     */
    private int merge(File[] files, File mergeDir, File result, int mergeCount) throws IOException {
        int length = files.length;
        if (length == 1) {
            return this.copyFile(files[0], result);
        }
        File tempMergeDir = new File(mergeDir, String.valueOf(mergeCount));
        if (!tempMergeDir.exists()) {
            tempMergeDir.mkdir();
        }
        int i = 0;
        StringBuilder name = new StringBuilder(FileNames.TXT.getName());
        name.insert(0, '.');
        int baseLength = name.length();
        while (i < length) {
            name.insert(0, i);
            if (i == length - 1) {
                this.copyFile(files[i], new File(tempMergeDir, name.toString())); // 最后一个文件不需要合并
                break;
            }
            BufferedReader in1 = new BufferedReader(new InputStreamReader(new FileInputStream(files[i]), this.charset));
            BufferedReader in2 = new BufferedReader(
                    new InputStreamReader(new FileInputStream(files[i + 1]), this.charset));
            i = i + 2;
            BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                    new FileOutputStream(new File(tempMergeDir, name.toString())), this.charset));
            name.delete(0, name.length() - baseLength);
            String line1 = in1.readLine();
            String line2 = in2.readLine();
            while (line1 != null && line2 != null) {
                if (this.stringComparator.compare(line1, line2) <= 0) {
                    out.write(line1);
                    out.newLine();
                    line1 = in1.readLine();
                } else {
                    out.write(line2);
                    out.newLine();
                    line2 = in2.readLine();
                }
            }
            while (line1 != null) {
                out.write(line1);
                out.newLine();
                line1 = in1.readLine();
            }
            while (line2 != null) {
                out.write(line2);
                out.newLine();
                line2 = in2.readLine();
            }
            in1.close();
            in1 = null;
            in2.close();
            in2 = null;
            out.flush();
            out.close();
            out = null;
        }
        name.delete(0, name.length());
        return this.merge(tempMergeDir.listFiles(), mergeDir, result, ++mergeCount);
    }

    /**
     * 拷贝文件
     *
     * @param from 待拷贝的源文件
     * @param to   拷贝的目标文件
     * @return 拷贝文件的行数
     * @throws IOException
     */
    private int copyFile(File from, File to) throws IOException {
        int size = 0;
        BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(from), this.charset));
        BufferedWriter out = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(to), this.charset));
        String line = in.readLine();
        while (line != null) {
            line = line.trim();
            if (!StringUtil.isEmpty(line)) {
                ++size;
                out.write(line);
                out.newLine();
            }
            line = in.readLine();
        }
        in.close();
        in = null;
        out.flush();
        out.close();
        out = null;
        return size;
    }

    /**
     * 销毁整个新词挖掘器对象
     */
    public void destroy() {
        this.threadPool.shutdown();
        this.threadPool = null;
        this.config = null;
        this.srcDir = null;
        this.workspaceDir = null;
        this.directoryFilter = null;
        this.corpusFileFilter = null;
        this.stringComparator = null;
        this.trieNodeComparator = null;
        this.childrenNumComparator = null;
        this.normalAnalyzer = null;
        this.reverseAnalyzer = null;
        NewWordMiner.instance = null;
    }

    /**
     * 获取新词发现成词的各种统计信息，包括频率、左右邻居熵值、凝固度等
     *
     * @param newWord 输入的新词发现的词
     * @return 新词发现成词的各种统计信息，包括频率、左右邻居熵值、凝固度等
     */
    public String getNewWordStats(String newWord) {
        long start = System.currentTimeMillis();
        if (!this.workspaceDir.exists()) {
            this.workspaceDir.mkdir();
            NewWordMiner.LOGGER.info(
                    new StringBuilder("getNewWordStats: ").append(System.currentTimeMillis() - start).append("ms.").toString());
            return null;
        }
        File corpusDir = new File(this.workspaceDir, FileNames.CORPUS.getName());
        if (!corpusDir.exists()) {
            NewWordMiner.LOGGER.info(
                    new StringBuilder("getNewWordStats: ").append(System.currentTimeMillis() - start).append("ms.").toString());
            return null;
        }
        File indexDir = new File(corpusDir, FileNames.INDEX.getName());
        if (!indexDir.exists()) {
            NewWordMiner.LOGGER.info(
                    new StringBuilder("getNewWordStats: ").append(System.currentTimeMillis() - start).append("ms.").toString());
            return null;
        }
        if (this.normalAnalyzer == null) {
            synchronized (NewWordMiner.normalLock) {
                if (this.normalAnalyzer == null) {
                    this.normalAnalyzer = new CorpusAnalyzer(FileNames.NORMAL.getName(), indexDir);
                }
            }
        }
        int total = this.normalAnalyzer.getTotal();
        if (this.reverseAnalyzer == null) {
            synchronized (NewWordMiner.reverseLock) {
                if (this.reverseAnalyzer == null) {
                    this.reverseAnalyzer = new CorpusAnalyzer(FileNames.REVERSE.getName(), indexDir);
                }
            }
        }
        String result = null;
        double[] stat = this.normalAnalyzer.search(newWord);
        if (stat != null) {
            int i = 1;
            double frequency = stat[i--];
            StringBuilder reverseCorpus = new StringBuilder(newWord);
            reverseCorpus.reverse();
            double leftEntropy = this.reverseAnalyzer.searchEntropy(reverseCorpus.toString());
            if (leftEntropy <= 0.00D) {
                leftEntropy = 0.00000001D;
            }
            reverseCorpus.delete(0, reverseCorpus.length());
            double rightEntropy = stat[i];
            if (rightEntropy <= 0.00D) {
                rightEntropy = 0.00000001D;
            }
            double entropy = leftEntropy;
            if (entropy > rightEntropy) {
                entropy = rightEntropy;
            }
            result = new StringBuilder(newWord).append('\t').append(frequency).append('\t').append(leftEntropy)
                    .append('\t').append(rightEntropy).append('\t').append(entropy).append('\t')
                    .append(this.computeClotting(newWord, newWord.length() - 1, frequency, total, this.normalAnalyzer))
                    .toString();
        }
        NewWordMiner.LOGGER
                .info(new StringBuilder("getNewWordStats: ").append(System.currentTimeMillis() - start).append("ms.").toString());
        return result;
    }

    /**
     * 挑选新词发现的词中明显不是新词的词作为新词发现的案例，供人工审核使用
     */
    public void pickObviousNewWordCase() {
        long start = System.currentTimeMillis();
        if (!this.workspaceDir.exists()) {
            this.workspaceDir.mkdir();
            NewWordMiner.LOGGER.info(new StringBuilder("pickObviousNewWordCase: ")
                    .append(System.currentTimeMillis() - start).append("ms.").toString());
            return;
        }
        File newWordFile = new File(this.workspaceDir,
                new StringBuilder(FileNames.NEW_WORD.getName()).append('.').append(FileNames.TXT.getName()).toString());
        if (!newWordFile.exists()) {
            NewWordMiner.LOGGER.info(new StringBuilder("pickObviousNewWordCase: ")
                    .append(System.currentTimeMillis() - start).append("ms.").toString());
            return;
        }
        File caseFile = new File(this.workspaceDir,
                new StringBuilder(FileNames.CASE.getName()).append('.').append(FileNames.TXT.getName()).toString());
        if (caseFile.exists()) {
            caseFile.delete();
        }
        try {
            BufferedWriter out = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(caseFile), this.charset));
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(new FileInputStream(newWordFile), this.charset));
            String line = in.readLine();
            while (line != null) {
                String newWord = DWConstants.SPACE_REGEX.split(line, 0)[0];
                Analyzer tokenizer = new IKAnalyzer(IKAnalyzer.IK_ANALYZE_TYPE_MAP.get(Analyzers.IK_SMART.getName()));
                TokenStream tokenStream = tokenizer.tokenStream(StringUtil.STRING_EMPTY,
                        new StringReader(newWord));
                tokenizer.close();
                tokenizer = null;
                CharTermAttribute token = tokenStream.addAttribute(CharTermAttribute.class);
                tokenStream.reset();
                List<String> terms = new ArrayList<String>();
                while (tokenStream.incrementToken()) {
                    terms.add(token.toString());
                }
                if (terms.size() != 1 && TypeAnalyzer.query(newWord).types.length == 0
                        && TagAnalyzer.query(newWord).tags.length == 0) {
                    out.write(line);
                    out.newLine();
                }
                line = in.readLine();
            }
            in.close();
            in = null;
            out.flush();
            out.close();
            out = null;
        } catch (UnsupportedEncodingException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        } catch (FileNotFoundException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        } catch (IOException e) {
            NewWordMiner.LOGGER.error(e.getMessage(), e);
        }
        NewWordMiner.LOGGER.info(new StringBuilder("pickObviousNewWordCase: ").append(System.currentTimeMillis() - start)
                .append("ms.").toString());
    }

    /**
     * 加载新词发现文件生成Java Map对象，key为新词发现的词，value为新词发现成词的所有信息，包括词、频率、左右邻居熵值、凝固度等
     *
     * @param path    存放新词发现结果的文件路径
     * @param charset 数据编码
     * @return Java Map对象，key为新词发现的词，value为新词发现成词的所有信息，包括词、频率、左右邻居熵值、凝固度等
     * @throws IOException
     */
    @SuppressWarnings("unused")
    private static Map<String, String> loadNewWordMap(String path, String charset) throws IOException {
        Map<String, String> newWordMap = new HashMap<String, String>();
        BufferedReader in = new BufferedReader(
                new InputStreamReader(new FileInputStream(path), charset));
        String line = in.readLine();
        while (line != null) {
            line = line.trim();
            newWordMap.put(DWConstants.TAB_REGEX.split(line, 0)[0], line);
            line = in.readLine();
        }
        in.close();
        in = null;
        return newWordMap;
    }

    /**
     * 加载新词发现文件生成Java Set对象，元素为新词发现成词的所有信息，包括词、频率、左右邻居熵值、凝固度等
     *
     * @param path    存放新词发现结果的文件路径
     * @param charset 数据编码
     * @return Java Set对象，元素为新词发现成词的所有信息，包括词、频率、左右邻居熵值、凝固度等
     * @throws IOException
     */
    @SuppressWarnings("unused")
    private static Set<String> loadNewWordSet(String path, String charset) throws IOException {
        Set<String> newWordSet = new LinkedHashSet<String>();
        BufferedReader in = new BufferedReader(
                new InputStreamReader(new FileInputStream(path), charset));
        String line = in.readLine();
        while (line != null) {
            newWordSet.add(line.trim());
            line = in.readLine();
        }
        in.close();
        in = null;
        return newWordSet;
    }

    public static void main(String[] args) {
        NewWordMiner newWordMiner = NewWordMiner.getInstance();
        if (args != null && args.length >= 1) {
            String command = args[0];
            if (!StringUtil.isEmpty(command)) {
                command = command.trim();
                if (!StringUtil.isEmpty(command)) {
                    if (command.equalsIgnoreCase("collectCorpus")) {
                        newWordMiner.collectCorpus();
                    } else if (command.equalsIgnoreCase("mergeCorpus")) {
                        newWordMiner.mergeCorpus();
                    } else if (command.equalsIgnoreCase("generateCorpusIndex")) {
                        newWordMiner.generateCorpusIndex();
                    } else if (command.equalsIgnoreCase("miningNewWord")) {
                        newWordMiner.miningNewWord();
                    } else if (command.equalsIgnoreCase("pickObviousNewWordCase")) {
                        newWordMiner.pickObviousNewWordCase();
                    } else {
                        newWordMiner.overall();
                    }
                } else {
                    newWordMiner.overall();
                }
            } else {
                newWordMiner.overall();
            }
        } else {
            newWordMiner.overall();
        }
        /* Console console = System.console();
		do {
			System.out.println("请输入新词:");
            String text = console.readLine();
            if ("q".equalsIgnoreCase(text)) {
                break;
            }
            System.out.println(newWordMiner.getNewWordStats(text));
		} while (true); */
		/* try {
			BufferedWriter out = new BufferedWriter(
					new OutputStreamWriter(new FileOutputStream("F:/data/nlp/old-newWord.txt"), "UTF-8"));
			BufferedReader in = new BufferedReader(
					new InputStreamReader(new FileInputStream("F:/data/nlp-bak/custom.dic"), "UTF-8"));
			String line = in.readLine();
			while (line != null) {
				String result = newWordMiner.getNewWordStats(line);
				if (result != null) {
					out.write(result);
					out.newLine();
				}
				line = in.readLine();
			}
			in.close();
			in = null;
			out.flush();
			out.close();
			out = null;
			BufferedWriter out = new BufferedWriter(
					new OutputStreamWriter(new FileOutputStream("F:/data/nlp/area-newWord.txt"), "UTF-8"));
			BufferedReader in = new BufferedReader(
					new InputStreamReader(new FileInputStream("C:/poi/zhaoqieziindex/area/area.txt"), "UTF-8"));
			String line = in.readLine();
			while (line != null) {
				if (!line.startsWith("#")) {
					String[] infos = DWConstants.EQUAL_REGEX.split(line, 0);
					String name = infos[0];
					NewWordMiner.mining(name, WordToNumber.operate(name), newWordMiner, out);
					if (line.endsWith(";county")) {
						NewWordMiner.mining(AreaConstants.COUNTY_REGEX.matcher(name), newWordMiner, out);
					} else if (line.endsWith(";city")) {
						NewWordMiner.mining(AreaConstants.CITY_REGEX.matcher(name), newWordMiner, out);
					} else if (line.endsWith(";province")) {
						NewWordMiner.mining(AreaConstants.PROVINCE_REGEX.matcher(name), newWordMiner, out);
					}
				}
				line = in.readLine();
			}
			in.close();
			in = null;
			out.flush();
			out.close();
			out = null;
			BufferedWriter out = new BufferedWriter(
					new OutputStreamWriter(new FileOutputStream("F:/data/nlp/area-alias-newWord.txt"), "UTF-8"));
			BufferedReader in = new BufferedReader(
					new InputStreamReader(new FileInputStream("C:/poi/zhaoqieziindex/area/area-alias.txt"), "UTF-8"));
			String line = in.readLine();
			while (line != null) {
				if (!line.startsWith("#")) {
					String[] infos = DWConstants.EQUAL_REGEX.split(line, 0);
					String name = infos[0];
					NewWordMiner.mining(name, WordToNumber.operate(name), newWordMiner, out);
				}
				line = in.readLine();
			}
			in.close();
			in = null;
			out.flush();
			out.close();
			out = null;
			Set<String> newNewWordSet = NewWordMiner.loadNewWordSet("F:/data/nlp/new.txt", "UTF-8");
			Set<String> deleteNewWordSet = NewWordMiner.loadNewWordSet("F:/data/nlp/delete.txt", "UTF-8");
			Map<String, String> newWordMap = NewWordMiner.loadNewWordMap("F:/data/nlp/newWord.txt.orig", "UTF-8");
			BufferedWriter out = new BufferedWriter(
					new OutputStreamWriter(new FileOutputStream("F:/data/nlp/newWord.txt"), "UTF-8"));
			BufferedReader in = new BufferedReader(
					new InputStreamReader(new FileInputStream("F:/data/nlp-20221216/newWord.txt"), "UTF-8"));
			String line = in.readLine();
			while (line != null) {
				line = line.trim();
				if (!StringUtil.isEmpty(line)) {
					String newWord = DWConstants.TAB_REGEX.split(line, 0)[0];
					if (!deleteNewWordSet.contains(newWord) || newNewWordSet.remove(newWord)) {
						String newWordInfo = newWordMap.get(newWord);
						if (!StringUtil.isEmpty(newWordInfo)) {
							out.write(newWordInfo);
							out.newLine();
						} else {
							String result = newWordMiner.getNewWordStats(newWord);
							if (!StringUtil.isEmpty(result)) {
								out.write(result);
								out.newLine();
							} else {
								NewWordMiner.LOGGER.error(line);
							}
						}
					}
				}
				line = in.readLine();
			}
			in.close();
			in = null;
			Iterator<String> newNewWordIterator = newNewWordSet.iterator();
			while (newNewWordIterator.hasNext()) {
				String newWord = newNewWordIterator.next();
				String result = newWordMiner.getNewWordStats(newWord);
				if (!StringUtil.isEmpty(result)) {
					out.write(result);
					out.newLine();
				} else {
					NewWordMiner.LOGGER.error(line);
				}
			}
			out.flush();
			out.close();
			out = null;
		} catch (UnsupportedEncodingException e) {
			NewWordMiner.LOGGER.debug(e.getMessage(), e);
		} catch (FileNotFoundException e) {
			NewWordMiner.LOGGER.debug(e.getMessage(), e);
		} catch (IOException e) {
			NewWordMiner.LOGGER.debug(e.getMessage(), e);
		} */
        newWordMiner.destroy();
    }

    /**
     * 挖掘挖掘满足匹配器输入文本的各种统计信息，包括频率、左右邻居熵值、凝固度等
     *
     * @param matcher      输入文本匹配器
     * @param newWordMiner 新词挖掘器
     * @param out          输出挖掘结果的输出流
     * @throws IOException
     */
    @SuppressWarnings("unused")
    private static void mining(Matcher matcher, NewWordMiner newWordMiner, BufferedWriter out) throws IOException {
        if (matcher.matches()) {
            String text = matcher.group(1);
            if (text.length() >= 2) {
                NewWordMiner.mining(text, WordToNumber.operate(text), newWordMiner, out);
            }
        }
    }

    /**
     * 挖掘输入文本的各种统计信息，包括频率、左右邻居熵值、凝固度等
     *
     * @param text         待挖掘的输入文本
     * @param numberText   待挖掘输入文本的数字化文本，数字化文本是将输入文本中的数字转换成统一的数字编码后的文本
     * @param newWordMiner 新词挖掘器
     * @param out          输出挖掘结果的输出流
     * @throws IOException
     */
    private static void mining(String text, String numberText, NewWordMiner newWordMiner, BufferedWriter out)
            throws IOException {
        if (!numberText.equals(text)) {
            NewWordMiner.mining(numberText, newWordMiner, out);
        }
        NewWordMiner.mining(text, newWordMiner, out);
    }

    /**
     * 挖掘输入文本的各种统计信息，包括频率、左右邻居熵值、凝固度等
     *
     * @param text         待挖掘的输入文本
     * @param newWordMiner 新词挖掘器
     * @param out          输出挖掘结果的输出流
     * @throws IOException
     */
    private static void mining(String text, NewWordMiner newWordMiner, BufferedWriter out) throws IOException {
        String result = newWordMiner.getNewWordStats(text);
        if (result != null) {
            out.write(result);
            out.newLine();
        }
    }
}
