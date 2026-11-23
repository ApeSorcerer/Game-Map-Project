package com.softwareProject.game_map.adapters.http;

import com.jayway.jsonpath.JsonPath;
import com.softwareProject.game_map.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.ThreadLocalRandom;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Integration test for saving a play area boundary through the settings endpoint.
 * <p>
 * Runs the whole application (controller, JSON reading, boundary validation
 * and the error handler) against in memory test database.
 */
@IntegrationTest
class BoundarySettingsIT {
    
    //Fake browser, sends HTTP requests to app
    @Autowired 
    private MockMvc mockMvc;

    private record TestRoom(String code, long hostId, String playerToken) {}

    private TestRoom createRoom() throws Exception {
        long hostId = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        var result = mockMvc.perform(post("/rooms")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                     {"name": "BoundaryHost", "playerId": %d}
                                     """.formatted(hostId)))
                            .andExpect(status().isOk())
                            .andReturn().getResponse();
        String response = result.getContentAsString();
        String code = JsonPath.read(response, "$.roomCode");
        return new TestRoom(code, hostId, result.getHeader("X-Player-Token"));
    }

    // Json body for a settings update.
    private static String settingsWith(long hostId, String boundaryJson) {
        return """
                {
                  "playerId": %d,
                  "settings": {
                   "locationVisibility": "EXACT",
                   "boundary": %s
                  }
                }
                """.formatted(hostId, boundaryJson);
    }

    @Test 
    void crossingBoundaryIsRejectedWithReason() throws Exception {
        TestRoom room = createRoom();
        String bowTie = """
                {"type": "POLYGON", "points": [
                  {"lat": 53.2700, "lng": -9.0500},
                  {"lat": 53.2709, "lng": -9.0485},
                  {"lat": 53.2709, "lng": -9.0500},
                  {"lat": 53.2700, "lng": -9.0485}
                ]}
                """;

        //Host tries to save it
        // rejected with bad request.
        mockMvc.perform(put("/rooms/" + room.code() + "/settings")
                        .header("Authorization", "Bearer " + room.playerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsWith(room.hostId(), bowTie)))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.message", containsString("cross")));
    }

    @Test 
    void validCircleIsSaved() throws Exception {
        TestRoom room = createRoom();
        String circle = """
                {"type": "CIRCLE", "center": {"lat": 53.2700, "lng": -9.0500}, "radiusMeters": 200}
                """;

        mockMvc.perform(put("/rooms/" + room.code() + "/settings")
                        .header("Authorization", "Bearer " + room.playerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settingsWith(room.hostId(), circle)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.settings.boundary.type").value("CIRCLE"))
                        .andExpect(jsonPath("$.settings.boundary.radiusMeters").value(200.0));
    }
}
