
package bg.skladove.config;

import org.springframework.mock.web.MockHttpServletRequest;
import static org.assertj.core.api.Assertions.assertThat;
import org.springframework.http.MediaType;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import bg.skladove.model.AppUser;
import bg.skladove.repository.AppUserRepository;
import bg.skladove.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AppUserRepository users;

    @BeforeEach
    void setUp() {
        users.findByUsername("security-admin").ifPresent(users::delete);
        users.findByUsername("security-agent").ifPresent(users::delete);
        users.findByUsername("security-owner").ifPresent(users::delete);

        users.save(new AppUser(
                "security-admin",
                encoder.encode("password123"),
                "Security Admin",
                Role.ADMIN
        ));

        users.save(new AppUser(
                "security-agent",
                encoder.encode("password123"),
                "Security Agent",
                Role.AGENT
        ));

        users.save(new AppUser(
                "security-owner",
                encoder.encode("password123"),
                "Security Owner",
                Role.OWNER
        ));
    }

    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder encoder;

    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder() {
        return encoder;
    }

    @Test
    void adminPageIsNotTreatedAsApiRequest() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/admin");

        assertThat(SecurityConfig.isApiRequest(request)).isFalse();
    }



    @Test
    void unauthenticatedUserIsRedirectedToLogin() throws Exception {
        mvc.perform(get("/admin").accept(MediaType.TEXT_HTML))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("http://localhost/login"));
    }

    @Test
    @WithMockUser(username = "security-admin", roles = "ADMIN")
    void adminCanAccessAdminPage() throws Exception {
        mvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dashboard"));
    }

    @Test
    @WithMockUser(username = "security-agent", roles = "AGENT")
    void agentCannotAccessAdminPage() throws Exception {
        mvc.perform(get("/admin"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "security-owner", roles = "OWNER")
    void ownerCannotAccessAgentPages() throws Exception {
        mvc.perform(get("/agent/report"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "security-agent", roles = "AGENT")
    void agentCanAccessAgentPages() throws Exception {
        mvc.perform(get("/agent/report"))
                .andExpect(status().isOk())
                .andExpect(view().name("agent/report"));
    }

    @Test
    @WithMockUser(username = "security-owner", roles = "OWNER")
    void ownerCanAccessOwnerPages() throws Exception {
        mvc.perform(get("/owner/warehouses"))
                .andExpect(status().isOk())
                .andExpect(view().name("owner/warehouses/list"));
    }

    @Test
    void adminCanLogInWithCorrectCredentials() throws Exception {
        mvc.perform(formLogin("/login")
                        .user("security-admin")
                        .password("password123"))
                .andExpect(authenticated()
                        .withUsername("security-admin")
                        .withRoles("ADMIN"));
    }

    @Test
    void adminCannotLogInWithWrongPassword() throws Exception {
        mvc.perform(formLogin("/login")
                        .user("security-admin")
                        .password("wrong-password"))
                .andExpect(unauthenticated());
    }
}
