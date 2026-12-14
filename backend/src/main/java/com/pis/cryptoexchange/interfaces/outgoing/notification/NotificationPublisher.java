package com.pis.cryptoexchange.interfaces.outgoing.notification;

import com.pis.cryptoexchange.domain.notification.UserNotification;

public interface NotificationPublisher {

	void publish(long userId, UserNotification notification);
}
