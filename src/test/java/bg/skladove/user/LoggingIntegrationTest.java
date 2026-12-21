
package bg.skladove.user;

import bg.skladove.controller.UserProfileController;
import bg.skladove.enums.Role;
import bg.skladove.model.AppUser;
import bg.skladove.repository.AppUserRepository;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class LoggingIntegrationTest {

    @Autowired
    private UserProfileController profileController;

    @Autowired
    private AppUserRepository users;

    private AppUser agent;

    @BeforeEach
    void setUp() {
        agent = users.save(new AppUser(
                "logging-test-agent",
                "password",
                "Logging Test Agent",
                Role.AGENT
        ));
    }

    @Test
    void profileAccessProducesInfoLog() {
        List<LogEvent> events = captureLogs(() ->
                profileController.profile(
                        principal(agent.getUsername()),
                        new ExtendedModelMap()
                )
        );

        assertThat(events).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getMessage().getFormattedMessage())
                    .contains("Profile accessed by user 'logging-test-agent'");
        });
    }

    @Test
    void successfulProfileUpdateProducesInfoLog() {
        List<LogEvent> events = captureLogs(() ->
                profileController.updateProfile(
                        principal(agent.getUsername()),
                        "Updated Agent",
                        "logging-agent@example.com",
                        "0888123456",
                        new RedirectAttributesModelMap()
                )
        );

        assertThat(events).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getMessage().getFormattedMessage())
                    .contains("Profile successfully updated");
        });
    }

    @Test
    void invalidProfileUpdateProducesWarningLog() {
        List<LogEvent> events = captureLogs(() ->
                profileController.updateProfile(
                        principal(agent.getUsername()),
                        " ",
                        null,
                        null,
                        new RedirectAttributesModelMap()
                )
        );

        assertThat(events).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getMessage().getFormattedMessage())
                    .contains("empty full name");
        });
    }

    @Test
    void successfulHonorariumUpdateProducesInfoLog() {
        List<LogEvent> events = captureLogs(() ->
                profileController.updateAgentFee(
                        agent.getId(),
                        new BigDecimal("10"),
                        new RedirectAttributesModelMap()
                )
        );

        assertThat(events).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getMessage().getFormattedMessage())
                    .contains("Honorarium updated for agent 'logging-test-agent'");
        });
    }

    @Test
    void invalidHonorariumProducesWarningLog() {
        List<LogEvent> events = captureLogs(() ->
                profileController.updateAgentFee(
                        agent.getId(),
                        new BigDecimal("101"),
                        new RedirectAttributesModelMap()
                )
        );

        assertThat(events).anySatisfy(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getMessage().getFormattedMessage())
                    .contains("Invalid honorarium value");
        });
    }

    private Principal principal(String username) {
        return () -> username;
    }

    private List<LogEvent> captureLogs(Runnable action) {
        Logger logger = (Logger) LogManager.getLogger(
                UserProfileController.class
        );

        List<LogEvent> events = new ArrayList<>();

        AbstractAppender appender = new AbstractAppender(
                "test-appender-" + System.nanoTime(),
                null,
                null,
                true,
                Property.EMPTY_ARRAY
        ) {
            @Override
            public void append(LogEvent event) {
                events.add(event.toImmutable());
            }
        };

        appender.start();
        logger.addAppender(appender);

        try {
            action.run();
        } finally {
            logger.removeAppender(appender);
            appender.stop();
        }

        return events;
    }
}
