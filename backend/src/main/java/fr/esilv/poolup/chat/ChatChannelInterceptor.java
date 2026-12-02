package fr.esilv.poolup.chat;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import fr.esilv.poolup.common.ApiException;
import fr.esilv.poolup.users.UserRepository;
import fr.esilv.poolup.users.UserStatus;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class ChatChannelInterceptor implements ChannelInterceptor {

    private static final Pattern SUBSCRIPTION = Pattern.compile("/topic/trips/([0-9]+)");
    private static final Pattern SEND = Pattern.compile("/app/chat/([0-9]+)");

    private final JwtDecoder jwtDecoder;
    private final MessageService messageService;
    private final UserRepository userRepository;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor headers = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (headers == null || headers.getCommand() == null) {
            return message;
        }

        switch (headers.getCommand()) {
            case CONNECT, STOMP -> authenticate(headers);
            case SUBSCRIBE -> authorize(headers, SUBSCRIPTION);
            case SEND -> authorize(headers, SEND);
            default -> { }
        }
        return message;
    }

    private void authenticate(StompHeaderAccessor headers) {
        String authorization = headers.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
        headers.removeNativeHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            throw new MessagingException("Jeton STOMP requis.");
        }
        try {
            headers.setUser(new JwtAuthenticationToken(jwtDecoder.decode(authorization.substring(7)), List.of()));
        } catch (JwtException | IllegalArgumentException ex) {
            throw new MessagingException("Jeton STOMP invalide ou compte inactif.", ex);
        }
    }

    private void authorize(StompHeaderAccessor headers, Pattern destinationPattern) {
        Long userId = ChatWebSocketController.requireUserId(headers.getUser());
        // The token was checked at CONNECT, but the account may have been suspended since:
        // every SUBSCRIBE and SEND re-reads its status (one primary-key lookup).
        if (!userRepository.existsByIdAndStatus(userId, UserStatus.ACTIVE)) {
            throw new MessagingException("Compte suspendu : action refusée.");
        }
        String destination = headers.getDestination();
        Matcher matcher = destinationPattern.matcher(destination == null ? "" : destination);
        if (!matcher.matches()) {
            throw new MessagingException("Destination STOMP interdite.");
        }

        try {
            messageService.checkTripChatAccess(Long.valueOf(matcher.group(1)), userId);
        } catch (NumberFormatException ex) {
            throw new MessagingException("Identifiant de trajet invalide.", ex);
        } catch (ApiException ex) {
            throw new MessagingException(ex.getMessage(), ex);
        }
    }
}
