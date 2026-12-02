package fr.esilv.poolup.chat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;
import org.springframework.messaging.support.MessageBuilder;

import fr.esilv.poolup.TestcontainersConfiguration;
import fr.esilv.poolup.TripTestData;
import fr.esilv.poolup.TripTestData.Member;
import fr.esilv.poolup.admin.AdminService;
import fr.esilv.poolup.auth.JwtService;
import fr.esilv.poolup.trips.TripStatus;
import fr.esilv.poolup.users.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
class ChatWebSocketIntegrationTests {

    @LocalServerPort
    private int port;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private UserRepository users;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private SimpleBrokerMessageHandler broker;
    @Autowired
    private AdminService adminService;

    private TripTestData data;

    @BeforeEach
    void setUp() {
        data = new TripTestData(jdbc, users, jwtService);
    }

    @Test
    void rejectsConnectWithoutToken() throws Exception {
        // Arrange
        try (StompSocket socket = openSocket()) {
            // Act
            socket.send("CONNECT\naccept-version:1.2\nhost:localhost\n\n");
            // Assert
            assertThat(socket.receive()).startsWith("ERROR\n").contains("Jeton STOMP requis");
        }
    }

    @Test
    void rejectsInvalidToken() throws Exception {
        // Arrange
        try (StompSocket socket = openSocket()) {
            // Act
            socket.connect("Bearer invalid");
            // Assert
            assertThat(socket.receive()).startsWith("ERROR\n").contains("Jeton STOMP invalide");
        }
    }

    @Test
    void rejectsTokenIssuedBeforeSuspension() throws Exception {
        // Arrange
        Member suspended = data.member();
        jdbc.update("UPDATE users SET status = 'SUSPENDED' WHERE id = ?", suspended.id());
        try (StompSocket socket = openSocket()) {
            // Act
            socket.connect(suspended.authorization());
            // Assert
            assertThat(socket.receive()).startsWith("ERROR\n").contains("compte inactif");
        }
    }

    @Test
    void rejectsSubscriptionByNonParticipant() throws Exception {
        // Arrange
        long tripId = data.trip(data.member(), TripStatus.OPEN);
        try (StompSocket socket = openSocket()) {
            socket.connect(data.member().authorization());
            assertThat(socket.receive()).startsWith("CONNECTED\n");
            // Act
            socket.subscribe(tripId);
            // Assert
            assertThat(socket.receive()).startsWith("ERROR\n").contains("accès à cette discussion");
        }
    }

    @Test
    void rejectsSendingByNonParticipant() throws Exception {
        // Arrange
        long tripId = data.trip(data.member(), TripStatus.OPEN);
        try (StompSocket socket = openSocket()) {
            socket.connect(data.member().authorization());
            assertThat(socket.receive()).startsWith("CONNECTED\n");
            // Act
            socket.sendMessage(tripId);
            // Assert
            assertThat(socket.receive()).startsWith("ERROR\n").contains("accès à cette discussion");
        }
    }

    @Test
    void confirmedPassengerReceivesTripMessage() throws Exception {
        // Arrange
        Member passenger = data.member();
        long tripId = data.trip(data.member(), TripStatus.OPEN);
        data.confirm(tripId, passenger);
        try (StompSocket socket = openSocket()) {
            socket.connect(passenger.authorization());
            assertThat(socket.receive()).startsWith("CONNECTED\n");
            socket.subscribe(tripId);
            awaitSubscriptions(tripId, 1);
            // Act
            socket.sendMessage(tripId);
            // Assert
            assertThat(socket.receive()).startsWith("MESSAGE\n")
                    .contains("destination:/topic/trips/" + tripId + "\n", "\"content\":\"Bonjour\"");
        }
    }

    @Test
    void suspendedAccountCannotSendOnAnAlreadyOpenDiscussion() throws Exception {
        // Arrange
        Member driver = data.member();
        Member passenger = data.member();
        long tripId = data.trip(driver, TripStatus.OPEN);
        data.confirm(tripId, passenger);
        try (StompSocket driverSocket = openSocket(); StompSocket passengerSocket = openSocket()) {
            driverSocket.connect(driver.authorization());
            assertThat(driverSocket.receive()).startsWith("CONNECTED\n");
            driverSocket.subscribe(tripId);
            passengerSocket.connect(passenger.authorization());
            assertThat(passengerSocket.receive()).startsWith("CONNECTED\n");
            passengerSocket.subscribe(tripId);
            awaitSubscriptions(tripId, 2);

            adminService.suspend(passenger.id());
            // Act
            passengerSocket.sendMessage(tripId);

            // Assert
            assertThat(passengerSocket.receive()).startsWith("ERROR\n").contains("Compte suspendu");
            assertThat(driverSocket.poll(Duration.ofSeconds(1))).as("message diffusé au conducteur").isNull();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM messages WHERE trip_id = ?", Integer.class, tripId))
                    .isZero();
        }
    }

    @Test
    void suspendedAccountCannotSubscribeWithAnOpenConnection() throws Exception {
        // Arrange
        Member passenger = data.member();
        long tripId = data.trip(data.member(), TripStatus.OPEN);
        data.confirm(tripId, passenger);
        try (StompSocket socket = openSocket()) {
            socket.connect(passenger.authorization());
            assertThat(socket.receive()).startsWith("CONNECTED\n");

            adminService.suspend(passenger.id());
            // Act
            socket.subscribe(tripId);

            // Assert
            assertThat(socket.receive()).startsWith("ERROR\n").contains("Compte suspendu");
        }
    }

    private void awaitSubscriptions(long tripId, int expected) {
        SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        headers.setDestination("/topic/trips/" + tripId);
        var message = MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
        await().atMost(Duration.ofSeconds(5)).until(
                () -> broker.getSubscriptionRegistry().findSubscriptions(message).size() == expected);
    }

    private StompSocket openSocket() throws Exception {
        StompSocket listener = new StompSocket();
        listener.socket = HttpClient.newHttpClient().newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .subprotocols("v12.stomp")
                .buildAsync(URI.create("ws://localhost:" + port + "/ws"), listener)
                .get(5, TimeUnit.SECONDS);
        return listener;
    }

    private static class StompSocket implements WebSocket.Listener, AutoCloseable {
        private final BlockingQueue<String> frames = new LinkedBlockingQueue<>();
        private final StringBuilder fragments = new StringBuilder();
        private WebSocket socket;

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence content, boolean last) {
            fragments.append(content);
            if (last) {
                frames.add(fragments.toString());
                fragments.setLength(0);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            frames.add("Erreur WebSocket : " + error);
        }

        void connect(String authorization) throws Exception {
            send("CONNECT\naccept-version:1.2\nhost:localhost\nAuthorization:" + authorization + "\n\n");
        }

        void subscribe(long tripId) throws Exception {
            send("SUBSCRIBE\nid:chat\ndestination:/topic/trips/" + tripId + "\n\n");
        }

        void sendMessage(long tripId) throws Exception {
            send("SEND\ndestination:/app/chat/" + tripId
                    + "\ncontent-type:application/json\n\n{\"content\":\"Bonjour\"}");
        }

        void send(String frame) throws Exception {
            socket.sendText(frame + '\0', true).get(5, TimeUnit.SECONDS);
        }

        String poll(Duration timeout) throws InterruptedException {
            return frames.poll(timeout.toMillis(), TimeUnit.MILLISECONDS);
        }

        String receive() throws InterruptedException {
            String frame = frames.poll(5, TimeUnit.SECONDS);
            assertThat(frame).as("trame STOMP reçue").isNotNull();
            return frame;
        }

        @Override
        public void close() {
            socket.abort();
        }
    }
}
