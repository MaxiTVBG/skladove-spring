
package bg.skladove.notification;

import bg.skladove.service.NotificationService;

import bg.skladove.model.Notification;
import bg.skladove.repository.NotificationRepository;

import bg.skladove.model.AppUser;
import bg.skladove.repository.AppUserRepository;
import bg.skladove.enums.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class NotificationServiceTest {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationRepository notifications;

    @Autowired
    private AppUserRepository users;

    private AppUser firstUser;
    private AppUser secondUser;

    @BeforeEach
    void setUp() {
        firstUser = users.save(new AppUser(
                "notification-user-1",
                "password",
                "Notification User One",
                Role.AGENT
        ));

        secondUser = users.save(new AppUser(
                "notification-user-2",
                "password",
                "Notification User Two",
                Role.OWNER
        ));
    }

    @Test
    void createNotificationSuccessfully() {
        notificationService.createNotification(
                firstUser,
                Notification.Type.NEW_RENTAL_REQUEST,
                "A new rental request was created."
        );

        List<Notification> result =
                notificationService.getNotifications(firstUser.getUsername());

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getType())
                .isEqualTo(Notification.Type.NEW_RENTAL_REQUEST);
        assertThat(result.get(0).getMessage())
                .isEqualTo("A new rental request was created.");
        assertThat(result.get(0).isRead()).isFalse();
        assertThat(result.get(0).getCreatedAt()).isNotNull();
    }

    @Test
    void notificationWithNullRecipientIsRejected() {
        assertThatThrownBy(() ->
                notificationService.createNotification(
                        null,
                        Notification.Type.NEW_RENTAL_REQUEST,
                        "Test message"
                ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Невалидни данни за известие.");
    }

    @Test
    void notificationWithNullTypeIsRejected() {
        assertThatThrownBy(() ->
                notificationService.createNotification(
                        firstUser,
                        null,
                        "Test message"
                ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Невалидни данни за известие.");
    }

    @Test
    void notificationWithNullMessageIsRejected() {
        assertThatThrownBy(() ->
                notificationService.createNotification(
                        firstUser,
                        Notification.Type.NEW_RENTAL_REQUEST,
                        null
                ))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void notificationWithBlankMessageIsRejected() {
        assertThatThrownBy(() ->
                notificationService.createNotification(
                        firstUser,
                        Notification.Type.NEW_RENTAL_REQUEST,
                        "   "
                ))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void usersOnlyReceiveTheirOwnNotifications() {
        notificationService.createNotification(
                firstUser,
                Notification.Type.NEW_RENTAL_REQUEST,
                "First user's notification"
        );

        notificationService.createNotification(
                secondUser,
                Notification.Type.WAREHOUSE_RENTED,
                "Second user's notification"
        );

        List<Notification> firstResults =
                notificationService.getNotifications(firstUser.getUsername());

        List<Notification> secondResults =
                notificationService.getNotifications(secondUser.getUsername());

        assertThat(firstResults).hasSize(1);
        assertThat(firstResults.get(0).getMessage())
                .isEqualTo("First user's notification");

        assertThat(secondResults).hasSize(1);
        assertThat(secondResults.get(0).getMessage())
                .isEqualTo("Second user's notification");
    }

    @Test
    void userCanMarkOwnNotificationAsRead() {
        notificationService.createNotification(
                firstUser,
                Notification.Type.CONTRACT_EXPIRING,
                "Contract is expiring."
        );

        Notification notification =
                notificationService.getNotifications(firstUser.getUsername())
                        .get(0);

        notificationService.markAsRead(
                notification.getId(),
                firstUser.getUsername()
        );

        Notification updated =
                notifications.findById(notification.getId()).orElseThrow();

        assertThat(updated.isRead()).isTrue();
    }

    @Test
    void userCannotMarkAnotherUsersNotificationAsRead() {
        notificationService.createNotification(
                firstUser,
                Notification.Type.NEW_RENTAL_REQUEST,
                "Private notification"
        );

        Notification notification =
                notificationService.getNotifications(firstUser.getUsername())
                        .get(0);

        assertThatThrownBy(() ->
                notificationService.markAsRead(
                        notification.getId(),
                        secondUser.getUsername()
                ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Нямате право да променяте това известие.");

        Notification unchanged =
                notifications.findById(notification.getId()).orElseThrow();

        assertThat(unchanged.isRead()).isFalse();
    }

    @Test
    void nonexistentNotificationIsRejected() {
        assertThatThrownBy(() ->
                notificationService.markAsRead(999999L, firstUser.getUsername()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Известието не е намерено.");
    }

    @Test
    void unreadCountDecreasesAfterNotificationIsRead() {
        notificationService.createNotification(
                firstUser,
                Notification.Type.NEW_RENTAL_REQUEST,
                "First notification"
        );

        notificationService.createNotification(
                firstUser,
                Notification.Type.CONTRACT_EXPIRING,
                "Second notification"
        );

        assertThat(notificationService.getUnreadCount(firstUser.getUsername()))
                .isEqualTo(2);

        Notification firstNotification =
                notificationService.getNotifications(firstUser.getUsername())
                        .get(0);

        notificationService.markAsRead(
                firstNotification.getId(),
                firstUser.getUsername()
        );

        assertThat(notificationService.getUnreadCount(firstUser.getUsername()))
                .isEqualTo(1);
    }

    @Test
    void unknownUsernameIsRejected() {
        assertThatThrownBy(() ->
                notificationService.getNotifications("missing-user"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Потребителят не е намерен.");
    }
}
