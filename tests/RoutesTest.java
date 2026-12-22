package com.n1t0s.ntshub;

public final class RoutesTest {
    private static void route(String url, int expected) {
        int actual = Routes.classify(url);
        if (actual != expected) throw new AssertionError(url + ": expected " + expected + ", got " + actual);
    }
    private static void stays(int tab, String url, boolean expected) {
        if (Routes.mayStayInTab(tab, url) != expected)
            throw new AssertionError("Unexpected routing: " + url);
    }
    private static String encode(String value) {
        try { return java.net.URLEncoder.encode(value, "UTF-8"); }
        catch (Exception e) { throw new AssertionError(e); }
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
        for (String section : new String[]{"shelf/", "shelf-3d/", "account/", "profiles/", "changelog/"})
            route(Routes.initial(Routes.HOME) + section, Routes.HOME);
        String state = "abcdefghijklmnopqrstuvwxyz0123456789ABCDEFG";
        String connect = "/account/connect?client_id=gta-vi&redirect_uri="
            + encode(Routes.initial(Routes.GTA) + "auth/nts/callback")
            + "&state=" + state + "&code_challenge=" + state + "&code_challenge_method=S256";
        String hub = Routes.initial(Routes.HOME).replaceFirst("/$", "");
        String callback = Routes.initial(Routes.GTA) + "auth/nts/callback?code=example&state=" + state;
        stays(Routes.GTA, hub + connect, true);
        stays(Routes.GTA, hub + "/account/?continue=" + encode(connect), true);
        stays(Routes.GTA, callback, true);
        stays(Routes.GTA, hub + "/account/", false);
        stays(Routes.GTA, hub + "/shelf/", false);
        stays(Routes.GTA, hub + connect + "&state=" + state, false);
        stays(Routes.GTA, hub + connect + "#bad", false);
        stays(Routes.GTA, hub + connect.replace("gta-vi", "other"), false);
        stays(Routes.GTA, hub + connect.replace("S256", "plain"), false);
        stays(Routes.GTA, hub + "/account/?continue=" + encode("//evil.test" + connect), false);
        stays(Routes.GTA, hub + "/account/?continue=" + encode(connect + "&extra=1"), false);
        stays(Routes.GTA, "https://evil.test" + connect, false);
        stays(Routes.DEADLOCK, hub + connect, false);
        if (!Routes.isGtaTransit(callback) || !Routes.isGtaTransit(hub + connect)
            || !Routes.isGtaTransit(Routes.initial(Routes.GTA) + "auth/nts/start")
            || Routes.isGtaTransit(Routes.initial(Routes.HOME) + "account/"))
            throw new AssertionError("Account redirect must not be persisted or shared");
        System.out.println("Route tests passed.");
    }
}
