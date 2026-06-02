package com.lisf.search.dw.util;

import java.util.regex.Pattern;

/**
 * 常量信息
 *
 * @author lisf
 */
public interface DWConstants {

    /**
     * 配置文件路径
     */
    String CONFIG_PATH = "dw-config.properties";

    /**
     * 默认数据编码
     */
    String DEFAULT_DATA_CHARSET = "UTF-8";

    /**
     * 默认索引路径
     */
    String DEFAULT_CONFIG_INDEX_PATH = "/zhaoqieziindex/warehouse";

    /**
     * 默认索引中多值字段名称列表，多个字段名称之间用逗号分隔
     */
    String DEFAULT_CONFIG_MULTI_VALUE_INCLUDES = "address_parts.street.default_,address_parts.street.en_,category.name.default_,category.name.en_,brand.name.default_,brand.name.en_,brand.alias.default_,brand.alias.en_,alias,alias_en";

    /**
     * 默认需要从索引中获取值的字段名称列表，多个字段名称之间用逗号分隔
     */
    String DEFAULT_CONFIG_FETCH_INCLUDES = "id,parent.country.default_,parent.country.en_,parent.country_id,parent.province.default_,parent.province.en_,parent.province_id,parent.city.default_,parent.city.en_,parent.city_id,parent.county.default_,parent.county.en_,parent.county_id,source,priority,layer,center_point.lon,center_point.lat,popularity,name.default_,name.en_,source_id,category.name.default_,category.name.en_,category.featcode,brand.name.default_,brand.name.en_,brand.alias.default_,brand.alias.en_,alias";

    /**
     * 默认不需要从索引中获取值的字段名称列表，多个字段名称之间用逗号分隔
     */
    String DEFAULT_CONFIG_FETCH_EXCLUDES = "bounding_box,shape,address_parts,alias,alias_search,route_point,detail_search,en_flag,primary_score";

    /**
     * 默认线程池核心大小
     */
    String DEFAULT_CONFIG_THREAD_POOL_CORE_SIZE = "32";

    /**
     * 默认线程池最大大小
     */
    String DEFAULT_CONFIG_THREAD_POOL_MAX_SIZE = "64";

    /**
     * 默认线程池最大存活时间（秒）
     */
    String DEFAULT_CONFIG_THREAD_POOL_MAX_ALIVE_SECONDS = "60";

    /**
     * 默认线程池队列大小
     */
    String DEFAULT_CONFIG_THREAD_POOL_QUEUE_SIZE = "64";

    /**
     * 默认原始待分析数据的ID数据路径
     */
    String DEFAULT_CONFIG_SRC_ID_ORIG_PATH = "/zhaoqieziindex/sort/feature/orig";

    /**
     * 默认结果队列大小
     */
    String DEFAULT_CONFIG_RESULT_QUEUE_SIZE = "64";

    /**
     * 默认新词发现工作空间路径
     */
    String DEFAULT_CONFIG_DW_WORKSPACE_PATH = "/zhaoqieziindex/dw";

    /**
     * 默认语料结尾位置下一个邻居字符采取随机策略的次数
     */
    String DEFAULT_CONFIG_DW_END_NEIGHBOR_NUM = "1";

    /**
     * 默认新词发现成词的最大长度
     */
    String DEFAULT_CONFIG_DW_LENGTH_MAX = "7";

    /**
     * 默认新词发现成词的最小频率
     */
    String DEFAULT_CONFIG_DW_FREQUENCY_MIN = "32";

    /**
     * 默认新词发现成词的最小熵值
     */
    String DEFAULT_CONFIG_DW_ENTROPY_MIN = "3.20";

    /**
     * 默认新词发现成词的最小凝固度
     */
    String DEFAULT_CONFIG_DW_CLOTTING_MIN = "128.00";

    /**
     * 等号正则表达式
     */
    Pattern EQUAL_REGEX = Pattern.compile("\\s*=+\\s*", Pattern.MULTILINE);

    /**
     * 逗号正则表达式
     */
    Pattern COMMA_REGEX = Pattern.compile("\\s*,+\\s*", Pattern.MULTILINE);

    /**
     * 点正则表达式
     */
    Pattern DOT_REGEX = Pattern.compile("\\s*\\.+\\s*", Pattern.MULTILINE);

    /**
     * 空格正则表达式
     */
    Pattern SPACE_REGEX = Pattern.compile("\\s+", Pattern.MULTILINE);

    /**
     * 制表符正则表达式
     */
    Pattern TAB_REGEX = Pattern.compile("\\s*\\t+\\s*", Pattern.MULTILINE);

    /**
     * 语料文件名正则表达式
     */
    Pattern CORPUS_FILE_NAME_REGEX = Pattern.compile("^\\s*.*?_+\\s*\\d+\\s*\\.+\\s*txt\\s*$", Pattern.MULTILINE);

    /**
     * 语料文件名称中统计信息正则表达式
     */
    Pattern CORPUS_FILE_STAT_REGEX = Pattern.compile("_+\\s*(\\d+)\\s*(?:_+\\s*(\\d+)\\s*)?\\.+\\s*txt\\s*$", Pattern.MULTILINE);

    /**
     * 语料类型正则表达式
     */
    Pattern CORPUS_FILE_TYPE_REGEX = Pattern.compile("^\\s*([^_]+)\\s*_+", Pattern.MULTILINE);

    /**
     * 语料文件名称中元数据正则表达式
     */
    Pattern CORPUS_FILE_META_REGEX = Pattern.compile("^\\s*([^_]+)\\s*_+(\\d+)\\s*_+\\s*(\\d+)\\s*\\.+\\s*txt\\s*$", Pattern.MULTILINE);

    /**
     * 标点符号正则表达式
     */
    Pattern PUNCTUATION_REGEX = Pattern.compile("^(?:\\p{P}|[\\s\\+\\$\\^<>=×￥~～`\\|])+$", Pattern.MULTILINE);

    /**
     * 以标点符号开头正则表达式
     */
    Pattern PUNCTUATION_START_REGEX = Pattern.compile("^(?:\\p{P}|[\\s\\+\\$\\^<>=×￥~～`\\|])+", Pattern.MULTILINE);

    /**
     * 以标点符号结尾正则表达式
     */
    Pattern PUNCTUATION_END_REGEX = Pattern.compile("(?:\\p{P}|[\\s\\+\\$\\^<>=×￥~～`\\|])+$", Pattern.MULTILINE);

    /**
     * 英语单词正则表达式
     */
    Pattern ENGLISH_WORD_REGEX = Pattern.compile("^\\w+$", Pattern.MULTILINE);

    /**
     * 新词干扰正则表达式
     */
    Pattern NEW_WORD_NOISE_REGEX = Pattern.compile("[\\(\\s\\-/—－～（]", Pattern.MULTILINE);

    /**
     * 连续两个及以上空格正则表达式
     */
    Pattern MULTI_SPACE_REGEX = Pattern.compile("\\s{2,}", Pattern.MULTILINE);

}
