package com.n1t0s.ntshub;

import java.net.URI;
import java.net.URLDecoder;
import java.util.HashMap;
import java.util.Map;
import java.net.URISyntaxException;

final class Routes {
    static final String[] HOST = {
        "nts-hub.largemesa256.chatgpt.site",
        "n1t0s-deadlock-stats.largemesa256.chatgpt.site",
        "leonida-loot-map.largemesa256.chatgpt.site"
    };
    static final int INVALID = -2, EXTERNAL = -1, HOME = 0, DEADLOCK = 1, GTA = 2;

    static int classify(String value) {
        try {
            final URI uri = new URI(value);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null ||
                uri.getRawUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) return INVALID;
            for (int i = 0; i < HOST.length; i++) {
                if (HOST[i].equalsIgnoreCase(uri.getHost())) return i;
            }
            return EXTERNAL;
        } catch (URISyntaxException | NullPointerException ignored) {
            return INVALID;
        }
    }

    // Only the existing NTS Hub / GTA VI account authorization flow may cross
    // origins inside one WebView. Keep the cookie-backed PKCE redirect chain
    // intact without permitting arbitrary automatic cross-site navigation.
    private static Map<String,String> params(URI uri) throws Exception {
        Map<String,String> result = new HashMap<>();
        String raw = uri.getRawQuery();
        if (raw == null || raw.length() > 2000) throw new IllegalArgumentException();
        for (String part : raw.split("&", -1)) {
            int eq = part.indexOf('=');
            if (eq <= 0) throw new IllegalArgumentException();
            String key = URLDecoder.decode(part.substring(0, eq), "UTF-8");
            String val = URLDecoder.decode(part.substring(eq + 1), "UTF-8");
            if (result.put(key, val) != null) throw new IllegalArgumentException();
        }
        return result;
    }

    private static boolean validConnect(URI uri) throws Exception {
        if (!"/account/connect".equals(uri.getPath()) || uri.getRawFragment() != null) return false;
        Map<String,String> p = params(uri);
        return p.size() == 5 && "gta-vi".equals(p.get("client_id"))
            && (initial(GTA) + "auth/nts/callback").equals(p.get("redirect_uri"))
            && "S256".equals(p.get("code_challenge_method"))
            && p.getOrDefault("state", "").matches("[A-Za-z0-9._~-]{22,128}")
            && p.getOrDefault("code_challenge", "").matches("[A-Za-z0-9_-]{43}");
    }

    static boolean isGtaHubAuth(String value) {
        if (classify(value) != HOME) return false;
        try {
            URI uri = new URI(value);
            if (uri.getRawFragment() != null) return false;
            if (validConnect(uri)) return true;
            if (!"/account/".equals(uri.getPath())) return false;
            Map<String,String> p = params(uri);
            if (p.size() != 1 || !p.containsKey("continue")) return false;
            String target = p.get("continue");
            if (!target.startsWith("/account/connect?")) return false;
            URI nested = new URI(target);
            return !nested.isAbsolute() && nested.getRawAuthority() == null && validConnect(nested);
        } catch (Exception ignored) { return false; }
    }

    static boolean isGtaTransit(String value) {
        if (isGtaHubAuth(value)) return true;
        if (classify(value) != GTA) return false;
        try {
            String path = new URI(value).getPath();
            return "/auth/nts/start".equals(path) || "/auth/nts/callback".equals(path);
        } catch (URISyntaxException ignored) { return false; }
    }

    static boolean mayStayInTab(int tab, String value) {
        return classify(value) == tab || (tab == GTA && isGtaHubAuth(value));
    }

    static String initial(int tab) { return "https://" + HOST[tab] + "/"; }
    private Routes() {}
}
