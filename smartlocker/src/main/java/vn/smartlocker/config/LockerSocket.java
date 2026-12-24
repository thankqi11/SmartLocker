package vn.smartlocker.config;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Configuration(proxyBeanMethods = false)
@EnableWebSocket
public class LockerSocket extends TextWebSocketHandler implements WebSocketConfigurer {
    public record Change(Integer openedLocker) {
        public Change() { this(null); }
    }
    private final Set<WebSocketSession> clients = ConcurrentHashMap.newKeySet();

    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(this, "/live");
    }

    @Override public void afterConnectionEstablished(WebSocketSession session) {
        clients.add(session);
    }

    @Override public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        clients.remove(session);
    }

    // Only a refresh signal or a door number. Never send customer or credential data.
    @TransactionalEventListener(fallbackExecution = true)
    public void broadcast(Change change) {
        TextMessage message = new TextMessage(change.openedLocker() == null
                ? "refresh" : "opened:" + change.openedLocker());
        for (WebSocketSession client : clients) {
            try {
                synchronized (client) {
                    if (client.isOpen()) client.sendMessage(message);
                }
            } catch (IOException | IllegalStateException disconnected) {
                clients.remove(client);
            }
        }
    }
}
