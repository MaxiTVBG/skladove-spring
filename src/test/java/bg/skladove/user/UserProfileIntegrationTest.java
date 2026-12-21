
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

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UserProfileIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AppUserRepository users;

    private AppUser agent;
    private AppUser admin;
    private AppUser otherUser;

    @BeforeEach
    void setUp() {
        agent = users.save(new AppUser(
                "test-agent", "password", "Test Agent", Role.AGENT));

        admin = users.save(new AppUser(
                "test-admin", "password", "Test Admin", Role.ADMIN));

        otherUser = users.save(new AppUser(
                "other-user", "password", "Other User", Role.OWNER));

        agent.setEmail("agent@example.com");
        users.save(agent);

        otherUser.setEmail("other@example.com");
        users.save(otherUser);
    }

    @Test
    @WithMockUser(username = "test-agent", roles = "AGENT")
    void agentCanViewOwnProfile() throws Exception {
        mvc.perform(get("/profile"))
                .andExpect(status().isOk())
                .andExpect(view().name("user/profile"))
                .andExpect(model().attributeExists("user"));
    }

    @Test
    @WithMockUser(username = "test-agent", roles = "AGENT")
    void agentCanUpdateOwnProfile() throws Exception {
        mvc.perform(post("/profile")
                        .with(csrf())
                        .param("fullName", "Updated Agent")
                        .param("email", "updated@example.com")
                        .param("phone", "0888123456"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"))
                .andExpect(flash().attributeExists("successMessage"));

        AppUser updated = users.findByUsername("test-agent").orElseThrow();

        assertThat(updated.getFullName()).isEqualTo("Updated Agent");
        assertThat(updated.getEmail()).isEqualTo("updated@example.com");
        assertThat(updated.getPhone()).isEqualTo("0888123456");
    }

    @Test
    @WithMockUser(username = "test-agent", roles = "AGENT")
    void profileUpdateRejectsBlankFullName() throws Exception {
        mvc.perform(post("/profile")
                        .with(csrf())
                        .param("fullName", "   "))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));

        AppUser unchanged = users.findByUsername("test-agent").orElseThrow();

        assertThat(unchanged.getFullName()).isEqualTo("Test Agent");
    }

    @Test
    @WithMockUser(username = "test-agent", roles = "AGENT")
    void profileUpdateRejectsEmailUsedByAnotherUser() throws Exception {
        mvc.perform(post("/profile")
                        .with(csrf())
                        .param("fullName", "Test Agent")
                        .param("email", "other@example.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));

        AppUser unchanged = users.findByUsername("test-agent").orElseThrow();

        assertThat(unchanged.getEmail()).isEqualTo("agent@example.com");
    }

    @Test
    @WithMockUser(username = "test-admin", roles = "ADMIN")
    void adminCanSetAgentHonorariumToZero() throws Exception {
        mvc.perform(post("/admin/users/" + agent.getId() + "/fee")
                        .with(csrf())
                        .param("fee", "0"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"))
                .andExpect(flash().attributeExists("successMessage"));

        assertThat(users.findById(agent.getId()).orElseThrow().getFee())
                .isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @WithMockUser(username = "test-admin", roles = "ADMIN")
    void adminCanSetAgentHonorariumToOneHundred() throws Exception {
        mvc.perform(post("/admin/users/" + agent.getId() + "/fee")
                        .with(csrf())
                        .param("fee", "100"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        assertThat(users.findById(agent.getId()).orElseThrow().getFee())
                .isEqualByComparingTo("100");
    }

    @Test
    @WithMockUser(username = "test-admin", roles = "ADMIN")
    void adminCannotSetHonorariumAboveOneHundred() throws Exception {
        mvc.perform(post("/admin/users/" + agent.getId() + "/fee")
                        .with(csrf())
                        .param("fee", "101"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));

        assertThat(users.findById(agent.getId()).orElseThrow().getFee())
                .isNull();
    }

    @Test
    @WithMockUser(username = "test-admin", roles = "ADMIN")
    void adminCannotSetNegativeHonorarium() throws Exception {
        mvc.perform(post("/admin/users/" + agent.getId() + "/fee")
                        .with(csrf())
                        .param("fee", "-5"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));

        assertThat(users.findById(agent.getId()).orElseThrow().getFee())
                .isNull();
    }

    @Test
    @WithMockUser(username = "test-admin", roles = "ADMIN")
    void adminCannotSetHonorariumForOwner() throws Exception {
        mvc.perform(post("/admin/users/" + otherUser.getId() + "/fee")
                        .with(csrf())
                        .param("fee", "10"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));

        assertThat(users.findById(otherUser.getId()).orElseThrow().getFee())
                .isNull();
    }
}
