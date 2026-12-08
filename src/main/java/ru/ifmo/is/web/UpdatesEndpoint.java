package ru.ifmo.is.web;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.event.TransactionPhase;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;
import ru.ifmo.is.service.DataChanged;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@ApplicationScoped
@ServerEndpoint("/ws/updates")
public class UpdatesEndpoint {

    private static final Set<Session> SESSIONS = ConcurrentHashMap.newKeySet();

    @OnOpen
    public void onOpen(Session session) {
        SESSIONS.add(session);
    }

    @OnClose
    public void onClose(Session session) {
        SESSIONS.remove(session);
    }

    @OnError
    public void onError(Session session, Throwable error) {
        SESSIONS.remove(session);
    }

    public void onDataChanged(@Observes(during = TransactionPhase.AFTER_SUCCESS) DataChanged event) {
        broadcast(event.name());
    }

    private static void broadcast(String message) {
        for (Session session : SESSIONS) {
            synchronized (session) {
                if (!session.isOpen()) {
                    SESSIONS.remove(session);
                    continue;
                }
                try {
                    session.getBasicRemote().sendText(message);
                } catch (IOException e) {
                    SESSIONS.remove(session);
                }
            }
        }
    }
}
