/* (C) 2026 
bidder.app */
package com.bidder.notification_service.services;

import com.bidder.notification_service.repositories.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import models.dtos.request.NotifyRequest;
import models.dtos.response.SendNotificationResponse;
import models.entities.Notification;

@Slf4j
@RequiredArgsConstructor
public abstract class Notifier {

	protected final NotificationRepository notificationRepository;

	public abstract SendNotificationResponse notify(NotifyRequest request, String value);

	protected void logNotification(Notification notification) {
		notificationRepository.save(notification);
		log.info("{} Notification logged for recipient {}", notification.getContactType(),
				notification.getRecipientId());
	}
}
