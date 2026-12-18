package com.careeros.auth;

import java.util.UUID;

public record AccountEvent(UUID userId, String message) {}
