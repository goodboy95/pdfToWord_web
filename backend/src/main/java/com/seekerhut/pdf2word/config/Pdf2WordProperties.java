package com.seekerhut.pdf2word.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "pdf2word")
public class Pdf2WordProperties {
    private Storage storage = new Storage();
    private Auth auth = new Auth();
    private Gemini gemini = new Gemini();
    private Processing processing = new Processing();

    public Storage getStorage() {
        return storage;
    }

    public void setStorage(Storage storage) {
        this.storage = storage;
    }

    public Auth getAuth() {
        return auth;
    }

    public void setAuth(Auth auth) {
        this.auth = auth;
    }

    public Gemini getGemini() {
        return gemini;
    }

    public void setGemini(Gemini gemini) {
        this.gemini = gemini;
    }

    public Processing getProcessing() {
        return processing;
    }

    public void setProcessing(Processing processing) {
        this.processing = processing;
    }

    public static class Storage {
        private String root;
        private String uploads;
        private String outputs;
        private String previews;
        private String jobs;
        private String logs;
        private String xml;

        public String getRoot() {
            return root;
        }

        public void setRoot(String root) {
            this.root = root;
        }

        public String getUploads() {
            return uploads;
        }

        public void setUploads(String uploads) {
            this.uploads = uploads;
        }

        public String getOutputs() {
            return outputs;
        }

        public void setOutputs(String outputs) {
            this.outputs = outputs;
        }

        public String getPreviews() {
            return previews;
        }

        public void setPreviews(String previews) {
            this.previews = previews;
        }

        public String getJobs() {
            return jobs;
        }

        public void setJobs(String jobs) {
            this.jobs = jobs;
        }

        public String getLogs() {
            return logs;
        }

        public void setLogs(String logs) {
            this.logs = logs;
        }

        public String getXml() {
            return xml;
        }

        public void setXml(String xml) {
            this.xml = xml;
        }
    }

    public static class Auth {
        private String password;

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }

    public static class Gemini {
        private String configFile;
        private String baseUrl;
        private String apiKey;
        private String model;
        private String imageModel;
        private int timeoutSeconds = 120;
        private int maxRetryCount = 1;
        private int backoffBaseMs = 500;

        public String getConfigFile() {
            return configFile;
        }

        public void setConfigFile(String configFile) {
            this.configFile = configFile;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public String getImageModel() {
            return imageModel;
        }

        public void setImageModel(String imageModel) {
            this.imageModel = imageModel;
        }

        public int getTimeoutSeconds() {
            return timeoutSeconds;
        }

        public void setTimeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
        }

        public int getMaxRetryCount() {
            return maxRetryCount;
        }

        public void setMaxRetryCount(int maxRetryCount) {
            this.maxRetryCount = maxRetryCount;
        }

        public int getBackoffBaseMs() {
            return backoffBaseMs;
        }

        public void setBackoffBaseMs(int backoffBaseMs) {
            this.backoffBaseMs = backoffBaseMs;
        }
    }

    public static class Processing {
        private int dpi = 220;
        private int maxPreviewPages = 8;
        private boolean singleThread = true;
        private Xml xml = new Xml();

        public int getDpi() {
            return dpi;
        }

        public void setDpi(int dpi) {
            this.dpi = dpi;
        }

        public int getMaxPreviewPages() {
            return maxPreviewPages;
        }

        public void setMaxPreviewPages(int maxPreviewPages) {
            this.maxPreviewPages = maxPreviewPages;
        }

        public boolean isSingleThread() {
            return singleThread;
        }

        public void setSingleThread(boolean singleThread) {
            this.singleThread = singleThread;
        }

        public Xml getXml() {
            return xml;
        }

        public void setXml(Xml xml) {
            this.xml = xml;
        }

        public static class Xml {
            private boolean enabled = true;
            private boolean pageBreak = true;
            private String pageSizeMode = "FollowPdf";
            private String templatePath;
            private boolean storeFragments = true;
            private String prompt;
            private String tableStrategy = "gemini";

            public boolean isEnabled() {
                return enabled;
            }

            public void setEnabled(boolean enabled) {
                this.enabled = enabled;
            }

            public boolean isPageBreak() {
                return pageBreak;
            }

            public void setPageBreak(boolean pageBreak) {
                this.pageBreak = pageBreak;
            }

            public String getPageSizeMode() {
                return pageSizeMode;
            }

            public void setPageSizeMode(String pageSizeMode) {
                this.pageSizeMode = pageSizeMode;
            }

            public String getTemplatePath() {
                return templatePath;
            }

            public void setTemplatePath(String templatePath) {
                this.templatePath = templatePath;
            }

            public boolean isStoreFragments() {
                return storeFragments;
            }

            public void setStoreFragments(boolean storeFragments) {
                this.storeFragments = storeFragments;
            }

            public String getPrompt() {
                return prompt;
            }

            public void setPrompt(String prompt) {
                this.prompt = prompt;
            }

            public String getTableStrategy() {
                return tableStrategy;
            }

            public void setTableStrategy(String tableStrategy) {
                this.tableStrategy = tableStrategy;
            }
        }
    }
}
