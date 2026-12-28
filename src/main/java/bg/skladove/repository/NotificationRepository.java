
package bg.skladove.repository;


import bg.skladove.model.Notification;

import bg.skladove.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    List<Notification> findByRecipientOrderByCreatedAtDesc(
            AppUser recipient);

    boolean existsByRecipientAndTypeAndMessage(
            AppUser recipient,
            Notification.Type type,
            String message);

    long countByRecipientAndReadFalse(AppUser recipient);
}
