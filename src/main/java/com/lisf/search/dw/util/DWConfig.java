package com.lisf.search.dw.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStreamReader;
import java.util.Properties;

/**
 * 全局配置
 *
 * @author lisf
 */
public class DWConfig {

    /**
     * 全局配置的日志对象
     */
    private static final Logger LOGGER = LoggerFactory.getLogger(DWConfig.class);

    /**
     * 全局配置的实例
     */
    private static DWConfig instance = null;

    /**
     * 全局配置获取实例的锁
     */
    private static byte[] lock = new byte[0];

    /**
     * 配置资源信息
     */
    private Properties config = null;

    private DWConfig() throws Exception {
        ClassLoader classLoader = DWConfig.class.getClassLoader();
        this.config = new Properties();
        this.config.load(new InputStreamReader(classLoader.getResourceAsStream(DWConstants.CONFIG_PATH),
                DWConstants.DEFAULT_DATA_CHARSET));
        classLoader = null;
    }

    /**
     * 获取全局配置实例
     *
     * @return 全局配置实例
     */
    public static DWConfig getInstance() {
        if (DWConfig.instance == null) {
            synchronized (DWConfig.lock) {
                if (DWConfig.instance == null) {
                    try {
                        DWConfig.instance = new DWConfig();
                    } catch (Exception e) {
                        // TODO Auto-generated catch block
                        DWConfig.instance = null;
                        DWConfig.LOGGER.error("DWConfig instantiation failure...", e);
                    }
                }
            }
        }
        return DWConfig.instance;
    }

    /**
     * 获取配置资源信息
     *
     * @return 配置资源信息
     */
    public Properties getConfig() {
        return config;
    }

    /**
     * 根据配置键获取配置值
     *
     * @param key          配置键
     * @param defaultValue 配置键的默认配置值
     * @return 配置值
     */
    public String getConfig(String key, String defaultValue) {
        return this.config.getProperty(key, defaultValue).trim();
    }

}
