package com.softwareProject.game_map.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;

/**
 * Drives the host sign-in endpoints the way the browser does, for integration tests that need a signed-in host.
 *
 * <p>Sign-in attempts are throttled per client address, and the throttle lives as long as the shared
 * application context. Each test therefore gets its own client address and its own usernames, so one
 * test's failed attempts can never lock another test out.
 */
public final class HostApi {

    public static final String PASSWORD = "correct horse battery";

    private static final AtomicInteger nextClient = new AtomicInteger(1);

    private final MockMvc mvc;
    private final String clientAddress;

    public HostApi(MockMvc mvc) {
        this.mvc = mvc;
        int n = nextClient.getAndIncrement();
        this.clientAddress = "10.0." + (n / 250) + "." + (n % 250 + 1);
    }

    /** A username nobody has registered yet, within the 24 character limit. */
    public static String uniqueUsername() {
        return "host-" + UUID.randomUUID().toString().substring(0, 12);
    }

    public static String credentials(String username, String password) {
        return "{\"username\":" + jsonString(username) + ",\"password\":" + jsonString(password) + "}";
    }

    public static String bearer(String token) {
        return "Bearer " + token;
    }

    /** Sends the request from this test's own client address. */
    public RequestPostProcessor fromThisClient() {
        return request -> {
            request.setRemoteAddr(clientAddress);
            return request;
        };
    }

    public MockHttpServletRequestBuilder registerRequest(String username, String password) {
        return post("/api/hosts/register").with(fromThisClient())
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials(username, password));
    }

    public MockHttpServletRequestBuilder loginRequest(String username, String password) {
        return post("/api/hosts/login").with(fromThisClient())
                .contentType(MediaType.APPLICATION_JSON)
                .content(credentials(username, password));
    }

    /** Registers a new host and returns its sign-in. */
    public SignedInHost register() throws Exception {
        return register(uniqueUsername());
    }

    public SignedInHost register(String username) throws Exception {
        String body = mvc.perform(registerRequest(username, PASSWORD))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return SignedInHost.from(body);
    }

    public SignedInHost login(String username) throws Exception {
        String body = mvc.perform(loginRequest(username, PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return SignedInHost.from(body);
    }

    private static String jsonString(String value) {
        return value == null ? "null" : "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    /** What a successful register or login hands the browser. */
    public record SignedInHost(String token, long id, String username) {

        public static SignedInHost from(String responseBody) {
            return new SignedInHost(
                    JsonPath.read(responseBody, "$.token"),
                    ((Number) JsonPath.read(responseBody, "$.host.id")).longValue(),
                    JsonPath.read(responseBody, "$.host.username"));
        }

        /** The Authorization header value the browser sends to act as this host. */
        public String authorization() {
            return bearer(token);
        }
    }
}
