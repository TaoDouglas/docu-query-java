package com.example.docuqa.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String storageDir;
    private String indexDir;
    private Qa qa = new Qa();
    private Llm llm = new Llm();

    public String getStorageDir() { return storageDir; }
    public void setStorageDir(String v) { this.storageDir = v; }

    public String getIndexDir() { return indexDir; }
    public void setIndexDir(String v) { this.indexDir = v; }

    public Qa getQa() { return qa; }
    public Llm getLlm() { return llm; }

    public static class Qa {
        private int minQueryLen = 2;
        private int defaultTopK = 5;
        public int getMinQueryLen() { return minQueryLen; }
        public void setMinQueryLen(int v) { this.minQueryLen = v; }
        public int getDefaultTopK() { return defaultTopK; }
        public void setDefaultTopK(int v) { this.defaultTopK = v; }
    }

    public static class Llm {
        private boolean enabled = true;
        private String provider;
        private String model;
        private String apiKey;
        private String baseUrl;
        private int timeoutMs = 20000;

        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean v) { this.enabled = v; }
        public String getProvider() { return provider; }
        public void setProvider(String v) { this.provider = v; }
        public String getModel() { return model; }
        public void setModel(String v) { this.model = v; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String v) { this.apiKey = v; }
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String v) { this.baseUrl = v; }
        public int getTimeoutMs() { return timeoutMs; }
        public void setTimeoutMs(int v) { this.timeoutMs = v; }
    }
}