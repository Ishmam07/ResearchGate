package com.researchconnect.configs;

import com.researchconnect.security.DirectMessagingInboundChannelInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.Arrays;

@Configuration
@EnableWebSocketMessageBroker
public class DirectMessagingWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final DirectMessagingInboundChannelInterceptor inboundInterceptor;
    private final TaskScheduler heartbeatScheduler;
    private final String[] allowedOriginPatterns;

    public DirectMessagingWebSocketConfig(
            DirectMessagingInboundChannelInterceptor inboundInterceptor,
            @Qualifier("directMessagingHeartbeatScheduler") TaskScheduler heartbeatScheduler,
            @Value("${researchconnect.websocket.allowed-origin-patterns:http://localhost:5173,http://127.0.0.1:5173}")
            String allowedOriginPatterns
    ) {
        this.inboundInterceptor = inboundInterceptor;
        this.heartbeatScheduler = heartbeatScheduler;
        this.allowedOriginPatterns = Arrays.stream(allowedOriginPatterns.split(","))
                .map(String::trim).filter(value -> !value.isBlank()).toArray(String[]::new);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/queue")
                .setHeartbeatValue(new long[]{10000, 10000})
                .setTaskScheduler(heartbeatScheduler);
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
        registry.setPreservePublishOrder(true);
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns(allowedOriginPatterns);
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(inboundInterceptor);
    }
}
