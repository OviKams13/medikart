package com.medikart.testsupport;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Stands in for Google in the tests (plan 5.4): a local RSA key signs the test tokens and a tiny
 * HTTP server on the loopback address publishes its public half, as Google publishes its keys.
 * Nothing here talks to the internet.
 */
public final class FirebaseJwks {

    public static final String KEY_ID = "test-key-1";

    /** The key whose public half is published: tokens signed with it are genuine. */
    public static final RSAKey SIGNING_KEY = generate(KEY_ID);

    /** Another key with the same id, never published: a forger who copies the key id. */
    public static final RSAKey FOREIGN_KEY = generate(KEY_ID);

    private static final HttpServer SERVER = start();

    private FirebaseJwks() {}

    /** The address to give to {@code medikart.firebase.jwk-set-uri}. */
    public static String uri() {
        return "http://127.0.0.1:" + SERVER.getAddress().getPort() + "/jwks";
    }

    private static RSAKey generate(String keyId) {
        try {
            return new RSAKeyGenerator(2048).keyID(keyId).generate();
        } catch (com.nimbusds.jose.JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            byte[] body = new JWKSet(SIGNING_KEY.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            server.createContext("/jwks", exchange -> {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.setExecutor(null);
            // daemon thread: the JVM can exit without stopping the server
            Thread thread = new Thread(server::start, "test-jwks-server");
            thread.setDaemon(true);
            thread.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
