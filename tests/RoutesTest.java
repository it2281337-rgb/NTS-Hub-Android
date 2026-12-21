package com.n1t0s.ntshub;

public final class RoutesTest {
    private static void route(String url, int expected) {
        int actual = Routes.classify(url);
        if (actual != expected) throw new AssertionError(url + ": expected " + expected + ", got " + actual);
    }
    public static void main(String[] args) {
        for (int idx = 0; idx < Routes.HOST.length; idx++) route(Routes.initial(idx), idx);
        route(Routes.initial(Routes.HOME) + "updates/", Routes.HOME);
        route(Routes.initial(Routes.HOME) + "ideas/", Routes.HOME);
        route(Routes.initial(Routes.GTA) + "chronicle.html", Routes.GTA);
        route("https://donatex.gg/donate/n1t0s", Routes.EXTERNAL);
        route("https://github.com/it2281337-rgb/NerveForge", Routes.EXTERNAL);
        route("https://t.me/+lGuh74PsZyk5MTIy", Routes.EXTERNAL);
        route("https://nts-hub.largemesa256.chatgpt.site.evil.test/", Routes.EXTERNAL);
        route("https://nts-hub.largemesa256.chatgpt.site@evil.test/", Routes.INVALID);
        route("https://nts-hub.largemesa256.chatgpt.site:444/", Routes.INVALID);
        route("http://nts-hub.largemesa256.chatgpt.site/", Routes.INVALID);
        route("javascript:alert(1)", Routes.INVALID);
        route("file:///data/local/tmp/x", Routes.INVALID);
        route("intent://x", Routes.INVALID);
        route(null, Routes.INVALID);
        System.out.println("Route tests passed.");
    }
}
