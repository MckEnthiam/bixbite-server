package com.bixbite.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

/** Récupère le skin signé d'un compte Minecraft officiel (API publique de Mojang). Appels bloquants : hors thread principal. */
final class MojangSkins {

    record Skin(String name, String value, String signature) {
    }

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private MojangSkins() {
    }

    static Optional<Skin> fetch(String name) throws Exception {
        JsonObject profile = get("https://api.mojang.com/users/profiles/minecraft/" + URLEncoder.encode(name, StandardCharsets.UTF_8));
        if (profile == null || !profile.has("id")) {
            return Optional.empty();
        }
        JsonObject session = get("https://sessionserver.mojang.com/session/minecraft/profile/" + profile.get("id").getAsString() + "?unsigned=false");
        if (session == null || !session.has("properties")) {
            return Optional.empty();
        }
        JsonArray properties = session.getAsJsonArray("properties");
        for (JsonElement element : properties) {
            JsonObject property = element.getAsJsonObject();
            if ("textures".equals(property.get("name").getAsString()) && property.has("signature")) {
                return Optional.of(new Skin(profile.get("name").getAsString(),
                        property.get("value").getAsString(), property.get("signature").getAsString()));
            }
        }
        return Optional.empty();
    }

    private static JsonObject get(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                .header("User-Agent", "Bixbite-Server").GET().build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200 || response.body().isBlank()) {
            return null;
        }
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }
}
