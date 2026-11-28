package com.example.shoppingcart.identity;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.function.RouterFunction;
import org.springframework.web.servlet.function.RouterFunctions;
import org.springframework.web.servlet.function.ServerResponse;

@SpringBootTest
@AutoConfigureMockMvc
@Import(IdentityApiIntegrationTest.AdminProbeConfiguration.class)
class IdentityApiIntegrationTest {
  private static final String PASSWORD = "test-password-for-integration";

  @Autowired private MockMvc mockMvc;
  @Autowired private UserRepository userRepository;

  @Test
  @Transactional
  void registrationStoresOnlyPasswordHashAndAssignsCustomerRole() throws Exception {
    String email = "customer-" + UUID.randomUUID() + "@example.test";
    CsrfSession csrf = fetchCsrf(null);

    mockMvc
        .perform(
            post("/api/auth/register")
                .session(csrf.session())
                .header(csrf.headerName(), csrf.token())
                .contentType("application/json")
                .content(registrationJson(email, PASSWORD)))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.email").value(email))
        .andExpect(jsonPath("$.roles").isArray())
        .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"))
        .andExpect(jsonPath("$.passwordHash").doesNotExist());

    UserEntity user =
        userRepository.findByNormalizedEmail(EmailAddress.normalize(email)).orElseThrow();
    assertNotEquals(PASSWORD, user.getPasswordHash());
    assertTrue(user.getPasswordHash().startsWith("{bcrypt}"));
  }

  @Test
  @Transactional
  void duplicateNormalizedEmailReturnsConflict() throws Exception {
    String email = "duplicate-" + UUID.randomUUID() + "@example.test";
    CsrfSession csrf = fetchCsrf(null);

    register(email, csrf);

    mockMvc
        .perform(
            post("/api/auth/register")
                .session(csrf.session())
                .header(csrf.headerName(), csrf.token())
                .contentType("application/json")
                .content(registrationJson(email.toUpperCase(), PASSWORD)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail").value("An account with that email already exists."));
  }

  @Test
  @Transactional
  void loginProfileUpdateAndLogoutUseSessionAndCsrfProtection() throws Exception {
    String email = "session-" + UUID.randomUUID() + "@example.test";
    CsrfSession initialCsrf = fetchCsrf(null);
    register(email, initialCsrf);
    String oldSessionId = initialCsrf.session().getId();

    MvcResult loginResult =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .session(initialCsrf.session())
                    .with(request -> {
                      request.setRequestedSessionId(oldSessionId);
                      request.setRequestedSessionIdFromCookie(true);
                      return request;
                    })
                    .header(initialCsrf.headerName(), initialCsrf.token())
                    .contentType("application/json")
                    .content(loginJson(email, PASSWORD)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.account.email").value(email))
            .andExpect(jsonPath("$.account.roles[0]").value("CUSTOMER"))
            .andReturn();

    MockHttpSession authenticatedSession =
        (MockHttpSession) loginResult.getRequest().getSession(false);
    assertNotEquals(oldSessionId, authenticatedSession.getId());

    mockMvc
        .perform(get("/api/users/me").session(authenticatedSession))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value(email));

    CsrfSession authenticatedCsrf = fetchCsrf(authenticatedSession);
    String updatedEmail = "updated-" + UUID.randomUUID() + "@example.test";
    mockMvc
        .perform(
            patch("/api/users/me")
                .session(authenticatedSession)
                .header(authenticatedCsrf.headerName(), authenticatedCsrf.token())
                .contentType("application/json")
                .content(profileJson(updatedEmail, "Updated Customer")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value(updatedEmail))
        .andExpect(jsonPath("$.fullName").value("Updated Customer"));

    mockMvc
        .perform(
            post("/api/auth/logout")
                .session(authenticatedSession)
                .header(authenticatedCsrf.headerName(), authenticatedCsrf.token()))
        .andExpect(status().isNoContent());

    mockMvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
  }

  @Test
  void loginFailureDoesNotRevealWhetherEmailExists() throws Exception {
    CsrfSession csrf = fetchCsrf(null);

    mockMvc
        .perform(
            post("/api/auth/login")
                .session(csrf.session())
                .header(csrf.headerName(), csrf.token())
                .contentType("application/json")
                .content(loginJson("missing-" + UUID.randomUUID() + "@example.test", PASSWORD)))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("Email or password is incorrect."));
  }

  @Test
  void stateChangingRequestRequiresCsrfToken() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType("application/json")
                .content(registrationJson("csrf-" + UUID.randomUUID() + "@example.test", PASSWORD)))
        .andExpect(status().isForbidden());
  }

  @Test
  void profileRequiresLoginAndAdminRoutesRequireAdminRole() throws Exception {
    mockMvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
    mockMvc.perform(get("/api/admin/authorization-check")).andExpect(status().isUnauthorized());

    mockMvc
        .perform(get("/api/admin/authorization-check").with(user("customer").roles("CUSTOMER")))
        .andExpect(status().isForbidden());

    mockMvc
        .perform(get("/api/admin/authorization-check").with(user("admin").roles("ADMIN")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.allowed").value(true));
  }

  private void register(String email, CsrfSession csrf) throws Exception {
    mockMvc
        .perform(
            post("/api/auth/register")
                .session(csrf.session())
                .header(csrf.headerName(), csrf.token())
                .contentType("application/json")
                .content(registrationJson(email, PASSWORD)))
        .andExpect(status().isCreated());
  }

  private CsrfSession fetchCsrf(MockHttpSession session) throws Exception {
    var request = get("/api/auth/csrf");
    if (session != null) {
      request.session(session);
    }
    MvcResult result = mockMvc.perform(request).andExpect(status().isOk()).andReturn();
    String responseBody = result.getResponse().getContentAsString();
    String token = JsonPath.read(responseBody, "$.token");
    String headerName = JsonPath.read(responseBody, "$.headerName");
    MockHttpSession csrfSession = (MockHttpSession) result.getRequest().getSession(false);
    return new CsrfSession(csrfSession, token, headerName);
  }

  private String registrationJson(String email, String password) {
    return "{\"email\":\""
        + email
        + "\",\"password\":\""
        + password
        + "\",\"fullName\":\"Test Customer\"}";
  }

  private String loginJson(String email, String password) {
    return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
  }

  private String profileJson(String email, String fullName) {
    return "{\"email\":\"" + email + "\",\"fullName\":\"" + fullName + "\"}";
  }

  private record CsrfSession(MockHttpSession session, String token, String headerName) {}

  @TestConfiguration(proxyBeanMethods = false)
  static class AdminProbeConfiguration {
    @Bean
    RouterFunction<ServerResponse> adminProbeRoute() {
      return RouterFunctions.route()
          .GET(
              "/api/admin/authorization-check",
              request -> ServerResponse.ok().body(Map.of("allowed", true)))
          .build();
    }
  }
}
