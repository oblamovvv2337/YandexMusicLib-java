package ru.oblamovvv.yandexmusiclib;

import java.net.MalformedURLException;
import java.net.URL;

public class Cover {
    private final String prefix;
    private final String type;
    private final String url;

    public Cover(String prefix, String type, String url) {
        this.prefix = prefix;
        this.type = type;
        this.url = url;
    }

    public URL getURL(String size) throws MalformedURLException {
        if (size == null) size = "200x200";
        return new URL("https://" + url.replace("%%", size));
    }

    public URL getURL() throws MalformedURLException {
        return getURL(null);
    }

    public static class OgImage {
        private final String url;
        public OgImage(String url) { this.url = url; }
        public URL getURL(String size) throws MalformedURLException {
            if (size == null) size = "200x200";
            return new URL("https://" + url.replace("%%", size));
        }
        public URL getURL() throws MalformedURLException { return getURL(null); }
    }

    public static class TrackCover {
        private final String url;
        public TrackCover(String url) { this.url = url; }
        public URL getURL(String size) throws MalformedURLException {
            if (size == null) size = "200x200";
            return new URL("https://" + url.replace("%%", size));
        }
        public URL getURL() throws MalformedURLException { return getURL(null); }
    }
}
