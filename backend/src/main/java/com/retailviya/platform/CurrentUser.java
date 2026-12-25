package com.retailviya.platform;

import java.util.UUID;

/** The authenticated principal. The tenant always comes from here, never from the request. */
public record CurrentUser(UUID id, UUID tenantId, Role role, String fullName, String email) {
    public void require(Permission permission) {
        if (!role.can(permission)) {
            throw ApiException.forbidden("Your role does not allow this action.");
        }
    }

    public boolean can(Permission permission) {
        return role.can(permission);
    }
}
