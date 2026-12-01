package fr.esilv.poolup.chat;

import java.security.Principal;

import jakarta.validation.Valid;

import org.springframework.messaging.MessagingException;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Controller;

import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
public class ChatWebSocketController {

    private final MessageService messageService;

    @MessageMapping("/chat/{tripId}")
    @SendTo("/topic/trips/{tripId}")
    public MessageResponse send(@DestinationVariable Long tripId, Principal principal,
            @Valid @Payload MessageRequest request) {
        Long userId = requireUserId(principal);
        return messageService.sendMessage(tripId, userId, request.content());
    }

    static Long requireUserId(Principal principal) {
        if (!(principal instanceof JwtAuthenticationToken token) || !token.isAuthenticated()) {
            throw new MessagingException("Authentification STOMP requise.");
        }
        try {
            return Long.valueOf(token.getToken().getSubject());
        } catch (NumberFormatException ex) {
            throw new MessagingException("Identité STOMP invalide.", ex);
        }
    }
}
