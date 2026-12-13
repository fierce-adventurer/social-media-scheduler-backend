package com.fierceadventurer.userservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fierceadventurer.userservice.entity.User;
import com.fierceadventurer.userservice.enums.UserStatus;
import com.fierceadventurer.userservice.mapper.UserMapper;
import com.fierceadventurer.userservice.repository.UserRepository;
import com.fierceadventurer.userservice.service.KeycloakEventListener;
import com.fierceadventurer.userservice.service.impl.UserServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServicesTest {
    @Mock UserRepository userRepository;
    @Mock UserMapper userMapper;

    @InjectMocks UserServiceImpl userService;

    @Test
    void deleteUserAnonymizesAndSoftDeletesProfile() {
        UUID userId = UUID.randomUUID();
        User user = new User();
        user.setId(userId);
        user.setEmail("person@example.test");
        user.setDisplayName("Person");
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        userService.deleteUser(userId);

        assertEquals(UserStatus.DELETED, user.getStatus());
        assertEquals(userId + "@deleted.user", user.getEmail());
        assertEquals("Deleted User", user.getDisplayName());
        verify(userRepository).save(user);
    }

    @Test
    void deleteUserRejectsUnknownProfile() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        org.junit.jupiter.api.Assertions.assertThrows(
                com.fierceadventurer.userservice.exception.ResourceNotFoundException.class,
                () -> userService.deleteUser(userId));

        verify(userRepository, never()).save(any());
    }

    @Test
    void keycloakListenerCreatesActiveProfileWithEmailLocalPartWhenNameMissing() {
        String id = UUID.randomUUID().toString();
        String message = "{\"userId\":\"" + id + "\",\"email\":\"creator@example.test\","
                + "\"username\":\"creator\",\"firstName\":\"  \",\"lastName\":\"One\"}";
        User mappedUser = new User();
        when(userRepository.existsByEmail("creator@example.test")).thenReturn(false);
        when(userMapper.toEntity(any())).thenReturn(mappedUser);
        KeycloakEventListener listener = new KeycloakEventListener(userRepository, userMapper, new ObjectMapper());

        listener.handleUserCreation(message);

        assertEquals(UUID.fromString(id), mappedUser.getId());
        assertEquals("creator", mappedUser.getDisplayName());
        assertEquals(UserStatus.ACTIVE, mappedUser.getStatus());
        verify(userRepository).save(mappedUser);
    }

    @Test
    void keycloakListenerDoesNotCreateDuplicateEmail() {
        String message = "{\"userId\":\"" + UUID.randomUUID() + "\",\"email\":\"existing@example.test\"}";
        when(userRepository.existsByEmail("existing@example.test")).thenReturn(true);
        KeycloakEventListener listener = new KeycloakEventListener(userRepository, userMapper, new ObjectMapper());

        listener.handleUserCreation(message);

        verify(userMapper, never()).toEntity(any());
        verify(userRepository, never()).save(any());
    }
}
