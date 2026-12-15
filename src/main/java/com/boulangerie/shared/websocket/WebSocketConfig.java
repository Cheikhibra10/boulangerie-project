package com.boulangerie.shared.websocket;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthChannelInterceptor authInterceptor;

    /** Same allow-list as REST CORS; when unset, keep the previous permissive behaviour (a JWT is still required on CONNECT). */
    @Value("${boulangerie.cors.allowed-origins:}")
    private String[] allowedOrigins;

    @Value("${boulangerie.websocket.broker-relay.enabled:false}")
    private boolean brokerRelayEnabled;

    @Value("${boulangerie.websocket.broker-relay.host:localhost}")
    private String brokerRelayHost;

    @Value("${boulangerie.websocket.broker-relay.port:61613}")
    private int brokerRelayPort;

    @Value("${boulangerie.websocket.broker-relay.client-login:guest}")
    private String brokerRelayClientLogin;

    @Value("${boulangerie.websocket.broker-relay.client-passcode:guest}")
    private String brokerRelayClientPasscode;

    private String[] origins() {
        String[] configured = java.util.Arrays.stream(allowedOrigins == null ? new String[0] : allowedOrigins)
                .map(String::trim).filter(o -> !o.isEmpty()).toArray(String[]::new);
        return configured.length == 0 ? new String[] {"*"} : configured;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(origins())
                .withSockJS();

        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns(origins());
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        if (brokerRelayEnabled) {
            registry.enableStompBrokerRelay("/topic")
                    .setRelayHost(brokerRelayHost)
                    .setRelayPort(brokerRelayPort)
                    .setClientLogin(brokerRelayClientLogin)
                    .setClientPasscode(brokerRelayClientPasscode)
                    .setSystemLogin(brokerRelayClientLogin)
                    .setSystemPasscode(brokerRelayClientPasscode);
        } else {
            registry.enableSimpleBroker("/topic");
        }
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }
}