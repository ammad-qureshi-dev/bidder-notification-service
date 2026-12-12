/* (C) 2026 
bidder.app */
package com.bidder.notification_service.services;

import java.io.IOException;
import java.io.StringWriter;
import java.util.Map;

import com.bidder.notification_service.config.NotificationConfig;
import com.bidder.notification_service.mappers.NotificationMapper;
import com.bidder.notification_service.repositories.NotificationRepository;
import com.resend.Resend;
import com.resend.core.exception.ResendException;
import com.resend.services.emails.model.CreateEmailOptions;
import com.resend.services.emails.model.CreateEmailResponse;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import lombok.extern.slf4j.Slf4j;
import models.ContactType;
import models.NotificationStatus;
import models.dtos.request.NotifyRequest;
import models.dtos.response.SendNotificationResponse;
import models.entities.Notification;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
public class EmailServiceV2 extends Notifier {

	private final String emailFrom;
	private final int maxRetryCount;
	private final Configuration freeMarkerConfig;
	private final Resend resendProvider;

	// TemplateName paths already start with "/"
	private static final String EMAIL_TEMPLATE_PREFIX = "email";
	private static final String DATA_MODEL_NAME = "data";

	public EmailServiceV2(NotificationRepository notificationRepository, Configuration freeMarkerConfig,
			@Value("${email.api-key}") String apiKey, @Value("${email.from}") String emailFrom,
			@Value("${retry-limit}") int maxRetryCount) {
		super(notificationRepository);
		this.freeMarkerConfig = freeMarkerConfig;
		this.emailFrom = emailFrom;
		this.maxRetryCount = maxRetryCount;
		this.resendProvider = new Resend(apiKey);
	}

	@Override
	public SendNotificationResponse notify(NotifyRequest request, String emailTo) {
		if (!StringUtils.hasLength(emailTo)) {
			throw new IllegalStateException("Email cannot be sent, no email provided");
		}

		var notification = NotificationMapper.requestToEntity(request, ContactType.EMAIL, emailTo);

		String html;
		try {
			html = renderHtml(request);
		} catch (IOException | TemplateException e) {
			// Template errors are deterministic: retrying will not help
			log.error("Failed to render email template {} for recipient {}", request.template(), request.recipientId(),
					e);
			return markFailed(notification, request);
		}

		for (int attempt = 1; attempt <= maxRetryCount; attempt++) {
			try {
				sendEmail(request, emailTo, html);

				notification.setStatus(NotificationStatus.SENT);
				logNotification(notification);

				return new SendNotificationResponse(NotificationStatus.SENT, ContactType.EMAIL, request.recipientId());
			} catch (ResendException e) {
				log.error("Failed to send email on try #{} of {}", attempt, maxRetryCount, e);
			}
		}

		log.error("Failed to send email to recipient {}, retries exceeded", request.recipientId());
		return markFailed(notification, request);
	}

	private SendNotificationResponse markFailed(Notification notification, NotifyRequest request) {
		notification.setStatus(NotificationStatus.FAILED_TO_SEND);
		logNotification(notification);
		return new SendNotificationResponse(NotificationStatus.FAILED_TO_SEND, ContactType.EMAIL,
				request.recipientId());
	}

	private void sendEmail(NotifyRequest request, String emailTo, String html) throws ResendException {
		var params = CreateEmailOptions.builder().from(emailFrom).to(emailTo)
				.subject(NotificationConfig.getConfiguredSubject(request.template()).getSubject()).html(html).build();

		CreateEmailResponse response = resendProvider.emails().send(params);
		log.info("Email sent to {} (resendId = {})", request.recipientId(), response.getId());
	}

	private String renderHtml(NotifyRequest request) throws IOException, TemplateException {
		Template template = freeMarkerConfig.getTemplate(EMAIL_TEMPLATE_PREFIX + request.template().getPath());
		StringWriter writer = new StringWriter();
		var data = request.templateData() != null ? request.templateData() : Map.of();
		template.process(Map.of(DATA_MODEL_NAME, data), writer);
		return writer.toString();
	}
}
