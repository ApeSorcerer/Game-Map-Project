package com.softwareProject.game_map.adapters.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;
import com.softwareProject.game_map.domain.model.DefaultGamePresets;
import com.softwareProject.game_map.support.HostApi;
import com.softwareProject.game_map.support.HostApi.SignedInHost;
import com.softwareProject.game_map.support.IntegrationTest;

import tools.jackson.databind.ObjectMapper;

/** Game presets, end to end: HTTP, host sign-in, the service rules and the database round trip. */
@IntegrationTest
class GamePresetApiIntegrationTest {

    private static final List<String> DEFAULT_NAMES = List.of(
            DefaultGamePresets.TEAM_DEATHMATCH, DefaultGamePresets.SEARCH_AND_DESTROY,
            DefaultGamePresets.FREE_FOR_ALL, DefaultGamePresets.HARDCORE);

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;

    private SignedInHost host;
    private SignedInHost otherHost;

    @BeforeEach
    void signInTwoHosts() throws Exception {
        HostApi hosts = new HostApi(mvc);
        host = hosts.register();
        otherHost = hosts.register();
    }

    @Test
    void theDefaultsAreAvailableWithoutSigningIn() throws Exception {
        mvc.perform(get("/api/presets/defaults"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name", containsInAnyOrder(DEFAULT_NAMES.toArray())))
                .andExpect(jsonPath("$[*].hostId", everyItem(nullValue())));
    }

    @Test
    void defaultsCanBeReadButNotChangedOrDeleted() throws Exception {
        long defaultId = defaultPresetId(DefaultGamePresets.HARDCORE);

        as(host, get("/api/presets/" + defaultId)).andExpect(status().isOk());
        as(host, put("/api/presets/" + defaultId), body("Hijacked", settings())).andExpect(status().isForbidden());
        as(host, delete("/api/presets/" + defaultId)).andExpect(status().isForbidden());

        as(host, get("/api/presets/" + defaultId))
                .andExpect(jsonPath("$.name").value(DefaultGamePresets.HARDCORE))
                .andExpect(jsonPath("$.hostId").value(nullValue()));
    }

    @Test
    void everythingButTheDefaultsNeedsASignedInHost() throws Exception {
        long id = createPreset(host, "Mine");

        mvc.perform(get("/api/presets")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/presets/" + id)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/presets").contentType(MediaType.APPLICATION_JSON).content(body("New", settings())))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/presets/" + id).contentType(MediaType.APPLICATION_JSON).content(body("Renamed", settings())))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/presets/" + id)).andExpect(status().isUnauthorized());
    }

    // Also pins the JSON field names the frontend sends (types.ts), e.g. UAV_cooldown_seconds.
    @Test
    void aCreatedPresetBelongsToTheHostAndKeepsEverySetting() throws Exception {
        Map<String, Object> settings = settings();
        settings.put("locationVisibility", "VICINITY");
        settings.put("locationAccuracy", 75.0);
        settings.put("playerLimit", 16);
        settings.put("teamSize", 4);
        settings.put("allowPowerups", true);
        settings.put("allowedPowerups", Map.of("UAV", true, "SeekAndDestroy", true, "StormBomb", false, "Lie", false));
        settings.put("UAV_cooldown_seconds", 120);
        settings.put("SeekAndDestroy_duration_seconds", 15);
        settings.put("boundary", Map.of("type", "CIRCLE", "center", Map.of("lat", 53.2743, "lng", -9.0492), "radiusMeters", 400.0));
        settings.put("teamPowerupSettings", Map.of("1", Map.of("allowedPowerups", Map.of("UAV", false), "UAV_cooldown_seconds", 600)));

        long id = createPreset(host, "Night Ops", settings);

        // read back from the database, not from the response to the create
        as(host, get("/api/presets/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Night Ops"))
                .andExpect(jsonPath("$.hostId").value(host.id()))
                .andExpect(jsonPath("$.settings.locationVisibility").value("VICINITY"))
                .andExpect(jsonPath("$.settings.locationAccuracy").value(75.0))
                .andExpect(jsonPath("$.settings.playerLimit").value(16))
                .andExpect(jsonPath("$.settings.teamSize").value(4))
                .andExpect(jsonPath("$.settings.allowedPowerups.SeekAndDestroy").value(true))
                .andExpect(jsonPath("$.settings.allowedPowerups.StormBomb").value(false))
                .andExpect(jsonPath("$.settings.UAV_cooldown_seconds").value(120))
                .andExpect(jsonPath("$.settings.SeekAndDestroy_duration_seconds").value(15))
                .andExpect(jsonPath("$.settings.boundary.type").value("CIRCLE"))
                .andExpect(jsonPath("$.settings.boundary.radiusMeters").value(400.0))
                .andExpect(jsonPath("$.settings.teamPowerupSettings.1.allowedPowerups.UAV").value(false))
                .andExpect(jsonPath("$.settings.teamPowerupSettings.1.UAV_cooldown_seconds").value(600));
    }

    @Test
    void theRequestBodyCannotPickTheOwner() throws Exception {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("name", "Sneaky");
        request.put("hostId", otherHost.id());
        request.put("settings", settings());

        as(host, post("/api/presets"), json.writeValueAsString(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.hostId").value(host.id()));
    }

    @Test
    void theListIsTheDefaultsThenOnlyTheHostsOwnPresets() throws Exception {
        createPreset(host, "Mine A");
        createPreset(host, "Mine B");
        createPreset(otherHost, "Theirs");

        int defaults = DEFAULT_NAMES.size();
        String response = as(host, get("/api/presets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(defaults + 2)))
                .andExpect(jsonPath("$[0:" + defaults + "].hostId", everyItem(nullValue())))
                .andExpect(jsonPath("$[" + defaults + ":].name", contains("Mine A", "Mine B")))
                .andReturn().getResponse().getContentAsString();

        List<Number> ownerIds = JsonPath.read(response, "$[" + defaults + ":].hostId");
        assertThat(ownerIds).extracting(Number::longValue).containsOnly(host.id());
    }

    @Test
    void aHostCanUpdateAndDeleteTheirOwnPreset() throws Exception {
        long id = createPreset(host, "Draft");

        as(host, put("/api/presets/" + id), body("Final", with("playerLimit", 20))).andExpect(status().isOk());
        as(host, get("/api/presets/" + id))
                .andExpect(jsonPath("$.name").value("Final"))
                .andExpect(jsonPath("$.settings.playerLimit").value(20));

        as(host, delete("/api/presets/" + id)).andExpect(status().isNoContent());
        as(host, get("/api/presets/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void aHostCannotTouchAnotherHostsPreset() throws Exception {
        long theirs = createPreset(otherHost, "Theirs");

        as(host, get("/api/presets/" + theirs)).andExpect(status().isForbidden());
        as(host, put("/api/presets/" + theirs), body("Stolen", settings())).andExpect(status().isForbidden());
        as(host, delete("/api/presets/" + theirs)).andExpect(status().isForbidden());

        as(otherHost, get("/api/presets/" + theirs)).andExpect(jsonPath("$.name").value("Theirs"));
        as(host, get("/api/presets")).andExpect(jsonPath("$[*].name", not(hasItem("Theirs"))));
    }

    // ---- helpers --------------------------------------------------------------------------------

    private ResultActions as(SignedInHost who, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header(HttpHeaders.AUTHORIZATION, who.authorization()));
    }

    private ResultActions as(SignedInHost who, MockHttpServletRequestBuilder request, String body) throws Exception {
        return as(who, request.contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private long createPreset(SignedInHost owner, String name) throws Exception {
        return createPreset(owner, name, settings());
    }

    private long createPreset(SignedInHost owner, String name, Map<String, Object> settings) throws Exception {
        String response = as(owner, post("/api/presets"), body(name, settings))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    private long defaultPresetId(String name) throws Exception {
        String response = mvc.perform(get("/api/presets/defaults")).andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(response, "$[?(@.name == '" + name + "')].id");
        return ids.getFirst().longValue();
    }

    private String body(String name, Map<String, Object> settings) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("name", name);
        request.put("settings", settings);
        return json.writeValueAsString(request);
    }

    /** Valid settings in the shape the frontend sends. */
    private static Map<String, Object> settings() {
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("locationVisibility", "TEAM_ONLY");
        settings.put("locationAccuracy", 100.0);
        settings.put("playerLimit", 10);
        settings.put("playersChooseTeams", true);
        settings.put("teamSize", 5);
        settings.put("letPlayersJoinMidgame", false);
        settings.put("allowPowerups", false);
        settings.put("UAV_cooldown_seconds", 300);
        settings.put("UAV_duration_seconds", 30);
        return settings;
    }

    private static Map<String, Object> with(String key, Object value) {
        Map<String, Object> settings = settings();
        settings.put(key, value);
        return settings;
    }
}
