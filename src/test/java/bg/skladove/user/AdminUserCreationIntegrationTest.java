
package bg.skladove.user;

import bg.skladove.enums.Role;
import bg.skladove.model.AppUser;
import bg.skladove.repository.AppUserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdminUserCreationIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AppUserRepository users;

    @BeforeEach
    void cleanUp() {
        users.findByUsername("new-owner").ifPresent(users::delete);
        users.findByUsername("new-agent").ifPresent(users::delete);
        users.findByUsername("existing-user").ifPresent(users::delete);
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminCanCreateOwner() throws Exception {

        mvc.perform(post("/admin/users/owner")
                        .with(csrf())
                        .param("username", "new-owner")
                        .param("password", "password123")
                        .param("fullName", "New Owner")
                        .param("email", "owner-test@example.com")
                        .param("phone", "0888111111"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"))
                .andExpect(flash().attributeExists("successMessage"));

        AppUser owner = users.findByUsername("new-owner").orElseThrow();

        assertThat(owner.getRole()).isEqualTo(Role.OWNER);
        assertThat(owner.getPassword()).isNotEqualTo("password123");
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminCanCreateAgent() throws Exception {

        mvc.perform(post("/admin/users/agent")
                        .with(csrf())
                        .param("username", "new-agent")
                        .param("password", "password123")
                        .param("fullName", "New Agent")
                        .param("email", "agent-test@example.com")
                        .param("phone", "0888222222"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"))
                .andExpect(flash().attributeExists("successMessage"));

        AppUser agent = users.findByUsername("new-agent").orElseThrow();

        assertThat(agent.getRole()).isEqualTo(Role.AGENT);
        assertThat(agent.getPassword()).isNotEqualTo("password123");
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void duplicateUsernameIsRejected() throws Exception {

        users.save(new AppUser(
                "existing-user",
                "encoded-password",
                "Existing User",
                Role.OWNER
        ));

        mvc.perform(post("/admin/users/agent")
                        .with(csrf())
                        .param("username", "existing-user")
                        .param("password", "password123")
                        .param("fullName", "Duplicate User"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));

        assertThat(users.findAll().stream()
                .filter(u -> u.getUsername().equals("existing-user")))
                .hasSize(1);
    }

    @Test
    @WithMockUser(username = "agent", roles = "AGENT")
    void agentCannotCreateOwner() throws Exception {

        mvc.perform(post("/admin/users/owner")
                        .with(csrf())
                        .param("username", "unauthorized-owner")
                        .param("password", "password123")
                        .param("fullName", "Unauthorized Owner"))
                .andExpect(status().isForbidden());

        assertThat(users.findByUsername("unauthorized-owner")).isEmpty();
    }
}
