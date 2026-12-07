package com.pmdeveloper.qtable;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * AdMob Rewarded Video + UMP Consent manager for QTable (Zero-ANR init + static helper for sheets).
 */
public final class AdMobRewardedManager {
    public static final String REWARDED_AD_UNIT_ID = "ca-app-pub-9345246520898076/5811542836";
    private static volatile AdMobRewardedManager instance;

    private final Context appCtx;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean sdkInitStarted = new AtomicBoolean(false);
    private volatile boolean loadingAd = false;
    private volatile RewardedAd rewardedAd;

    private AdMobRewardedManager(Context appCtx) {
        this.appCtx = appCtx.getApplicationContext();
    }

    public static void init(Activity activity) {
        if (activity == null) return;
        AdMobRewardedManager mgr = instance;
        if (mgr == null) {
            synchronized (AdMobRewardedManager.class) {
                if (instance == null) {
                    instance = new AdMobRewardedManager(activity);
                }
                mgr = instance;
            }
        }
        mgr.initConsentAndSdk(activity);
    }

    public static void show(Activity activity, Runnable onRewardEarned) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        init(activity);
        AdMobRewardedManager mgr = instance;
        if (mgr != null) mgr.showRewardedAd(activity, onRewardEarned);
    }

    private void initConsentAndSdk(Activity activity) {
        try {
            ConsentInformation ci = UserMessagingPlatform.getConsentInformation(activity);
            if (ci.canRequestAds()) {
                initializeMobileAdsAsync();
            }
            ConsentRequestParameters params = new ConsentRequestParameters.Builder().build();
            ci.requestConsentInfoUpdate(activity, params,
                    () -> {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity, formErr -> {
                            if (ci.canRequestAds()) initializeMobileAdsAsync();
                        });
                    },
                    reqErr -> {
                        if (ci.canRequestAds()) initializeMobileAdsAsync();
                    });
        } catch (Throwable ignored) {}
    }

    private void initializeMobileAdsAsync() {
        if (!sdkInitStarted.compareAndSet(false, true)) {
            main.post(this::preloadIfNeeded);
            return;
        }
        new Thread(() -> {
            try {
                MobileAds.initialize(appCtx, status -> main.post(this::preloadIfNeeded));
            } catch (Throwable ignored) {}
        }, "qtable-ads-init").start();
    }

    public void preloadIfNeeded() {
        if (rewardedAd != null || loadingAd) return;
        loadingAd = true;
        try {
            RewardedAd.load(appCtx, REWARDED_AD_UNIT_ID, new AdRequest.Builder().build(),
                    new RewardedAdLoadCallback() {
                        @Override
                        public void onAdLoaded(RewardedAd ad) {
                            loadingAd = false;
                            rewardedAd = ad;
                        }

                        @Override
                        public void onAdFailedToLoad(LoadAdError err) {
                            loadingAd = false;
                            rewardedAd = null;
                        }
                    });
        } catch (Throwable t) {
            loadingAd = false;
        }
    }

    private void showRewardedAd(Activity activity, Runnable onRewardEarned) {
        RewardedAd ad = rewardedAd;
        if (ad == null) {
            initializeMobileAdsAsync();
            Toast.makeText(activity, AppLang.t("กำลังโหลดโฆษณา กรุณาลองอีกครั้งสักครู่"), Toast.LENGTH_SHORT).show();
            return;
        }
        rewardedAd = null;
        final boolean[] earned = { false };
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                preloadIfNeeded();
                if (earned[0] && !activity.isFinishing() && !activity.isDestroyed()) {
                    main.post(() -> {
                        DailyQuotaManager.grantBonus(activity, 2);
                        Toast.makeText(activity, AppLang.t("รับสิทธิ์เพิ่มฟรี +2 ครั้งแล้ว!"), Toast.LENGTH_LONG).show();
                        if (onRewardEarned != null) onRewardEarned.run();
                    });
                }
            }

            @Override
            public void onAdFailedToShowFullScreenContent(AdError adError) {
                preloadIfNeeded();
                main.post(() -> Toast.makeText(activity, AppLang.t("กำลังโหลดโฆษณา กรุณาลองอีกครั้งสักครู่"), Toast.LENGTH_SHORT).show());
            }
        });
        ad.show(activity, rewardItem -> earned[0] = true);
    }
}
