package com.example.inspection.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.example.inspection.support.ApiTest;
import com.example.inspection.user.Role;
import com.jayway.jsonpath.JsonPath;

class AuthAndSecurityTest extends ApiTest {

    private static final String STATION_JSON = """
            {"name":"Izmir Bornova","city":"Izmir","address":"Bornova","capacity":2}""";

    @Test
    void registerThenLoginThenCallProtectedEndpoint() throws Exception {
        postJson("/auth/register", null, """
                {"email":"New.Owner@Example.com","password":"password1","fullName":"New Owner"}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"));

        String body = postJson("/auth/login", null, """
                {"email":"new.owner@example.com","password":"password1"}""")
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");

        getAs("/me", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("new.owner@example.com"))
                .andExpect(jsonPath("$.role").value("OWNER"));
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String json = """
                {"email":"dup@example.com","password":"password1","fullName":"Dup"}""";
        postJson("/auth/register", null, json).andExpect(status().isCreated());
        postJson("/auth/register", null, json).andExpect(status().isConflict());
    }

    @Test
    void wrongPasswordGives401WithoutRevealingWhichPartWasWrong() throws Exception {
        postJson("/auth/login", null, """
                {"email":"nobody@example.com","password":"password1"}""")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    @Test
    void tamperedTokenIsRejected() throws Exception {
        String token = tokenFor(data.owner());
        getAs("/me", token.substring(0, token.length() - 2) + "xx").andExpect(status().isUnauthorized());
    }

    @Test
    void stationWritesNeedAdmin() throws Exception {
        postJson("/stations", null, STATION_JSON).andExpect(status().isUnauthorized());
        postJson("/stations", tokenFor(data.owner()), STATION_JSON).andExpect(status().isForbidden());
        postJson("/stations", tokenFor(data.user(Role.ADMIN, null)), STATION_JSON)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.city").value("Izmir"));
    }

    @Test
    void stationsAreBrowsableWithoutLogin() throws Exception {
        long id = data.station(1).getId();
        getAs("/stations/" + id, null).andExpect(status().isOk());
        getAs("/stations/999999", null).andExpect(status().isNotFound());
    }

    @Test
    void validationErrorsListTheFields() throws Exception {
        postJson("/stations", tokenFor(data.user(Role.ADMIN, null)), """
                {"name":"","city":"Izmir","address":"x","capacity":0}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.capacity").exists());
    }

    @Test
    void stationStillInUseCannotBeDeleted() throws Exception {
        var station = data.station(1);
        data.staff(station);
        mvc.perform(delete("/stations/" + station.getId())
                        .header("Authorization", "Bearer " + tokenFor(data.user(Role.ADMIN, null))))
                .andExpect(status().isConflict());
    }

    @Test
    void onlyAdminsCreateStaff() throws Exception {
        long stationId = data.station(1).getId();
        String json = """
                {"email":"staff-%d@example.com","password":"password1","fullName":"Staff","role":"STAFF","stationId":%d}"""
                .formatted(stationId, stationId);
        postJson("/admin/users", tokenFor(data.owner()), json).andExpect(status().isForbidden());
        postJson("/admin/users", tokenFor(data.user(Role.ADMIN, null)), json)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stationId").value(stationId));
    }

    @Test
    void staffWithoutStationIsRejected() throws Exception {
        postJson("/admin/users", tokenFor(data.user(Role.ADMIN, null)), """
                {"email":"nostation@example.com","password":"password1","fullName":"S","role":"STAFF"}""")
                .andExpect(status().is(422));
    }
}
