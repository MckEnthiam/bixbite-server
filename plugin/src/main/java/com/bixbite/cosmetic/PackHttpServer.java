package com.bixbite.cosmetic;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/**
 * Mini serveur HTTP (inclus dans le JDK, aucune dépendance) qui sert uniquement le zip du pack.
 * Tourne sur son propre thread et n'appelle jamais l'API Bukkit.
 */
final class PackHttpServer {

    static final String PATH = "/bixbite-pack.zip";

    private final HttpServer server;

    PackHttpServer(int port, byte[] zip) throws IOException {
        server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                if (!PATH.equals(exchange.getRequestURI().getPath()) || !"GET".equals(exchange.getRequestMethod())) {
                    exchange.sendResponseHeaders(404, -1);
                    return;
                }
                exchange.getResponseHeaders().add("Content-Type", "application/zip");
                exchange.sendResponseHeaders(200, zip.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(zip);
                }
            }
        });
        server.setExecutor(Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "Bixbite-PackHttp");
            thread.setDaemon(true);
            return thread;
        }));
        server.start();
    }

    void stop() {
        server.stop(0);
    }
}
