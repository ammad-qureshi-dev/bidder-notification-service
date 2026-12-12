/* (C) 2026 
bidder.app */
package com.bidder.notification_service.services;

import com.bidder.notification_service.repositories.NotificationRepository;
import jakarta.validation.Valid;
import models.dtos.request.NotifyRequest;
import models.dtos.response.SendNotificationResponse;
import org.springframework.stereotype.Service;

@Service
public class MobileService extends Notifier {

	public MobileService(NotificationRepository notificationRepository) {
		super(notificationRepository);
	}

	@Override
	public SendNotificationResponse notify(@Valid NotifyRequest request, String value) {
		throw new RuntimeException("Not yet implemented");
	}
}
