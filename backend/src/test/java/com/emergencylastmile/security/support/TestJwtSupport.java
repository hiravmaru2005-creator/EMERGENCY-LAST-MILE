package com.emergencylastmile.security.support;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.ECDSASigner;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.ECKey;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jose.jwk.gen.OctetSequenceKeyGenerator;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.PlainJWT;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.springframework.test.context.DynamicPropertyRegistry;

/**
 * Test-only Supabase-like token issuer.
 *
 * <p>Generates fresh key pairs per JVM (no real Supabase keys are used) and serves the public keys as a JWKS document
 * from a loopback HTTP server, so tests exercise the production {@code NimbusJwtDecoder}: remote JWKS fetching,
 * {@code kid} selection, ES256-only algorithm enforcement and all claim validators.
 *
 * <p>Published keys: {@link #PRIMARY_KEY} and {@link #ROTATED_KEY} (ES256) plus {@link #PUBLISHED_RSA_KEY}, which is
 * published to prove that RS256 is rejected even when its key is available. {@link #UNPUBLISHED_EC_KEY} is never
 * published.
 */
public final class TestJwtSupport {

    public static final String ISSUER = "https://jwt-test-project.supabase.invalid/auth/v1";
    public static final String AUDIENCE = "authenticated";
    public static final String JWKS_PATH = "/auth/v1/.well-known/jwks.json";
    public static final String ALLOWED_ORIGIN = "http://localhost:5173";

    public static final ECKey PRIMARY_KEY = ecKey("test-es256-primary");
    public static final ECKey ROTATED_KEY = ecKey("test-es256-rotated");
    public static final ECKey UNPUBLISHED_EC_KEY = ecKey("test-es256-unpublished");
    public static final RSAKey PUBLISHED_RSA_KEY = rsaKey("test-rs256-published");
    public static final OctetSequenceKey HMAC_KEY = hmacKey("test-hs256-shared-secret");

    private static final HttpServer JWKS_SERVER = startJwksServer(
            new JWKSet(List.<JWK>of(PRIMARY_KEY, ROTATED_KEY, PUBLISHED_RSA_KEY)).toString());

    private TestJwtSupport() {
    }

    public static String jwksUri() {
        return "http://127.0.0.1:" + JWKS_SERVER.getAddress().getPort() + JWKS_PATH;
    }

    /** Registers the security properties pointing at this test issuer. */
    public static void registerSecurityProperties(DynamicPropertyRegistry registry) {
        registry.add("app.security.supabase.issuer-uri", () -> ISSUER);
        registry.add("app.security.supabase.jwks-uri", TestJwtSupport::jwksUri);
        registry.add("app.security.supabase.expected-audience", () -> AUDIENCE);
        registry.add("app.security.cors.allowed-origins", () -> ALLOWED_ORIGIN);
    }

    /** A valid Supabase-style access token for {@code subject}, signed ES256 with the primary key. */
    public static TokenBuilder token(UUID subject) {
        return new TokenBuilder(subject.toString());
    }

    public static String validToken(UUID subject) {
        return token(subject).build();
    }

    public static final class TokenBuilder {

        private final Map<String, Object> claims = new LinkedHashMap<>();
        private JWK signingKey = PRIMARY_KEY;
        private JWSAlgorithm algorithm = JWSAlgorithm.ES256;
        private String keyId = PRIMARY_KEY.getKeyID();
        private boolean unsigned;

        private TokenBuilder(String subject) {
            Instant now = Instant.now();
            claims.put("iss", ISSUER);
            claims.put("sub", subject);
            claims.put("aud", AUDIENCE);
            claims.put("iat", now.getEpochSecond());
            claims.put("exp", now.plusSeconds(600).getEpochSecond());
            claims.put("role", "authenticated");
            claims.put("aal", "aal1");
            claims.put("email", "test-user@example.invalid");
            claims.put("is_anonymous", false);
            claims.put("session_id", UUID.randomUUID().toString());
        }

        public TokenBuilder claim(String name, Object value) {
            claims.put(name, value);
            return this;
        }

        public TokenBuilder without(String name) {
            claims.remove(name);
            return this;
        }

        public TokenBuilder issuer(String issuer) {
            return claim("iss", issuer);
        }

        public TokenBuilder audience(Object audience) {
            return claim("aud", audience);
        }

        public TokenBuilder subject(String subject) {
            return claim("sub", subject);
        }

        public TokenBuilder issuedAt(Instant issuedAt) {
            return claim("iat", issuedAt.getEpochSecond());
        }

        public TokenBuilder expiresAt(Instant expiresAt) {
            return claim("exp", expiresAt.getEpochSecond());
        }

        public TokenBuilder notBefore(Instant notBefore) {
            return claim("nbf", notBefore.getEpochSecond());
        }

        /** Signs with {@code key} using {@code alg}, advertising {@code key}'s own key ID. */
        public TokenBuilder signedWith(JWK key, JWSAlgorithm alg) {
            this.signingKey = key;
            this.algorithm = alg;
            this.keyId = key.getKeyID();
            return this;
        }

        /** Overrides the {@code kid} header independently of the signing key. */
        public TokenBuilder keyId(String kid) {
            this.keyId = kid;
            return this;
        }

        /** Produces an unsecured {@code alg=none} token. */
        public TokenBuilder unsigned() {
            this.unsigned = true;
            return this;
        }

        public String build() {
            try {
                JWTClaimsSet claimsSet = JWTClaimsSet.parse(claims);
                if (unsigned) {
                    return new PlainJWT(claimsSet).serialize();
                }
                JWSHeader header = new JWSHeader.Builder(algorithm).type(JOSEObjectType.JWT).keyID(keyId).build();
                SignedJWT jwt = new SignedJWT(header, claimsSet);
                jwt.sign(signerFor(signingKey));
                return jwt.serialize();
            } catch (ParseException | JOSEException ex) {
                throw new IllegalStateException("Could not build test token", ex);
            }
        }

        private static JWSSigner signerFor(JWK key) throws JOSEException {
            if (key instanceof ECKey ec) {
                return new ECDSASigner(ec);
            }
            if (key instanceof RSAKey rsa) {
                return new RSASSASigner(rsa);
            }
            if (key instanceof OctetSequenceKey oct) {
                return new MACSigner(oct);
            }
            throw new IllegalArgumentException("Unsupported test key type " + key.getKeyType());
        }
    }

    private static ECKey ecKey(String kid) {
        try {
            return new ECKeyGenerator(Curve.P_256).keyID(kid).algorithm(JWSAlgorithm.ES256)
                    .keyUse(KeyUse.SIGNATURE).generate();
        } catch (JOSEException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static RSAKey rsaKey(String kid) {
        try {
            return new RSAKeyGenerator(2048).keyID(kid).algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE)
                    .generate();
        } catch (JOSEException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static OctetSequenceKey hmacKey(String kid) {
        try {
            return new OctetSequenceKeyGenerator(256).keyID(kid).algorithm(JWSAlgorithm.HS256).generate();
        } catch (JOSEException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static HttpServer startJwksServer(String publicJwksJson) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            byte[] body = publicJwksJson.getBytes(StandardCharsets.UTF_8);
            server.createContext(JWKS_PATH, exchange -> {
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            });
            server.setExecutor(Executors.newFixedThreadPool(2, runnable -> {
                Thread thread = new Thread(runnable, "test-jwks-server");
                thread.setDaemon(true);
                return thread;
            }));
            server.start();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> server.stop(0)));
            return server;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
