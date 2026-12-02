package com.audition.platform.application.iap;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.iap")
public class IapGuardProperties {

    private boolean testEnabled = true;
    private boolean liveEnabled = false;
    private boolean testVerifierEnabled = false;
    private String testSigningSecret = "";
    private String androidPackageName = "com.globalaudition.app";
    private String appleBundleId = "com.globalaudition.app";

    public boolean isTestEnabled() {
        return testEnabled;
    }

    public void setTestEnabled(boolean testEnabled) {
        this.testEnabled = testEnabled;
    }

    public boolean isLiveEnabled() {
        return liveEnabled;
    }

    public void setLiveEnabled(boolean liveEnabled) {
        this.liveEnabled = liveEnabled;
    }

    public boolean isTestVerifierEnabled() {
        return testVerifierEnabled;
    }

    public void setTestVerifierEnabled(boolean testVerifierEnabled) {
        this.testVerifierEnabled = testVerifierEnabled;
    }

    public String getTestSigningSecret() {
        return testSigningSecret;
    }

    public void setTestSigningSecret(String testSigningSecret) {
        this.testSigningSecret = testSigningSecret;
    }

    public String getAndroidPackageName() {
        return androidPackageName;
    }

    public void setAndroidPackageName(String androidPackageName) {
        this.androidPackageName = androidPackageName;
    }

    public String getAppleBundleId() {
        return appleBundleId;
    }

    public void setAppleBundleId(String appleBundleId) {
        this.appleBundleId = appleBundleId;
    }
}