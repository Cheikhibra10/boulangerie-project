package com.boulangerie.notifications;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/** Branche le contrôle des abonnements sur le canal entrant ; s'ajoute à la configuration du module shared. */
@Configuration
@RequiredArgsConstructor
class NotificationWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final NotificationSubscriptionInterceptor subscriptionInterceptor;

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(subscriptionInterceptor);
    }
}
