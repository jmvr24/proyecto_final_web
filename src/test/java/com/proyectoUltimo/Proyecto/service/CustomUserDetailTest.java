package com.proyectoUltimo.Proyecto.service;

import com.proyectoUltimo.Proyecto.model.User;
import com.proyectoUltimo.Proyecto.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CustomUserDetailTest {

    @Test
    void customUserDetailAndAuthenticationTokenRoundTripThroughJavaSerialization() throws Exception {
        User user = new User("admin@restaurante.test", "$2a$10$hashedPassword", "ADMIN", "Admin Principal");
        user.setId(42);
        CustomUserDetail original = new CustomUserDetail(user);
        UsernamePasswordAuthenticationToken token =
                new UsernamePasswordAuthenticationToken(original, null, original.getAuthorities());

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(token);
        }

        UsernamePasswordAuthenticationToken restoredToken;
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            restoredToken = (UsernamePasswordAuthenticationToken) ois.readObject();
        }

        CustomUserDetail restored = (CustomUserDetail) restoredToken.getPrincipal();
        assertNotNull(restored);
        assertEquals(42, restored.getId());
        assertEquals("admin@restaurante.test", restored.getUsername());
        assertEquals("admin@restaurante.test", restored.getEmail());
        assertEquals("Admin Principal", restored.getFullname());
        assertEquals("$2a$10$hashedPassword", restored.getPassword());
        assertEquals(List.of(new SimpleGrantedAuthority("ADMIN")), List.copyOf(restored.getAuthorities()));
        assertTrue(restored.isAccountNonExpired());
        assertTrue(restored.isAccountNonLocked());
        assertTrue(restored.isCredentialsNonExpired());
        assertTrue(restored.isEnabled());
    }

    @Test
    void handlesNullIdAndNullOrBlankRoleWithoutThrowing() {
        User transientUser = new User("cliente@test.local", "hash", "   ", "Cliente Demo");
        CustomUserDetail blankRoleDetail = new CustomUserDetail(transientUser);

        assertNull(blankRoleDetail.getAuthorities().stream().findFirst().orElse(null));
        assertTrue(blankRoleDetail.getAuthorities().isEmpty());
        assertEquals("Cliente Demo", blankRoleDetail.getFullname());
        assertEquals("cliente@test.local", blankRoleDetail.getEmail());

        User nullRoleUser = new User("nullrole@test.local", "hash", null, "Null Role");
        CustomUserDetail nullRoleDetail = new CustomUserDetail(nullRoleUser);
        assertTrue(nullRoleDetail.getAuthorities().isEmpty());

        assertThrows(NullPointerException.class, () -> new CustomUserDetail(null));
    }

    @Test
    void doesNotRetainJpaUserEntityFieldOrRedundantBooleanOverrides() {
        for (Field field : CustomUserDetail.class.getDeclaredFields()) {
            if (field.getType().equals(User.class)) {
                throw new AssertionError("CustomUserDetail must not retain a non-serializable JPA User entity field");
            }
        }
        assertThrows(NoSuchMethodException.class, () -> CustomUserDetail.class.getDeclaredMethod("isAccountNonExpired"));
        assertThrows(NoSuchMethodException.class, () -> CustomUserDetail.class.getDeclaredMethod("isAccountNonLocked"));
        assertThrows(NoSuchMethodException.class, () -> CustomUserDetail.class.getDeclaredMethod("isCredentialsNonExpired"));
        assertThrows(NoSuchMethodException.class, () -> CustomUserDetail.class.getDeclaredMethod("isEnabled"));
    }

    @Test
    void userDetailsServiceSupportsConstructorInjectionAndTrimsLookupEmail() {
        UserRepository repository = mock(UserRepository.class);
        User stored = new User("cliente@restaurante.test", "$2a$10$hash", "USER", "Cliente Demo");
        stored.setId(7);
        when(repository.findByEmailIgnoreCase("cliente@restaurante.test")).thenReturn(stored);

        CustomeUserDetailService service = new CustomeUserDetailService(repository);
        UserDetails loaded = service.loadUserByUsername("  cliente@restaurante.test  ");

        CustomUserDetail detail = assertInstanceOf(CustomUserDetail.class, loaded);
        assertEquals(7, detail.getId());
        assertEquals("Cliente Demo", detail.getFullname());
        assertEquals(List.of(new SimpleGrantedAuthority("USER")), List.copyOf(detail.getAuthorities()));
        verify(repository).findByEmailIgnoreCase("cliente@restaurante.test");

        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("missing@restaurante.test"));
    }
}
