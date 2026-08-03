package com.careercompanion.recruitment.chat.websocket;

import com.careercompanion.recruitment.chat.application.ChatService;
import com.careercompanion.recruitment.chat.application.ChatViews;
import com.careercompanion.recruitment.chat.web.ChatRequests;
import org.springframework.context.annotation.Profile;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
@Profile("identity")
public class ChatWebSocketController {

    private final ChatService service;
    private final SimpMessagingTemplate messaging;

    public ChatWebSocketController(
            ChatService service,
            SimpMessagingTemplate messaging
    ) {
        this.service = service;
        this.messaging = messaging;
    }

    @MessageMapping("/chat.send")
    public void send(ChatRequests.Send request, Principal socketPrincipal) {
        if (!(socketPrincipal instanceof ChatSocketPrincipal principal)) {
            throw new IllegalArgumentException("WebSocket principal is invalid");
        }
        ChatViews.Message saved = service.send(principal.authenticated(), request);
        messaging.convertAndSendToUser(
                ChatSocketPrincipal.key(principal.authenticated()),
                "/queue/chat",
                saved
        );
        messaging.convertAndSendToUser(
                saved.receiverType().name() + ":" + saved.receiverId(),
                "/queue/chat",
                saved
        );
    }
}
