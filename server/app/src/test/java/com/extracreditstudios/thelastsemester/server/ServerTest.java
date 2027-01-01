package com.extracreditstudios.thelastsemester.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.extracreditstudios.thelastsemester.server.security.SessionTokens;
import com.extracreditstudios.thelastsemester.shared.messages.Protocol;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ServerTest {

    private static final String LOOPBACK = "127.0.0.1";
    private static final String DELETE_ACCOUNT_PAGE = "/delete-account/";

    private static Javalin server;
    private static HttpClient client;
    private static String baseUrl;
    private static byte[] indexHtml;

    @BeforeAll
    static void setUp() throws IOException {
        try (InputStream stream = ServerTest.class.getResourceAsStream(
                "/static/delete-account/index.html")) {
            assertNotNull(stream,
                    "Expected /static/delete-account/index.html resource on classpath");
            indexHtml = stream.readAllBytes();
        }
        // No test reaches the database, so no DataSource is needed.
        server = startServer(Server.createServer(null));
        baseUrl = urlOf(server);
        client = HttpClient.newHttpClient();
    }

    @AfterAll
    static void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void getDeleteAccountPageServesStaticHtmlWithoutProtocolVersion() throws Exception {
        HttpResponse<String> response = send(request("GET", DELETE_ACCOUNT_PAGE));

        assertEquals(200, response.statusCode());
        assertHtml(response);
        assertEquals(new String(indexHtml, StandardCharsets.UTF_8), response.body());
    }

    @Test
    void headDeleteAccountPageSendsSameHeadersAsGetWithoutBody() throws Exception {
        HttpResponse<String> get = send(request("GET", DELETE_ACCOUNT_PAGE));
        HttpResponse<String> response = send(request("HEAD", DELETE_ACCOUNT_PAGE));

        assertEquals(200, response.statusCode());
        assertHtml(response);
        assertEquals(get.headers().firstValue("Content-Type"),
                response.headers().firstValue("Content-Type"));
        assertEquals(get.headers().firstValue("Content-Length"),
                response.headers().firstValue("Content-Length"));
        assertEquals("", response.body());
    }

    @Test
    void getDeleteAccountPageWithQueryParametersServesStaticHtml() throws Exception {
        HttpResponse<String> response = send(request("GET", DELETE_ACCOUNT_PAGE + "?source=test"));

        assertEquals(200, response.statusCode());
        assertHtml(response);
        assertTrue(response.body().contains("<!DOCTYPE html>"));
    }

    @Test
    void protocolVersionCanBeDiscoveredWithoutAProtocolHeader() throws Exception {
        HttpResponse<String> response = send(request("GET", "/protocol-version"));

        assertEquals(200, response.statusCode());
        assertEquals("no-store", response.headers().firstValue("Cache-Control").orElse(""));
        assertEquals(Protocol.VERSION,
                new ObjectMapper().readTree(response.body()).path("protocolVersion").asText());
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            "POST, /api/auth/login",
            "GET, /api/auth/login",
            "HEAD, /api/auth/login",
            "POST, /api/auth/register",
            "POST, /api/auth/logout",
            "PUT, /api/account/password",
            "POST, /api/account/delete",
            "GET, /api/account/delete",
            "POST, /api/character/select",
            "GET, /api/auth/unknown",
    })
    void apiPathsRequireProtocolVersion(String method, String path) throws Exception {
        assertEquals(426, send(request(method, path)).statusCode());
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            "GET, /api/auth/login",
            "POST, /api/auth/login",
            "POST, /api/character/select",
            "GET, /api/lobby",
            "GET, /api/fight",
            "POST, /api/fight/select",
    })
    void apiPathsRejectWrongProtocolVersion(String method, String path) throws Exception {
        HttpRequest.Builder request = request(method, path).header("protocol-version", "1.0.0");

        assertEquals(426, send(request).statusCode());
    }

    @Test
    void apiPathWithProtocolVersionReachesHandler() throws Exception {
        // An empty body fails validation before the handler touches the database.
        HttpRequest.Builder request = request("POST", "/api/auth/login")
                .header("protocol-version", Protocol.VERSION)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}"));

        assertEquals(400, send(request).statusCode());
    }

    @Test
    void logoutWithoutSessionTokenIsUnauthorized() throws Exception {
        HttpRequest.Builder request = request("POST", "/api/auth/logout")
                .header("protocol-version", Protocol.VERSION);

        assertEquals(401, send(request).statusCode());
    }

    @Test
    void logoutWithInvalidSessionTokenIsUnauthorized() throws Exception {
        HttpRequest.Builder request = request("POST", "/api/auth/logout")
                .header("protocol-version", Protocol.VERSION)
                .header("Authorization", "Bearer invalid");

        assertEquals(401, send(request).statusCode());
    }

    @Test
    void changePasswordWithoutSessionTokenIsUnauthorized() throws Exception {
        HttpRequest.Builder request = request("PUT", "/api/account/password")
                .header("protocol-version", Protocol.VERSION);

        assertEquals(401, send(request).statusCode());
    }

    @Test
    void changePasswordWithInvalidAuthorizationIsUnauthorized() throws Exception {
        HttpRequest.Builder request = request("PUT", "/api/account/password")
                .header("protocol-version", Protocol.VERSION)
                .header("Authorization", "Basic invalid");

        assertEquals(401, send(request).statusCode());
    }

    @Test
    void changePasswordRejectsMalformedBearerBeforeParsingBody() throws Exception {
        HttpResponse<String> response = send(request("PUT", "/api/account/password")
                .header("protocol-version", Protocol.VERSION)
                .header("Authorization", "Bearer malformed"));
        assertEquals(401, response.statusCode());
        assertEquals("Bearer", response.headers().firstValue("WWW-Authenticate").orElse(""));
    }

    @Test
    void changePasswordAcceptsLowercaseBearerAndExtraSpaces() throws Exception {
        HttpResponse<String> response = send(request("PUT", "/api/account/password")
                .header("protocol-version", Protocol.VERSION)
                .header("Authorization", "bearer   " + SessionTokens.newToken())
                .PUT(HttpRequest.BodyPublishers.ofString("null")));
        assertEquals(400, response.statusCode());
    }

    @Test
    void changePasswordWithNullBodyIsBadRequest() throws Exception {
        assertChangePasswordError("null", "A JSON body with two passwords is required");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            """
            {"new_password":"NewPassword12345"}
            """,
            """
            {"new_password":"NewPassword12345","old_password":null}
            """,
            """
            {"new_password":"NewPassword12345","old_password":""}
            """
    })
    void changePasswordWithoutOldPasswordIsBadRequest(String body) throws Exception {
        assertChangePasswordError(body, "Old password is required");
    }

    @ParameterizedTest
    @ValueSource(ints = {14, 129})
    void changePasswordWithInvalidOldPasswordLengthIsBadRequest(int length) throws Exception {
        assertChangePasswordError("""
                {"new_password":"NewPassword12345","old_password":"%s"}
                """.formatted("x".repeat(length)),
                "Old password must be 15-128 characters long");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            """
            {"old_password":"OldPassword12345"}
            """,
            """
            {"old_password":"OldPassword12345","new_password":null}
            """,
            """
            {"old_password":"OldPassword12345","new_password":""}
            """
    })
    void changePasswordWithoutNewPasswordIsBadRequest(String body) throws Exception {
        assertChangePasswordError(body, "New password is required");
    }

    @ParameterizedTest
    @ValueSource(ints = {14, 129})
    void changePasswordWithInvalidNewPasswordLengthIsBadRequest(int length) throws Exception {
        assertChangePasswordError("""
                {"old_password":"OldPassword12345","new_password":"%s"}
                """.formatted("NewPassword" + "x".repeat(length - 11)),
                "New password must be 15-128 characters long");
    }

    private static void assertChangePasswordError(String body, String message) throws Exception {
        HttpResponse<String> response = send(request("PUT", "/api/account/password")
                .header("protocol-version", Protocol.VERSION)
                .header("Authorization", "Bearer " + SessionTokens.newToken())
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(body)));

        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains(message));
        assertFalse(response.body().contains("OldPassword"));
        assertFalse(response.body().contains("NewPassword"));
    }

    @Test
    void deleteAccountWithoutSessionTokenIsUnauthorized() throws Exception {
        HttpRequest.Builder request = request("POST", "/api/account/delete")
                .header("protocol-version", Protocol.VERSION)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"password\":\"OldPassword12345\"}"));

        assertEquals(401, send(request).statusCode());
    }

    @Test
    void deleteAccountWithInvalidSessionTokenIsUnauthorized() throws Exception {
        HttpRequest.Builder request = request("POST", "/api/account/delete")
                .header("protocol-version", Protocol.VERSION)
                .header("Authorization", "Bearer invalid")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"password\":\"OldPassword12345\"}"));

        assertEquals(401, send(request).statusCode());
    }

    @ParameterizedTest
    @ValueSource(ints = {14, 129})
    void invalidDeletePasswordLengthReturnsBadRequest(int length) throws Exception {
        String password = "x".repeat(length);
        for (String path : new String[]{"/api/account/delete", "/api/account/delete-with-credentials"}) {
            String username = path.endsWith("credentials") ? "\"username\":\"alice\"," : "";
            HttpResponse<String> response = send(request("POST", path)
                    .header("protocol-version", Protocol.VERSION)
                    .header("Authorization", "Bearer " + SessionTokens.newToken())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(
                            "{" + username + "\"password\":\"" + password + "\"}")));

            assertEquals(400, response.statusCode(), path);
            assertTrue(!response.body().contains(password), path);
        }
    }

    @Test
    void deleteWithCredentialsWithoutUsernameIsBadRequest() throws Exception {
        HttpRequest.Builder request = request("POST", "/api/account/delete-with-credentials")
                .header("protocol-version", Protocol.VERSION)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"password\":\"OldPassword12345\"}"));

        assertEquals(400, send(request).statusCode());
    }

    @Test
    void deleteWithCredentialsWithoutPasswordIsBadRequest() throws Exception {
        HttpRequest.Builder request = request("POST", "/api/account/delete-with-credentials")
                .header("protocol-version", Protocol.VERSION)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"username\":\"alice\"}"));

        assertEquals(400, send(request).statusCode());
    }

    // The select character tests below fail before the handler touches the
    // database.
    @Test
    void selectCharacterWithoutSessionTokenIsUnauthorized() throws Exception {
        HttpResponse<String> response = send(selectCharacter(null, "{\"character_id\": 2}"));

        assertEquals(401, response.statusCode());
        assertEquals("Bearer", response.headers().firstValue("WWW-Authenticate").orElse(""));
    }

    @ParameterizedTest
    @ValueSource(strings = { "Bearer ", "Bearer invalid", "Basic abc", "invalid" })
    void selectCharacterWithInvalidSessionTokenIsUnauthorized(String authorization)
            throws Exception {
        HttpRequest.Builder request = selectCharacter(null, "{\"character_id\": 2}")
                .header("Authorization", authorization);

        assertEquals(401, send(request).statusCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}", // missing character_id
            "{\"character_id\": null}",
            "{\"other\": 2}",
            "{\"character_id\": -1}", // not a selectable character
            "{\"character_id\": 8}",
            "{\"character_id\": 2147483648}",
            "{\"character_id\": 2.5}", // not an integer
            "{\"character_id\": \"2\"}",
            "{\"character_id\": true}",
            "{\"character_id\": 2, \"other\": 1}", // unexpected field
            "", // invalid JSON
            "{\"character_id\": 2",
            "{\"character_id\": 2} {}",
            "[2]",
            "2",
    })
    void selectCharacterWithInvalidBodyIsBadRequest(String body) throws Exception {
        assertEquals(400, send(selectCharacter(SessionTokens.newToken(), body)).statusCode());
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            "GET, /favicon.ico",
            "GET, /robots.txt",
            "HEAD, /favicon.ico",
            "POST, /",
            "OPTIONS, /",
            "GET, /auth",
    })
    void nonApiPathsDoNotRequireProtocolVersion(String method, String path) throws Exception {
        assertEquals(404, send(request(method, path)).statusCode());
    }

    @Test
    void contextPathKeepsPageAndProtocolCheckWorking() throws Exception {
        Javalin prefixed = startServer(
                Server.createServer(null, cfg -> cfg.router.contextPath = "/prefix"));
        try {
            String prefixedUrl = urlOf(prefixed) + "/prefix";

            HttpResponse<String> page = send(request(prefixedUrl, "GET", DELETE_ACCOUNT_PAGE));
            assertEquals(200, page.statusCode());
            assertHtml(page);

            assertEquals(426, send(request(prefixedUrl, "POST", "/api/auth/login")).statusCode());
            assertEquals(404, send(request(prefixedUrl, "GET", "/favicon.ico")).statusCode());
        } finally {
            prefixed.stop();
        }
    }

    private static Javalin startServer(Javalin javalin) {
        // Port 0 picks a free port. Binding to loopback keeps the test server off the
        // network.
        return javalin.start(LOOPBACK, 0);
    }

    private static String urlOf(Javalin javalin) {
        return "http://" + LOOPBACK + ":" + javalin.port();
    }

    private static HttpRequest.Builder request(String method, String path) {
        return request(baseUrl, method, path);
    }

    private static HttpRequest.Builder request(String url, String method, String path) {
        return HttpRequest.newBuilder(URI.create(url + path))
                .method(method, HttpRequest.BodyPublishers.noBody());
    }

    /** Builds a select character request with a valid protocol version. */
    static HttpRequest.Builder selectCharacter(String url, String sessionToken, String body) {
        HttpRequest.Builder request = HttpRequest
                .newBuilder(URI.create(url + "/api/character/select"))
                .header("protocol-version", Protocol.VERSION)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (sessionToken != null) {
            request.header("Authorization", "Bearer " + sessionToken);
        }
        return request;
    }

    private static HttpRequest.Builder selectCharacter(String sessionToken, String body) {
        return selectCharacter(baseUrl, sessionToken, body);
    }

    private static HttpResponse<String> send(HttpRequest.Builder request)
            throws IOException, InterruptedException {
        return client.send(request.build(),
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static void assertHtml(HttpResponse<String> response) {
        String contentType = response.headers().firstValue("Content-Type").orElse("");
        assertTrue(contentType.startsWith("text/html"),
                "Expected text/html Content-Type, got: " + contentType);
    }
}
