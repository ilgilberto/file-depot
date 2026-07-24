package it.gilberto.filedepot.user;

import java.time.Instant;

public record UserResponse(Long id, String username, Instant timestamp) {
}
