package app.syncplay.lan;

import java.net.URI;
import java.net.URISyntaxException;

final class SessionLink {
    private SessionLink() {}

    static URI parse(String input) {
        if (input == null || input.length() > 200) return null;
        try {
            URI url = new URI(input.trim());
            if (!"http".equals(url.getScheme()) || url.getHost() == null ||
                    url.getRawUserInfo() != null || url.getRawQuery() != null ||
                    url.getRawFragment() != null || url.getPort() < 1 || url.getPort() > 65535 ||
                    !url.getRawPath().matches("/[0-9a-f]{32}/?")) return null;

            // SyncPlay advertises a local IPv4 host and a generated session path.
            String[] octets = url.getHost().split("\\.", -1);
            if (octets.length != 4) return null;
            for (String octet : octets) {
                if (!octet.matches("0|[1-9][0-9]{0,2}") || Integer.parseInt(octet) > 255) return null;
            }
            int first = Integer.parseInt(octets[0]);
            if (first == 0 || first >= 224) return null;
            return url.getRawPath().endsWith("/") ? url : new URI(url + "/");
        } catch (URISyntaxException e) {
            return null;
        }
    }

    static boolean sameOrigin(URI session, String destination) {
        if (session == null) return false;
        try {
            URI candidate = new URI(destination);
            return "http".equals(candidate.getScheme()) && candidate.getRawUserInfo() == null &&
                    session.getHost().equals(candidate.getHost()) &&
                    session.getPort() == candidate.getPort() &&
                    candidate.getRawPath().startsWith(session.getRawPath());
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
