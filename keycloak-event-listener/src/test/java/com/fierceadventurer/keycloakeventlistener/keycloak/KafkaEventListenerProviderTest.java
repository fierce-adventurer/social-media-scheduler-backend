package com.fierceadventurer.keycloakeventlistener.keycloak;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.producer.Callback;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.Test;
import org.keycloak.events.Event;
import org.keycloak.events.EventType;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.RealmProvider;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserProvider;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class KafkaEventListenerProviderTest {
    @Test
    void registrationPublishesKeycloakUserToConfiguredTopic() throws Exception {
        @SuppressWarnings("unchecked")
        KafkaProducer<String, String> producer = mock(KafkaProducer.class);
        KeycloakSession session = mock(KeycloakSession.class);
        RealmProvider realmProvider = mock(RealmProvider.class);
        UserProvider userProvider = mock(UserProvider.class);
        RealmModel realm = mock(RealmModel.class);
        UserModel user = mock(UserModel.class);
        String realmId = UUID.randomUUID().toString();
        String userId = UUID.randomUUID().toString();

        when(session.realms()).thenReturn(realmProvider);
        when(realmProvider.getRealm(realmId)).thenReturn(realm);
        when(session.users()).thenReturn(userProvider);
        when(userProvider.getUserById(realm, userId)).thenReturn(user);
        when(user.getId()).thenReturn(userId);
        when(user.getEmail()).thenReturn("creator@example.test");
        when(user.getUsername()).thenReturn("creator");
        when(user.getFirstName()).thenReturn("Creator");
        when(user.getLastName()).thenReturn("One");

        Event event = mock(Event.class);
        when(event.getType()).thenReturn(EventType.REGISTER);
        when(event.getRealmId()).thenReturn(realmId);
        when(event.getUserId()).thenReturn(userId);

        new KafkaEventListenerProvider(producer, session).onEvent(event);

        @SuppressWarnings("unchecked")
        var recordCaptor = org.mockito.ArgumentCaptor.forClass(ProducerRecord.class);
        verify(producer).send(recordCaptor.capture(), any(Callback.class));
        ProducerRecord<String, String> record = recordCaptor.getValue();
        assertEquals("keycloak.user.created", record.topic());
        assertEquals(userId, record.key());
        JsonNode payload = new ObjectMapper().readTree(record.value());
        assertEquals("creator@example.test", payload.path("email").asText());
        assertEquals("Creator", payload.path("firstName").asText());
    }

    @Test
    void nonRegistrationEventIsIgnored() {
        @SuppressWarnings("unchecked")
        KafkaProducer<String, String> producer = mock(KafkaProducer.class);
        KeycloakSession session = mock(KeycloakSession.class);
        Event event = mock(Event.class);
        when(event.getType()).thenReturn(EventType.LOGIN);

        new KafkaEventListenerProvider(producer, session).onEvent(event);

        verifyNoInteractions(producer, session);
    }

    @Test
    void factoryExposesSpiIdAndCreatesProvider() {
        KafkaEventListenerProviderFactory factory = new KafkaEventListenerProviderFactory();

        assertEquals("kafka-event-listener", factory.getId());
        assertInstanceOf(KafkaEventListenerProvider.class, factory.create(mock(KeycloakSession.class)));
    }
}
