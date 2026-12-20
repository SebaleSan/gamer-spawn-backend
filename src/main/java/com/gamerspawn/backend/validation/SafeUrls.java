package com.gamerspawn.backend.validation;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class SafeUrls {

    public static final List<String> IMAGE_HOSTS = List.of("i.imgur.com", "images.unsplash.com");

    private static final Pattern CSS_UNSAFE_CHARACTERS = Pattern.compile("[()'\"\\\\;\\s]");

    private SafeUrls() {
    }

    public static URI requireHttps(String rawUrl, int maxLength) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw badRequest("La URL no puede estar vacía.");
        }

        String url = rawUrl.trim();
        if (url.length() > maxLength) {
            throw badRequest("La URL no puede superar los " + maxLength + " caracteres.");
        }

        URI uri;
        try {
            uri = new URI(url);
        } catch (URISyntaxException exception) {
            throw badRequest("La URL tiene un formato inválido.");
        }

        if (!"https".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null
                || uri.getRawUserInfo() != null) {
            throw badRequest("La URL debe comenzar con https://.");
        }
        return uri;
    }

    public static String requireImageUrl(String rawUrl, int maxLength) {
        URI uri = requireHttps(rawUrl, maxLength);
        if (!IMAGE_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT)) || uri.getPort() != -1) {
            throw badRequest("La imagen debe ser un enlace de " + String.join(" o ", IMAGE_HOSTS) + ".");
        }
        return uri.toString();
    }

    public static String requireCssSafeImageUrl(String rawUrl, int maxLength) {
        String url = requireImageUrl(rawUrl, maxLength);
        if (CSS_UNSAFE_CHARACTERS.matcher(url).find()) {
            throw badRequest("La URL contiene caracteres no permitidos.");
        }
        return url;
    }

    public static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
