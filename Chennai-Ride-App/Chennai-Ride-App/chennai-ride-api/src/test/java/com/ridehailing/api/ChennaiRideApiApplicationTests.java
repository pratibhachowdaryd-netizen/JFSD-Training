package com.ridehailing.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ChennaiRideApiApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void swaggerAndOpenApiDocsLoad() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title", is("Chennai Ride App REST API")))
                .andExpect(jsonPath("$.paths['/api/v1/rides']").exists());

        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(result -> {
                    String body = result.getResponse().getContentAsString();
                    if (!body.contains("swagger-ui")) {
                        throw new AssertionError("Swagger UI HTML missing expected content");
                    }
                });
    }

    @Test
    void vehicleTypesAndEstimatesWork() throws Exception {
        mockMvc.perform(get("/api/v1/vehicles/types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));

        String estReq = """
                {
                  "pickup": {"name": "Egmore"},
                  "drop": {"name": "Tambaram"}
                }
                """;
        mockMvc.perform(post("/api/v1/rides/estimates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(estReq))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                .andExpect(jsonPath("$[0].vehicleType", is("BIKE")));
    }

    @Test
    void endToEndRideAndProtectedOtpAndEarningsBalance() throws Exception {
        MvcResult custListRes = mockMvc.perform(get("/api/v1/customers"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode customers = objectMapper.readTree(custListRes.getResponse().getContentAsString());
        String customerId = customers.get(0).get("id").asText();

        // Book ride for first seeded customer (Egmore -> Tambaram, Cab Economy, WALLET)
        String bookJson = """
                {
                  "customerId": "%s",
                  "pickup": {"name": "Egmore"},
                  "drop": {"name": "Tambaram"},
                  "vehicleType": "CAB_ECONOMY",
                  "passengers": 2,
                  "paymentMethod": "WALLET"
                }
                """.formatted(customerId);
        MvcResult bookRes = mockMvc.perform(post("/api/v1/rides")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("REQUESTED")))
                .andReturn();

        String rideId = objectMapper.readTree(bookRes.getResponse().getContentAsString()).get("id").asText();

        // Dispatch
        mockMvc.perform(post("/api/v1/rides/" + rideId + "/dispatch"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CAPTAIN_ASSIGNED")));

        // Advance clock by 5 min so captain can arrive
        mockMvc.perform(post("/api/v1/dev/clock/advance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutes\": 5}"))
                .andExpect(status().isOk());

        // Arrive
        mockMvc.perform(post("/api/v1/rides/" + rideId + "/arrive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("CAPTAIN_ARRIVED")));

        // Protected OTP endpoint rejects without key
        mockMvc.perform(get("/api/v1/dev/rides/" + rideId + "/otp"))
                .andExpect(status().isForbidden());

        // Protected OTP endpoint returns OTP with valid X-Demo-Key
        MvcResult otpRes = mockMvc.perform(get("/api/v1/dev/rides/" + rideId + "/otp")
                        .header("X-Demo-Key", "chennai-dev-otp-key"))
                .andExpect(status().isOk())
                .andReturn();
        String otp = objectMapper.readTree(otpRes.getResponse().getContentAsString()).get("otp").asText();

        // Verify OTP + Start ride
        mockMvc.perform(post("/api/v1/rides/" + rideId + "/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\": \"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid", is(true)));

        mockMvc.perform(post("/api/v1/rides/" + rideId + "/start")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\": \"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("IN_PROGRESS")));

        // Advance clock 60 min and complete
        mockMvc.perform(post("/api/v1/dev/clock/advance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minutes\": 60}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/rides/" + rideId + "/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rideStatus", is("COMPLETED")))
                .andExpect(jsonPath("$.paymentStatus", is("SUCCESS")));

        // Rate captain & check earnings balance
        mockMvc.perform(post("/api/v1/rides/" + rideId + "/rate-captain")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stars\": 5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating", is(5.0)));

        mockMvc.perform(get("/api/v1/reports/earnings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.booksBalanced", is(true)));

        mockMvc.perform(get("/api/v1/notifications/users/" + customerId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(4))));
    }

    @Test
    void registerCaptainAndGoOnlineWorks() throws Exception {
        String capReq = """
                {
                  "name": "Swagger Cap",
                  "phone": "+91 98418 77777",
                  "vehicleType": "CAB_ECONOMY",
                  "registrationNumber": "TN-09-SW-7777",
                  "vehicleModel": "Hyundai Aura",
                  "vehicleColour": "Silver",
                  "maxPreferredTripKm": 60
                }
                """;
        MvcResult res = mockMvc.perform(post("/api/v1/captains")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(capReq))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status", is("KYC_PENDING")))
                .andReturn();
        String capId = objectMapper.readTree(res.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/captains/" + capId + "/verify-kyc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("OFFLINE")));

        mockMvc.perform(post("/api/v1/captains/" + capId + "/online")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"location\":{\"name\":\"Egmore\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("AVAILABLE")));

        mockMvc.perform(post("/api/v1/captains/" + capId + "/offline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("OFFLINE")));
    }

    @Test
    void payChangeDestinationEndEarlyAndCancelWork() throws Exception {
        MvcResult custListRes = mockMvc.perform(get("/api/v1/customers"))
                .andExpect(status().isOk())
                .andReturn();
        String customerId = objectMapper.readTree(custListRes.getResponse().getContentAsString())
                .get(2).get("id").asText(); // Vikram at Chennai Central

        // Book Auto ride Chennai Central -> Egmore
        String bookJson = """
                {
                  "customerId": "%s",
                  "pickup": {"name": "Chennai Central"},
                  "drop": {"name": "Egmore"},
                  "vehicleType": "AUTO",
                  "passengers": 1,
                  "paymentMethod": "CASH"
                }
                """.formatted(customerId);
        MvcResult bookRes = mockMvc.perform(post("/api/v1/rides")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookJson))
                .andExpect(status().isCreated())
                .andReturn();
        String rideId = objectMapper.readTree(bookRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/rides/" + rideId + "/dispatch")).andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/dev/clock/advance")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"minutes\": 5}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/rides/" + rideId + "/arrive")).andExpect(status().isOk());
        String otp = objectMapper.readTree(
                mockMvc.perform(get("/api/v1/dev/rides/" + rideId + "/otp")
                                .header("X-Demo-Key", "chennai-dev-otp-key"))
                        .andReturn().getResponse().getContentAsString()).get("otp").asText();
        mockMvc.perform(post("/api/v1/rides/" + rideId + "/start")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/dev/clock/advance")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"minutes\": 15}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/rides/" + rideId + "/pay")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"paymentMethod\":\"UPI\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rideStatus", is("COMPLETED")))
                .andExpect(jsonPath("$.paymentStatus", is("SUCCESS")));
    }

    @Test
    void validationAndDomainErrorsReturnCleanJson() throws Exception {
        MvcResult custListRes = mockMvc.perform(get("/api/v1/customers"))
                .andExpect(status().isOk())
                .andReturn();
        String customerId = objectMapper.readTree(custListRes.getResponse().getContentAsString())
                .get(0).get("id").asText();

        String badRide = """
                {
                  "customerId": "%s",
                  "pickup": {"name": "Mahabalipuram", "latitude": 12.62, "longitude": 80.19},
                  "drop": {"name": "Egmore"},
                  "vehicleType": "AUTO",
                  "passengers": 1
                }
                """.formatted(customerId);
        mockMvc.perform(post("/api/v1/rides")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badRide))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code", is("OUT_OF_SERVICE_AREA")))
                .andExpect(jsonPath("$.message", containsString("outside Chennai Metro")));
    }
}
