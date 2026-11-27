package com.nexloko.lkl.module.hotel.service.alert;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;

@Component
@ConfigurationProperties(prefix = "lkl.flyroom")
public class FlyRoomProperties {

    private boolean mockScanEnabled;
    private boolean wxBindQrcodeEnabled;
    private WxCallback wxCallback = new WxCallback();

    public boolean isMockScanEnabled() {
        return mockScanEnabled;
    }

    public void setMockScanEnabled(boolean mockScanEnabled) {
        this.mockScanEnabled = mockScanEnabled;
    }

    public boolean isWxBindQrcodeEnabled() {
        return wxBindQrcodeEnabled;
    }

    public void setWxBindQrcodeEnabled(boolean wxBindQrcodeEnabled) {
        this.wxBindQrcodeEnabled = wxBindQrcodeEnabled;
    }

    public WxCallback getWxCallback() {
        return wxCallback;
    }

    public void setWxCallback(WxCallback wxCallback) {
        this.wxCallback = wxCallback;
    }

    public enum Environment {
        PROD,
        TEST,
        DEV
    }

    public static class WxCallback {

        private Environment environment = Environment.PROD;
        private Map<Environment, String> urls = new EnumMap<>(Environment.class);
        private Map<Environment, Environment> fallbackReceivers = new EnumMap<>(Environment.class);
        private String signingKey = "";

        public Environment getEnvironment() {
            return environment;
        }

        public void setEnvironment(Environment environment) {
            this.environment = environment;
        }

        public Map<Environment, String> getUrls() {
            return urls;
        }

        public void setUrls(Map<Environment, String> urls) {
            this.urls = urls;
        }

        public Map<Environment, Environment> getFallbackReceivers() {
            return fallbackReceivers;
        }

        public void setFallbackReceivers(Map<Environment, Environment> fallbackReceivers) {
            this.fallbackReceivers = fallbackReceivers;
        }

        public String getSigningKey() {
            return signingKey;
        }

        public void setSigningKey(String signingKey) {
            this.signingKey = signingKey;
        }
    }
}
