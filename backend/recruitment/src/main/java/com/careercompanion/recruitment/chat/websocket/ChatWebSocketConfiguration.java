package com.careercompanion.recruitment.chat.websocket;

import com.careercompanion.framework.auth.AuthenticatedPrincipal;
import com.careercompanion.framework.auth.JwtTokenService;
import com.careercompanion.framework.auth.Permission;
import com.careercompanion.framework.auth.PermissionAuthorizer;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@Profile("identity")
@EnableWebSocketMessageBroker
public class ChatWebSocketConfiguration
        implements WebSocketMessageBrokerConfigurer {

    private static final String BEARER = "Bearer ";
    private final JwtTokenService tokens;
    private final PermissionAuthorizer permissions;

    public ChatWebSocketConfiguration(
            JwtTokenService tokens,
            PermissionAuthorizer permissions
    ) {
        this.tokens = tokens;
        this.permissions = permissions;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws/chat")
                .setAllowedOriginPatterns("http://127.0.0.1:*", "http://localhost:*");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.setApplicationDestinationPrefixes("/app");
        registry.enableSimpleBroker("/queue");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(
                        message,
                        StompHeaderAccessor.class
                );
                if (accessor == null) {
                    throw new IllegalArgumentException("WebSocket frame is invalid");
                }
                if (StompCommand.CONNECT.equals(accessor.getCommand())) {
                    String authorization = accessor.getFirstNativeHeader("Authorization");
                    if (authorization == null || !authorization.startsWith(BEARER)) {
                        throw new IllegalArgumentException("WebSocket authentication is required");
                    }
                    AuthenticatedPrincipal principal = tokens.parse(
                            authorization.substring(BEARER.length()).trim()
                    );
                    if (!permissions.permissionsFor(principal).contains(Permission.CHAT_USE)) {
                        throw new IllegalArgumentException("WebSocket chat permission is required");
                    }
                    accessor.setUser(new ChatSocketPrincipal(principal));
                }
                return message;
            }
        });
    }
}
