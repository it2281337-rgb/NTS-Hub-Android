package com.n1t0s.ntshub;

import java.net.URI;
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

    static String initial(int tab) { return "https://" + HOST[tab] + "/"; }
    private Routes() {}
}
