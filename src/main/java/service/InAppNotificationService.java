package service;

import data.NotificationRepository;
import model.Notification;
import model.User;

import java.time.LocalDateTime;
import java.util.ArrayList;

public class InAppNotificationService {

    private final NotificationRepository notifications;

    public InAppNotificationService(NotificationRepository notifications) {
        this.notifications = notifications;
    }

    public Notification build(User user, String message) {
        return new Notification(user, message, LocalDateTime.now().withNano(0));
    }

    public NotificationRepository getRepository() {
        return notifications;
    }

    public void notify(User user, String message) {
        notifications.add(build(user, message));
    }

    public ArrayList<Notification> getInbox(User user) {
        return notifications.findByRecipient(user);
    }
}
