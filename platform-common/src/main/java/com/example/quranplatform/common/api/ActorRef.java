package com.example.quranplatform.common.api;

import com.example.quranplatform.common.security.CurrentUser;

import java.util.Set;
import java.util.UUID;

/** Serializable identity context passed to service-to-service internal calls. */
public record ActorRef(UUID actorId, String subject, String email, String fullName,
                       Set<String> authorities, boolean platformAdmin) {
    public static ActorRef from(CurrentUser user) {
        return new ActorRef(user.id(), user.keycloakSubject(), user.email(), user.fullName(),
                user.authorities() == null ? Set.of() : user.authorities(), user.platformAdmin());
    }

    public CurrentUser toCurrentUser() {
        return new CurrentUser(actorId, subject, email, fullName,
                authorities() == null ? Set.of() : authorities(), platformAdmin);
    }
}
